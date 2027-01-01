package dev.dogbreeds.paper;

import com.destroystokyo.paper.entity.Pathfinder.PathResult;
import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import dev.dogbreeds.core.Bite.Place;
import dev.dogbreeds.core.QuirkDog;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.Fluid;
import org.bukkit.GameMode;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** One dog of the game, as the quirks see and move it: docs/design/quirks.md, section 3. */
final class PaperQuirkDog implements QuirkDog {
    /** Stronger than following its owner (6), weaker than sitting (2). */
    private static final int GOAL_PRIORITY = 5;
    /** Of a wolf of the game. */
    private static final float VOLUME = 0.4F;
    /** The game lets it snow below this temperature, and rain above it. */
    private static final double WARM_ENOUGH_FOR_RAIN = 0.15;

    /** A dog keeps a block away from these. Why, and from which more: docs/design/quirks.md, section 1. */
    private static final Set<Material> DANGERS = Set.of(Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY,
            Material.LAVA_CAULDRON, Material.MAGMA_BLOCK, Material.CACTUS, Material.SWEET_BERRY_BUSH,
            Material.WITHER_ROSE, Material.PISTON, Material.STICKY_PISTON, Material.PISTON_HEAD,
            Material.MOVING_PISTON, Material.POTENT_SULFUR, Material.POWDER_SNOW, Material.COBWEB,
            Material.HONEY_BLOCK, Material.BIG_DRIPLEAF, Material.SCAFFOLDING);
    private static final List<Tag<Material>> KINDS_OF_DANGER =
            List.of(Tag.FIRE, Tag.CAMPFIRES, Tag.SPELEOTHEMS);
    /** A dog may pass close by these, and doesn't step on them. */
    private static final Set<Material> NO_STEPS = Set.of(Material.COMPOSTER, Material.SLIME_BLOCK, Material.TRIPWIRE,
            Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR, Material.TURTLE_EGG);
    private static final List<Tag<Material>> KINDS_OF_NO_STEP =
            List.of(Tag.CAULDRONS, Tag.ICE, Tag.RAILS, Tag.PRESSURE_PLATES);
    /** In blocks, both ways. A dog falls past what is thinner. */
    private static final double WIDTH_OF_A_FLOOR = 0.5;

    private final Wolf wolf;
    private final PaperSittingPose pose;
    private final Goal<Wolf> goal;
    /** Null while no quirk has it walk. */
    private PaperWay way;
    private double speed;

    PaperQuirkDog(Wolf wolf, NamespacedKey goalKey, PaperSittingPose pose) {
        this.wolf = wolf;
        this.pose = pose;
        goal = new QuirkGoal(GoalKey.of(Wolf.class, goalKey));
    }

    @Override
    public UUID id() {
        return wolf.getUniqueId();
    }

    @Override
    public Object animal() {
        return wolf;
    }

    @Override
    public boolean isGone() {
        return !wolf.isValid();
    }

    @Override
    public boolean isAwake() {
        return wolf.isTamed() && wolf.hasAI() && wolf.isTicking();
    }

    @Override
    public boolean isFree() {
        return !pose.isToldToSit(wolf) && wolf.getTarget() == null && !wolf.isAngry() && !isHurt() && !wolf.isLeashed()
                && !wolf.isInsideVehicle() && !wolf.isLoveMode();
    }

    /** The game counts health in floats. */
    private boolean isHurt() {
        return (float) wolf.getHealth() < (float) wolf.getAttribute(Attribute.MAX_HEALTH).getValue();
    }

    @Override
    public Place place() {
        return PaperPlaces.placeOf(wolf);
    }

    @Override
    public Optional<Owner> owner() {
        return PaperPlaces.ownerBeside(wolf).filter(owner -> owner.getGameMode() != GameMode.SPECTATOR)
                .map(PaperQuirkDog::asOwner);
    }

    private static Owner asOwner(Player owner) {
        return new Owner(owner.getUniqueId(), PaperPlaces.placeOf(owner), isOnFoot(owner),
                owner.isSprinting(), owner.isInWater());
    }

    private static boolean isOnFoot(Player owner) {
        return !owner.isSleeping() && !owner.isInsideVehicle() && !owner.isGliding() && !owner.isFlying();
    }

    @Override
    public OptionalLong sunClock() {
        var world = wolf.getWorld();
        return world.isFixedTime() || !world.hasSkyLight() ? OptionalLong.empty() : OptionalLong.of(world.getFullTime());
    }

    @Override
    public boolean isInSnow() {
        var feet = wolf.getLocation().getBlock();
        return Tag.SNOW.isTagged(feet.getType()) || Tag.SNOW.isTagged(feet.getRelative(BlockFace.DOWN).getType())
                || isSnowingOn(feet.getX(), feet.getY(), feet.getZ());
    }

    /** Paper has no call for falling snow. */
    private boolean isSnowingOn(int x, int y, int z) {
        var world = wolf.getWorld();
        return world.hasStorm() && world.hasSkyLight() && world.getTemperature(x, y, z) < WARM_ENOUGH_FOR_RAIN
                && world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING) < y;
    }

    @Override
    public boolean isInWater() {
        return wolf.isInWater();
    }

    @Override
    public boolean isInRain() {
        return wolf.isInRain();
    }

    @Override
    public boolean isOnGround() {
        return wolf.isOnGround();
    }

    @Override
    public boolean wasJustHit() {
        return wolf.getNoDamageTicks() > 0;
    }

    @Override
    public boolean isWalking() {
        return wolf.getPathfinder().hasPath();
    }

    @Override
    public List<Prey> chickensAround(double blocks) {
        return wolf.getWorld().getNearbyEntitiesByType(Chicken.class, wolf.getLocation(), blocks).stream()
                .filter(Chicken::isValid).<Prey>map(chicken -> new PaperPrey(wolf, chicken)).toList();
    }

    @Override
    public void begin() {
        Bukkit.getMobGoals().addGoal(wolf, GOAL_PRIORITY, goal);
    }

    /** Leaves its speed alone: whoever hit the dog pushed it. */
    @Override
    public void end() {
        if (way != null) {
            wolf.getPathfinder().stopPathfinding();
        }
        Bukkit.getMobGoals().removeGoal(wolf, goal);
        standUp();
    }

    @Override
    public Optional<Way> wayTo(Place place) {
        var there = new Location(wolf.getWorld(), place.x(), place.y(), place.z());
        return Optional.ofNullable(wolf.getPathfinder().findPath(there, 0)).map(PaperWay::new);
    }

    /** From the game and not from the kept one: the game may have replaced it by one with the same blocks. */
    @Override
    public Optional<Way> currentWay() {
        return way == null ? Optional.empty()
                : Optional.ofNullable(wolf.getPathfinder().getCurrentPath()).map(PaperWay::new);
    }

    @Override
    public Terrain terrainAt(Spot spot) {
        var fluid = wolf.getWorld().getFluidData(spot.x(), spot.y(), spot.z()).getFluidType();
        if (fluid == Fluid.LAVA || fluid == Fluid.FLOWING_LAVA) {
            return Terrain.DANGER;
        }
        var block = wolf.getWorld().getBlockAt(spot.x(), spot.y(), spot.z());
        var type = block.getType();
        if (DANGERS.contains(type) || KINDS_OF_DANGER.stream().anyMatch(kind -> kind.isTagged(type))
                || isOpenTrapdoor(block)) {
            return Terrain.DANGER;
        }
        if (NO_STEPS.contains(type) || KINDS_OF_NO_STEP.stream().anyMatch(kind -> kind.isTagged(type))) {
            return Terrain.NO_STEP;
        }
        if (!block.isPassable()) {
            var parts = block.getCollisionShape().getBoundingBoxes();
            return parts.stream().anyMatch(PaperQuirkDog::isWideEnough) ? Terrain.SOLID : Terrain.THIN;
        }
        return fluid == Fluid.WATER || fluid == Fluid.FLOWING_WATER ? Terrain.WATER : Terrain.FREE;
    }

    private static boolean isOpenTrapdoor(Block block) {
        return block.getBlockData() instanceof TrapDoor trapdoor && trapdoor.isOpen();
    }

    private static boolean isWideEnough(BoundingBox part) {
        return part.getWidthX() >= WIDTH_OF_A_FLOOR && part.getWidthZ() >= WIDTH_OF_A_FLOOR;
    }

    @Override
    public void stop() {
        way = null;
        wolf.getPathfinder().stopPathfinding();
        wolf.setVelocity(new Vector(0, wolf.getVelocity().getY(), 0));
    }

    @Override
    public void leap(double x, double up, double z) {
        wolf.setVelocity(new Vector(x, up, z));
    }

    @Override
    public void lookAt(Place place) {
        wolf.lookAt(place.x(), place.y(), place.z());
    }

    @Override
    public void sit() {
        pose.show(wolf, true);
    }

    @Override
    public void standUp() {
        pose.show(wolf, pose.isToldToSit(wolf));
    }

    @Override
    public void play(Noise noise) {
        play(switch (noise) {
            case BARK -> voice("ambient", Sound.ENTITY_WOLF_AMBIENT);
            case PANT -> voice("pant", Sound.ENTITY_WOLF_PANT);
            case WHINE -> voice("whine", Sound.ENTITY_WOLF_WHINE);
            case SNEEZE -> Sound.ENTITY_PANDA_SNEEZE;
            case SPLASH -> Sound.ENTITY_GENERIC_SPLASH;
        });
    }

    private void play(Sound sound) {
        wolf.getWorld().playSound(wolf.getLocation(), sound, SoundCategory.NEUTRAL, VOLUME, 1);
    }

    /** Paper names the voice of a dog, and not its sounds. A voice from a data pack has other names. */
    private Sound voice(String sound, Sound classic) {
        String variant = wolf.getSoundVariant().getKey().getKey();
        String speaker = wolf.isAdult() ? "wolf_" + variant : "baby_wolf";
        var own = Registry.SOUND_EVENT.get(NamespacedKey.minecraft("entity." + speaker + "." + sound));
        return own == null ? classic : own;
    }

    /** The picture comes from the player's own game. The sound does not. */
    @Override
    public void shake() {
        wolf.playEffect(EntityEffect.WOLF_SHAKE);
        play(Sound.ENTITY_WOLF_SHAKE);
    }

    @Override
    public void stopShaking() {
        wolf.playEffect(EntityEffect.WOLF_SHAKE_STOP);
    }

    @Override
    public void dropSnowflakes() {
        wolf.getWorld().spawnParticle(Particle.SNOWFLAKE, wolf.getX(), wolf.getY() + 0.8, wolf.getZ(), 4, 0.3, 0.1, 0.3, 0.05);
    }

    @Override
    public void showThreeHearts() {
        wolf.getWorld().spawnParticle(Particle.HEART, wolf.getX(), wolf.getY() + 1, wolf.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }

    /** Keeps the game's own goals of the same kind from starting. */
    private final class QuirkGoal implements Goal<Wolf> {
        private final GoalKey<Wolf> key;

        private QuirkGoal(GoalKey<Wolf> key) {
            this.key = key;
        }

        @Override
        public boolean shouldActivate() {
            return true;
        }

        /** The goal that had to stop for this one, following its owner, took the way along with it. */
        @Override
        public void start() {
            if (way != null) {
                way.walk(speed);
            }
        }

        /** The game looks for another way when a block beside this one changes, and nobody has asked whether that is safe. */
        @Override
        public void tick() {
            var current = wolf.getPathfinder().getCurrentPath();
            if (way != null && current != null && !way.path.getPoints().equals(current.getPoints())) {
                PaperQuirkDog.this.stop();
            }
        }

        /** Something stronger moves the dog now. */
        @Override
        public void stop() {
            way = null;
        }

        @Override
        public GoalKey<Wolf> getKey() {
            return key;
        }

        @Override
        public EnumSet<GoalType> getTypes() {
            return EnumSet.of(GoalType.MOVE, GoalType.LOOK);
        }
    }

    private final class PaperWay implements Way {
        private final PathResult path;

        private PaperWay(PathResult path) {
            this.path = path;
        }

        @Override
        public List<Spot> spots() {
            // While a walk to the same place is under way, the game's search answers with that one, from its beginning.
            return path.getPoints().stream().skip(Math.max(0, path.getNextPointIndex() - 1))
                    .map(at -> new Spot(at.getBlockX(), at.getBlockY(), at.getBlockZ())).toList();
        }

        @Override
        public void walk(double atSpeed) {
            way = this;
            speed = atSpeed;
            wolf.getPathfinder().moveTo(path, atSpeed);
        }
    }

    private record PaperPrey(Wolf dog, Chicken chicken) implements Prey {
        @Override
        public Place place() {
            return PaperPlaces.placeOf(chicken);
        }

        @Override
        public boolean isThere() {
            return chicken.isValid() && chicken.getWorld().equals(dog.getWorld());
        }

        @Override
        public boolean isSeen() {
            return dog.hasLineOfSight(chicken);
        }
    }
}
