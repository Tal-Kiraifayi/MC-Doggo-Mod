package doggofixture;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A stone floor of 15 by 15 blocks in the air, for the perks that a dog uses by itself. Places count from its middle. */
final class PerkStage {
    private static final int CHUNK = 100;
    private static final int REACH = 7;
    private static final int WEAKNESS_TICKS = 200;
    private static final BlockPos MIDDLE = new BlockPos(CHUNK * 16 + 8, BringItScreenChecks.HEIGHT, 8);

    final ServerLevel world;
    private final String platform;
    private final BringItScreenChecks platformPart;
    private final List<Entity> spawned = new ArrayList<>();
    private final Set<UUID> leftAlone = new HashSet<>();
    private final Set<UUID> keptOnTarget = new HashSet<>();

    PerkStage(ServerLevel world, String platform, BringItScreenChecks platformPart) {
        this.world = world;
        this.platform = platform;
        this.platformPart = platformPart;
    }

    /** The platform's fixture cancels every push of this one and every attempt to target it, as another plugin or mod would. */
    boolean isLeftAlone(UUID entity) {
        return leftAlone.contains(entity);
    }

    void leaveAlone(Entity entity) {
        leftAlone.add(entity.getUUID());
    }

    /** NeoForge's fixture refuses, once, that this dog loses its target. On Paper nobody is asked. */
    void keepOnTargetOnce(Entity dog) {
        keptOnTarget.add(dog.getUUID());
    }

    /** True once. */
    boolean keepsOnTarget(UUID dog) {
        return keptOnTarget.remove(dog);
    }

    void open() {
        load();
        for (BlockPos floor : BlockPos.betweenClosed(MIDDLE.offset(-REACH, -1, -REACH), MIDDLE.offset(REACH, -1, REACH))) {
            world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
    }

    void load() {
        world.setChunkForced(CHUNK, 0, true);
        world.getChunk(CHUNK, 0);
    }

    boolean isReady() {
        return world.isPositionEntityTicking(MIDDLE);
    }

    void clear() {
        spawned.forEach(Entity::discard);
        spawned.clear();
    }

    void close() {
        clear();
        world.setChunkForced(CHUNK, 0, false);
    }

    /** A failed step ends the run, so nobody else would close the stage after it. */
    WaitingSteps.Action closingIfItFails(WaitingSteps.Action step) {
        return () -> {
            try {
                step.run();
            } catch (Exception failure) {
                close();
                throw failure;
            }
        };
    }

    BlockPos block(int x, int up, int z) {
        return MIDDLE.offset(x, up, z);
    }

    ServerPlayer join(String name) {
        return PerkChecks.join(world, platformPart, MIDDLE, name);
    }

    static void stand(ServerPlayer player, double x, double z) {
        player.snapTo(MIDDLE.getX() + x + 0.5, MIDDLE.getY(), MIDDLE.getZ() + z + 0.5, 0, 0);
    }

    static void put(Mob mob, double x, double z) {
        mob.setPos(MIDDLE.getX() + x + 0.5, MIDDLE.getY(), MIDDLE.getZ() + z + 0.5);
    }

    /** Stands still, in the air as well. */
    Wolf dog(ServerPlayer owner, String profile, double x, double z) {
        return spawn(EntityTypes.WOLF, x, z, dog -> prepareDog(dog, owner, profile));
    }

    /** Born this tick: a puppy that stands still. */
    Wolf puppy(ServerPlayer owner, String profile, double x, double z) {
        return spawn(EntityTypes.WOLF, x, z, dog -> {
            prepareDog(dog, owner, profile);
            dog.setBaby(true);
        });
    }

    /** As a player tames a wolf that is in the world: it gets an owner and a profile, and nobody tells the mod. */
    void tame(Wolf dog, ServerPlayer owner, String profile) {
        prepareDog(dog, owner, profile);
    }

    /** A dog that is in the world gets another profile, as when its traits change. */
    void giveProfile(Wolf dog, String profile) {
        platformPart.giveProfile(dog, profile);
    }

    private void prepareDog(Wolf dog, ServerPlayer owner, String profile) {
        dog.setTame(true, false);
        dog.setOwner(owner);
        platformPart.giveProfile(dog, profile);
        holdStill(dog);
    }

    /** The game doesn't let it into the world, because the other dog there has the same UUID. */
    Wolf refusedDog(Wolf other, ServerPlayer owner, String profile, double x, double z) {
        var dog = EntityTypes.WOLF.create(world, EntitySpawnReason.COMMAND);
        prepareDog(dog, owner, profile);
        dog.setUUID(other.getUUID());
        put(dog, x, z);
        if (world.addFreshEntity(dog)) {
            throw new IllegalStateException("The game let a second dog with the same UUID into the world");
        }
        spawned.add(dog);
        return dog;
    }

    /** Stands still, in the air as well. */
    <T extends Mob> T statue(EntityType<T> type, double x, double z) {
        return spawn(type, x, z, PerkStage::holdStill);
    }

    /** Has a name, as from a name tag. */
    <T extends Mob> T named(EntityType<T> type, double x, double z) {
        var mob = statue(type, x, z);
        mob.setCustomName(Component.literal("Rex"));
        return mob;
    }

    /** On the lead of this player. */
    <T extends Mob> T leashedTo(ServerPlayer holder, EntityType<T> type, double x, double z) {
        var mob = statue(type, x, z);
        mob.setLeashedTo(holder, false);
        if (!mob.isLeashed()) {
            throw new IllegalStateException("The mob didn't go on the lead: " + type);
        }
        return mob;
    }

    /** As a player does it: the zombie villager has Weakness, and the player gives it a golden apple. */
    ZombieVillager beingCuredBy(ServerPlayer feeder, double x, double z) {
        var villager = statue(EntityTypes.ZOMBIE_VILLAGER, x, z);
        villager.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKNESS_TICKS));
        feeder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));
        villager.mobInteract(feeder, InteractionHand.MAIN_HAND);
        feeder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        if (!villager.isConverting()) {
            throw new IllegalStateException("The zombie villager isn't being cured");
        }
        return villager;
    }

    /** The game sets an angry enderman or zombified piglin on whom it is angry at. */
    <T extends Mob> T setOn(T mob, LivingEntity target) {
        mob.setTarget(target);
        if (mob.getTarget() != target) {
            throw new IllegalStateException("The mob didn't take its target: " + mob.getType());
        }
        return mob;
    }

    /** A wall of this block, as high as it is given, from x1 to x2 and from z1 to z2. */
    void fill(Block block, int x1, int x2, int z1, int z2, int height) {
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int up = 0; up < height; up++) {
                    world.setBlockAndUpdate(block(x, up, z), block.defaultBlockState());
                }
            }
        }
    }

    /** Can be pushed and falls, and does nothing by itself. */
    <T extends Mob> T pushable(EntityType<T> type, double x, double z) {
        return spawn(type, x, z, Mob::removeFreeWill);
    }

    private <T extends Mob> T spawn(EntityType<T> type, double x, double z, Consumer<T> prepare) {
        var mob = type.create(world, EntitySpawnReason.COMMAND);
        prepare.accept(mob);
        mob.setPersistenceRequired();
        put(mob, x, z);
        if (!world.addFreshEntity(mob)) {
            throw new IllegalStateException("Fixture mob failed to spawn: " + type);
        }
        spawned.add(mob);
        return mob;
    }

    void alsoClear(Entity entity) {
        spawned.add(entity);
    }

    void keep(Entity entity) {
        spawned.remove(entity);
    }

    static void holdStill(Mob mob) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
    }

    /** True from this many ticks after the step's turn has come. */
    static BooleanSupplier after(int ticks) {
        var asked = new int[1];
        return () -> ++asked[0] >= ticks;
    }

    void giveLastBark(Wolf dog, long gameTime) {
        platformPart.giveLastBark(dog, gameTime);
    }

    /** As a save has it. Null without one. */
    static Long lastBark(Wolf dog) {
        var saved = DogTagChecks.saved(dog);
        return saved.getCompoundOrEmpty("BukkitValues").getLong("mcdoggomod:sonic_bark_last")
                .or(() -> saved.getCompoundOrEmpty("neoforge:attachments")
                        .getCompoundOrEmpty("mc_doggo_mod:sonic_bark_last").getLong("value")).orElse(null);
    }

    void check(boolean passed, String property) {
        platformPart.check(passed, platform + " " + property);
    }

    /** For the log only. check-fixture-log.sh does not count it. */
    void note(String measured) {
        System.out.println("FIXTURE NOTE " + platform + " " + measured);
    }
}
