package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite.Place;
import dev.dogbreeds.core.QuirkDog;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/** One dog of the game, as the quirks see and move it: docs/design/quirks.md, section 3. */
final class NeoForgeQuirkDog implements QuirkDog {
    /** Stronger than following its owner (6), weaker than sitting (2). */
    private static final int GOAL_PRIORITY = 5;
    /** Of a wolf of the game. */
    private static final float VOLUME = 0.4F;
    private static final byte SHAKE = 8;
    private static final byte STOP_SHAKING = 56;
    /** A dog keeps a block away from these. Why, and from which more: docs/design/quirks.md, section 1. */
    private static final Set<Block> DANGERS = Set.of(Blocks.NETHER_PORTAL, Blocks.END_PORTAL, Blocks.END_GATEWAY,
            Blocks.LAVA_CAULDRON, Blocks.MAGMA_BLOCK, Blocks.CACTUS, Blocks.SWEET_BERRY_BUSH,
            Blocks.WITHER_ROSE, Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.PISTON_HEAD,
            Blocks.MOVING_PISTON, Blocks.POTENT_SULFUR, Blocks.POWDER_SNOW, Blocks.COBWEB,
            Blocks.HONEY_BLOCK, Blocks.BIG_DRIPLEAF, Blocks.SCAFFOLDING);
    private static final List<TagKey<Block>> KINDS_OF_DANGER =
            List.of(BlockTags.FIRE, BlockTags.CAMPFIRES, BlockTags.SPELEOTHEMS);
    /** A dog may pass close by these, and doesn't step on them. */
    private static final Set<Block> NO_STEPS = Set.of(Blocks.COMPOSTER, Blocks.SLIME_BLOCK, Blocks.TRIPWIRE,
            Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR, Blocks.TURTLE_EGG);
    private static final List<TagKey<Block>> KINDS_OF_NO_STEP =
            List.of(BlockTags.CAULDRONS, BlockTags.ICE, BlockTags.RAILS, BlockTags.PRESSURE_PLATES);
    /** In blocks, both ways. A dog falls past what is thinner. */
    private static final double WIDTH_OF_A_FLOOR = 0.5;

    private final Wolf wolf;
    private final Goal goal = new QuirkGoal();
    /** Null while no quirk has it walk. */
    private NeoForgeWay way;
    private double speed;

    NeoForgeQuirkDog(Wolf wolf) {
        this.wolf = wolf;
    }

    private ServerLevel level() {
        return (ServerLevel) wolf.level();
    }

    @Override
    public UUID id() {
        return wolf.getUUID();
    }

    @Override
    public Object animal() {
        return wolf;
    }

    /** Dogs of a closed world are forgotten by {@link NeoForgeDogQuirks#onStopped}, so this asks with their own server. */
    @Override
    public boolean isGone() {
        return NeoForgePlaces.isGone(wolf, wolf.level().getServer());
    }

    @Override
    public boolean isAwake() {
        return wolf.isAlive() && wolf.isTame() && !wolf.isNoAi() && level().isPositionEntityTicking(wolf.blockPosition())
                && NeoForgePlaces.isFoundInItsWorld(wolf, level());
    }

    @Override
    public boolean isFree() {
        return !wolf.isOrderedToSit() && wolf.getTarget() == null && !wolf.isAngry() && wolf.getHealth() >= wolf.getMaxHealth()
                && !wolf.isLeashed() && !wolf.isPassenger() && !wolf.isInLove();
    }

    @Override
    public Place place() {
        return NeoForgePlaces.placeOf(wolf);
    }

    @Override
    public Optional<Owner> owner() {
        return NeoForgePlaces.ownerBeside(wolf).filter(owner -> !owner.isSpectator()).map(NeoForgeQuirkDog::asOwner);
    }

    private static Owner asOwner(LivingEntity owner) {
        return new Owner(owner.getUUID(), NeoForgePlaces.placeOf(owner), isOnFoot(owner),
                owner.isSprinting(), owner.isInWater());
    }

    private static boolean isOnFoot(LivingEntity owner) {
        return !owner.isSleeping() && !owner.isPassenger() && !owner.isFallFlying()
                && !(owner instanceof Player player && player.getAbilities().flying);
    }

    @Override
    public OptionalLong sunClock() {
        var world = level().dimensionType();
        return world.hasFixedTime() || !world.hasSkyLight() ? OptionalLong.empty()
                : OptionalLong.of(level().getDefaultClockTime());
    }

    @Override
    public boolean isInSnow() {
        var feet = wolf.blockPosition();
        return level().getBlockState(feet).is(BlockTags.SNOW) || level().getBlockState(feet.below()).is(BlockTags.SNOW)
                || level().precipitationAt(feet) == Biome.Precipitation.SNOW;
    }

    @Override
    public boolean isInWater() {
        return wolf.isInWater();
    }

    @Override
    public boolean isInRain() {
        return level().isRainingAt(wolf.blockPosition());
    }

    @Override
    public boolean isOnGround() {
        return wolf.onGround();
    }

    @Override
    public boolean wasJustHit() {
        return wolf.wasHurtRecently();
    }

    @Override
    public boolean isWalking() {
        return !wolf.getNavigation().isDone();
    }

    @Override
    public List<Prey> chickensAround(double blocks) {
        return level().getEntitiesOfClass(Chicken.class, wolf.getBoundingBox().inflate(blocks), LivingEntity::isAlive).stream()
                .<Prey>map(chicken -> new NeoForgePrey(wolf, chicken)).toList();
    }

    @Override
    public void begin() {
        wolf.goalSelector.addGoal(GOAL_PRIORITY, goal);
    }

    /** Leaves its speed alone: whoever hit the dog pushed it. */
    @Override
    public void end() {
        if (way != null) {
            wolf.getNavigation().stop();
        }
        wolf.goalSelector.removeGoal(goal);
        standUp();
    }

    @Override
    public Optional<Way> wayTo(Place place) {
        return Optional.ofNullable(wolf.getNavigation().createPath(place.x(), place.y(), place.z(), 0)).map(NeoForgeWay::new);
    }

    /** From the game and not from the kept one: the game may have replaced it by one with the same blocks. */
    @Override
    public Optional<Way> currentWay() {
        return way == null || !isWalking() ? Optional.empty()
                : Optional.of(new NeoForgeWay(wolf.getNavigation().getPath()));
    }

    @Override
    public Terrain terrainAt(Spot spot) {
        var at = new BlockPos(spot.x(), spot.y(), spot.z());
        var state = level().getBlockState(at);
        if (state.getFluidState().is(FluidTags.LAVA)) {
            return Terrain.DANGER;
        }
        if (DANGERS.contains(state.getBlock()) || KINDS_OF_DANGER.stream().anyMatch(kind -> state.is(kind))
                || isOpenTrapdoor(state)) {
            return Terrain.DANGER;
        }
        if (NO_STEPS.contains(state.getBlock()) || KINDS_OF_NO_STEP.stream().anyMatch(kind -> state.is(kind))) {
            return Terrain.NO_STEP;
        }
        var shape = state.getCollisionShape(level(), at);
        if (!shape.isEmpty()) {
            return shape.toAabbs().stream().anyMatch(NeoForgeQuirkDog::isWideEnough) ? Terrain.SOLID : Terrain.THIN;
        }
        return state.getFluidState().is(FluidTags.WATER) ? Terrain.WATER : Terrain.FREE;
    }

    private static boolean isOpenTrapdoor(BlockState state) {
        return state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN);
    }

    private static boolean isWideEnough(AABB part) {
        return part.getXsize() >= WIDTH_OF_A_FLOOR && part.getZsize() >= WIDTH_OF_A_FLOOR;
    }

    @Override
    public void stop() {
        way = null;
        wolf.getNavigation().stop();
        wolf.setDeltaMovement(0, wolf.getDeltaMovement().y, 0);
    }

    @Override
    public void leap(double x, double up, double z) {
        wolf.setDeltaMovement(x, up, z);
    }

    @Override
    public void lookAt(Place place) {
        wolf.getLookControl().setLookAt(place.x(), place.y(), place.z());
    }

    @Override
    public void sit() {
        wolf.setInSittingPose(true);
    }

    @Override
    public void standUp() {
        wolf.setInSittingPose(wolf.isOrderedToSit());
    }

    @Override
    public void play(Noise noise) {
        soundOf(noise).ifPresent(this::play);
    }

    private void play(SoundEvent sound) {
        level().playSound(null, wolf.getX(), wolf.getY(), wolf.getZ(), sound, SoundSource.NEUTRAL, VOLUME, 1);
    }

    /** None where the wolf's own sounds leave it out, as a data pack may. The game stays silent then too. */
    private Optional<SoundEvent> soundOf(Noise noise) {
        var variant = Optional.ofNullable(wolf.get(DataComponents.WOLF_SOUND_VARIANT)).map(Holder::value)
                .orElseGet(() -> SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC));
        var voice = wolf.isBaby() ? variant.babySounds() : variant.adultSounds();
        return switch (noise) {
            case BARK -> voice.ambientSound().map(Holder::value);
            case PANT -> voice.pantSound().map(Holder::value);
            case WHINE -> voice.whineSound().map(Holder::value);
            case SNEEZE -> Optional.of(SoundEvents.PANDA_SNEEZE);
            case SPLASH -> Optional.of(SoundEvents.GENERIC_SPLASH);
        };
    }

    /** The picture comes from the player's own game. The sound does not. */
    @Override
    public void shake() {
        level().broadcastEntityEvent(wolf, SHAKE);
        play(SoundEvents.WOLF_SHAKE);
    }

    @Override
    public void stopShaking() {
        level().broadcastEntityEvent(wolf, STOP_SHAKING);
    }

    @Override
    public void dropSnowflakes() {
        level().sendParticles(ParticleTypes.SNOWFLAKE, wolf.getX(), wolf.getY() + 0.8, wolf.getZ(), 4, 0.3, 0.1, 0.3, 0.05);
    }

    @Override
    public void showThreeHearts() {
        level().sendParticles(ParticleTypes.HEART, wolf.getX(), wolf.getY() + 1, wolf.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }

    /** Keeps the game's own goals of the same kind from starting. */
    private final class QuirkGoal extends Goal {
        private QuirkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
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
            if (way != null && isWalking() && !way.path.sameAs(wolf.getNavigation().getPath())) {
                NeoForgeQuirkDog.this.stop();
            }
        }

        /** Something stronger moves the dog now. */
        @Override
        public void stop() {
            way = null;
        }
    }

    private final class NeoForgeWay implements Way {
        private final Path path;

        private NeoForgeWay(Path path) {
            this.path = path;
        }

        @Override
        public List<Spot> spots() {
            // While a walk to the same place is under way, the game's search answers with that one, from its beginning.
            return IntStream.range(Math.max(0, path.getNextNodeIndex() - 1), path.getNodeCount()).mapToObj(path::getNodePos)
                    .map(at -> new Spot(at.getX(), at.getY(), at.getZ())).toList();
        }

        @Override
        public void walk(double atSpeed) {
            way = this;
            speed = atSpeed;
            wolf.getNavigation().moveTo(path, atSpeed);
        }
    }

    private record NeoForgePrey(Wolf dog, Chicken chicken) implements Prey {
        @Override
        public Place place() {
            return NeoForgePlaces.placeOf(chicken);
        }

        @Override
        public boolean isThere() {
            return chicken.isAlive() && chicken.level() == dog.level();
        }

        @Override
        public boolean isSeen() {
            return dog.hasLineOfSight(chicken);
        }
    }
}
