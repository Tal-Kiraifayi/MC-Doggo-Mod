package doggofixture;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;

/**
 * The perks that change a dog's bite, on a real server, the same on both platforms (docs/design/companion-perks.md). A
 * bite is the game's own melee attack of a wolf. Every bite has a fresh target, because the game lets only the stronger
 * part of a second hit through for half a second. The players are stand-ins without a network.
 */
final class PerkChecks {
    private static final String ANKLE_BITER = "1|chihuahua|COMPANION|chihuahua|chihuahua";
    private static final String GUARDIAN = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final String ANKLE_BITER_FROM_ANOTHER_BREED = "1|all_american_dog|COMPANION|husky|chihuahua";
    private static final String NO_BITE_PERK = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final String UNREADABLE = "1|no_such_breed|COMPANION|no_such_breed|no_such_breed";

    /** What a wolf of the game does to a target without armor. */
    private static final double PLAIN = 4;
    private static final double DOUBLE = 8;
    private static final double TRIPLE = 12;
    private static final double FULL_ARMOR = 20;
    /** 12 against 20 armor: 20 - 12 / 2 = 14 of 25 parts are held off. Three times the bite after armor would be 3.36. */
    private static final double TRIPLE_AGAINST_FULL_ARMOR = 12 * (1 - 14 / 25.0);
    /** What the fixture's own listener adds, later than Doggo. */
    static final int ADDED_BY_ANOTHER = 1;
    private static final double TOLERANCE = 0.01;
    private static final double MORE_THAN_ANY_BITE = 100;

    /** Far from the chunks of the other checks. */
    private static final int CHUNK = 90;
    private static final BlockPos PLACE = new BlockPos(CHUNK * 16 + 8, BringItScreenChecks.HEIGHT, 8);
    /** The bed lies along x: its foot here, its head one block further. */
    private static final BlockPos FOOT = PLACE.offset(0, 0, 4);
    private static final BlockPos BED_ELSEWHERE = PLACE.offset(-6, 0, -6);
    /** The Nether ends below the place of the other checks. */
    private static final int HEIGHT_IN_BOTH_WORLDS = 100;
    private static final int WITHOUT_UPDATES = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private final ServerLevel world;
    private final String platform;
    private final BringItScreenChecks platformPart;
    private ServerPlayer owner;
    private ServerPlayer stranger;
    private ServerPlayer secondStranger;
    /** Owns a dog of their own and sleeps in the Nether. */
    private ServerPlayer traveller;
    private UUID protectedTarget;
    private UUID targetProtectedEarly;
    private UUID targetHurtMore;

    PerkChecks(ServerLevel world, String platform, BringItScreenChecks platformPart) {
        this.world = world;
        this.platform = platform;
        this.platformPart = platformPart;
    }

    /** The platform's fixture cancels every hit on this one, as a plugin or mod that protects it would. */
    boolean isProtected(UUID entity) {
        return entity.equals(protectedTarget);
    }

    /** The same, before Doggo hears of the hit. */
    boolean isProtectedEarly(UUID entity) {
        return entity.equals(targetProtectedEarly);
    }

    /** The platform's fixture adds {@link #ADDED_BY_ANOTHER} to every hit on this one, as another plugin or mod would. */
    boolean isHurtMore(UUID entity) {
        return entity.equals(targetHurtMore);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, cleaningUpIfItFails(this::prepare))
                .then(() -> world.isPositionEntityTicking(PLACE), cleaningUpIfItFails(this::bites))
                .then(() -> world.getServer().getPlayerList().getPlayer(owner.getUUID()) == null, () -> {
                    try {
                        withoutTheOwner();
                    } finally {
                        cleanUp();
                    }
                });
    }

    /** A failed step ends the run, so nobody else would clean up after it. */
    private WaitingSteps.Action cleaningUpIfItFails(Runnable step) {
        return () -> {
            try {
                step.run();
            } catch (RuntimeException failure) {
                cleanUp();
                throw failure;
            }
        };
    }

    private void cleanUp() {
        removeBed(world, FOOT);
        removeBed(world, BED_ELSEWHERE);
        world.setChunkForced(CHUNK, 0, false);
    }

    private void prepare() {
        world.setChunkForced(CHUNK, 0, true);
        world.getChunk(CHUNK, 0);
        for (BlockPos floor : BlockPos.betweenClosed(PLACE.offset(-7, -1, -7), PLACE.offset(7, -1, 7))) {
            world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
        owner = join("perk_owner");
        stranger = join("perk_stranger");
        secondStranger = join("perk_stranger_2");
        traveller = join("perk_traveller");
    }

    private void bites() {
        ankleBiter();
        nobodyElse();
        oneHit();
        otherListeners();
        guardian();
        ownerAsleepInAnotherWorld();
        ownerDropsOutAsleep();
    }

    /** Not woken first, unlike with an ordinary quit: whoever still asks this player would be told "asleep in the bed". */
    private void ownerDropsOutAsleep() {
        if (!owner.startSleeping(FOOT.east())) {
            throw new IllegalStateException("The owner can't sleep in the bed");
        }
        world.getServer().getPlayerList().remove(owner);
    }

    private void ankleBiter() {
        check(takes(TRIPLE, ANKLE_BITER, enemy(EntityTypes.SPIDER)) && takes(PLAIN, ANKLE_BITER, enemy(EntityTypes.ZOMBIE)),
                "Ankle Biter bites a spider three times as hard and a grown zombie as in the game");

        var rider = enemy(EntityTypes.ZOMBIE);
        rider.setBaby(true);
        var chicken = target(EntityTypes.CHICKEN);
        boolean rides = rider.startRiding(chicken);
        boolean riderTriple = takes(TRIPLE, ANKLE_BITER, rider);
        check(rides && riderTriple && takes(PLAIN, ANKLE_BITER, chicken),
                "Ankle Biter bites a baby zombie on a chicken three times as hard, and the chicken as in the game");

        check(takes(TRIPLE, ANKLE_BITER_FROM_ANOTHER_BREED, enemy(EntityTypes.SPIDER)),
                "an All American Dog bites with the perk it drew from another breed");
        check(takes(PLAIN, NO_BITE_PERK, enemy(EntityTypes.SPIDER)) && takes(PLAIN, UNREADABLE, enemy(EntityTypes.SPIDER)),
                "a dog with another perk or an unreadable profile bites as in the game");
    }

    /** Players are hurt by the difficulty, so a bite without a perk gives the amount to compare. */
    private void nobodyElse() {
        stranger.setPose(Pose.SWIMMING);
        secondStranger.setPose(Pose.SWIMMING);
        boolean low = stranger.getBbHeight() <= 1 && secondStranger.getBbHeight() <= 1;
        double plain = lossFrom(NO_BITE_PERK, secondStranger);
        check(low && plain > 0 && Math.abs(lossFrom(ANKLE_BITER, stranger) - plain) < TOLERANCE,
                "Ankle Biter bites a player who swims as in the game");

        var cat = target(EntityTypes.CAT);
        cat.setTame(true, false);
        check(takes(PLAIN, ANKLE_BITER, cat), "Ankle Biter bites a small pet as in the game");
    }

    private void oneHit() {
        var armored = enemy(EntityTypes.SPIDER);
        armored.getAttribute(Attributes.ARMOR).setBaseValue(FULL_ARMOR);
        check(takes(TRIPLE_AGAINST_FULL_ARMOR, ANKLE_BITER, armored), "armor is reckoned with the stronger bite");

        var weak = enemy(EntityTypes.SPIDER);
        weak.setHealth((float) (TRIPLE - 1));
        bite(owner, ANKLE_BITER, weak);
        check(weak.isDeadOrDying() && weak.getLastHurtByPlayer() == owner,
                "a kill with the stronger bite is the owner's");
    }

    private void otherListeners() {
        var kept = enemy(EntityTypes.SPIDER);
        protectedTarget = kept.getUUID();
        check(takes(0, ANKLE_BITER, kept), "a bite that somebody else cancels hurts nobody");

        var keptEarly = enemy(EntityTypes.SPIDER);
        targetProtectedEarly = keptEarly.getUUID();
        check(takes(0, ANKLE_BITER, keptEarly), "a bite that somebody cancels before Doggo hears of it hurts nobody");

        var hurtMore = enemy(EntityTypes.SPIDER);
        targetHurtMore = hurtMore.getUUID();
        check(takes(TRIPLE + ADDED_BY_ANOTHER, ANKLE_BITER, hurtMore),
                "what somebody else adds to the bite is not multiplied");
    }

    private void guardian() {
        makeBed(world, FOOT);
        boolean slept = owner.startSleeping(FOOT.east());
        check(slept && owner.isSleeping() && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, 3.9)) && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, -1.9)),
                "Sleeping Guardian bites twice as hard within two blocks of either end of the owner's bed");
        check(owner.isSleeping() && takes(PLAIN, GUARDIAN, zombieAt(FOOT, 4.1)) && takes(PLAIN, GUARDIAN, zombieAt(FOOT, -2.1)),
                "Sleeping Guardian bites as in the game further from the bed");
        var cow = target(EntityTypes.COW);
        cow.setPos(zombieAt(FOOT, 3).position());
        check(owner.isSleeping() && takes(PLAIN, GUARDIAN, cow),
                "Sleeping Guardian bites an animal beside the bed as in the game");

        check(owner.getRespawnConfig() == null && owner.isSleeping() && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, 3)),
                "Sleeping Guardian guards an owner without a respawn point");
        makeBed(world, BED_ELSEWHERE);
        respawnAt(BED_ELSEWHERE);
        check(owner.isSleeping() && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, 3))
                        && takes(PLAIN, GUARDIAN, zombieAt(BED_ELSEWHERE, 3)),
                "Sleeping Guardian guards the bed the owner lies in, not the one where the owner respawns");

        owner.stopSleepInBed(true, true);
        boolean onTheFoot = owner.startSleeping(FOOT);
        check(onTheFoot && owner.isSleeping() && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, 3.9))
                        && takes(DOUBLE, GUARDIAN, zombieAt(FOOT, -1.9)),
                "Sleeping Guardian counts both ends of the bed for an owner who lies on its foot");

        owner.stopSleepInBed(true, true);
        respawnAt(FOOT.east());
        check(slept && !owner.isSleeping() && takes(PLAIN, GUARDIAN, zombieAt(FOOT, 3)),
                "Sleeping Guardian bites as in the game once the owner has left the bed");
        boolean other = stranger.startSleeping(FOOT.east());
        check(other && stranger.isSleeping() && takes(PLAIN, GUARDIAN, zombieAt(FOOT, 3)),
                "Sleeping Guardian bites as in the game while somebody else sleeps in the bed");
        stranger.stopSleepInBed(true, true);
    }

    private void respawnAt(BlockPos place) {
        owner.setRespawnPosition(new ServerPlayer.RespawnConfig(
                LevelData.RespawnData.of(world.dimension(), place, 0, 0), true), false);
        if (owner.getRespawnConfig() == null || !owner.getRespawnConfig().respawnData().pos().equals(place)) {
            throw new IllegalStateException("The owner's respawn point is not set");
        }
    }

    /** The same place in both worlds. */
    private void ownerAsleepInAnotherWorld() {
        var nether = world.getServer().getLevel(Level.NETHER);
        var bed = FOOT.atY(HEIGHT_IN_BOTH_WORLDS);
        nether.getChunk(bed);
        makeBed(nether, bed);
        try {
            send(traveller, nether, bed.above());
            boolean slept = traveller.startSleeping(bed.east());
            double loss = lossFrom(traveller, GUARDIAN, zombieAt(bed, 3));
            check(slept && traveller.isSleeping() && traveller.level() == nether && Math.abs(loss - PLAIN) < TOLERANCE,
                    "Sleeping Guardian bites as in the game while the owner sleeps in another world");
        } finally {
            // Paper lets nobody change world asleep.
            if (traveller.isSleeping()) {
                traveller.stopSleepInBed(true, true);
            }
            send(traveller, world, PLACE);
            removeBed(nether, bed);
        }
    }

    private static void send(ServerPlayer player, ServerLevel where, BlockPos place) {
        player.teleport(new TeleportTransition(where, Vec3.atCenterOf(place), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
    }

    private void withoutTheOwner() {
        check(takes(TRIPLE, ANKLE_BITER, enemy(EntityTypes.SPIDER)) && takes(PLAIN, GUARDIAN, zombieAt(FOOT, 3)),
                "without the owner Ankle Biter goes on and Sleeping Guardian bites as in the game");
    }

    static void makeBed(ServerLevel where, BlockPos foot) {
        var bed = Blocks.BED.pick(DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST);
        where.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), WITHOUT_UPDATES);
        where.setBlock(foot.east(), bed.setValue(BedBlock.PART, BedPart.HEAD), WITHOUT_UPDATES);
    }

    static void removeBed(ServerLevel where, BlockPos foot) {
        where.setBlock(foot, Blocks.AIR.defaultBlockState(), WITHOUT_UPDATES);
        where.setBlock(foot.east(), Blocks.AIR.defaultBlockState(), WITHOUT_UPDATES);
    }

    /** @param east how far its feet are from the west end of the bed, which is two blocks long */
    private Zombie zombieAt(BlockPos foot, double east) {
        var zombie = enemy(EntityTypes.ZOMBIE);
        zombie.setPos(foot.getX() + east, foot.getY(), foot.getZ() + 0.5);
        return zombie;
    }

    /** More health than any bite takes, and no armor of its own. */
    private <T extends Mob> T enemy(EntityType<T> type) {
        var enemy = target(type);
        enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        return enemy;
    }

    private <T extends Mob> T target(EntityType<T> type) {
        var target = type.create(world, EntitySpawnReason.COMMAND);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MORE_THAN_ANY_BITE);
        target.setHealth((float) MORE_THAN_ANY_BITE);
        return spawn(target);
    }

    private <T extends Mob> T spawn(T mob) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        mob.setPos(PLACE.getX() + 0.5, PLACE.getY(), PLACE.getZ() - 3.5);
        if (!world.addFreshEntity(mob)) {
            throw new IllegalStateException("Fixture mob failed to spawn: " + mob.getType());
        }
        return mob;
    }

    private boolean takes(double expected, String profile, LivingEntity target) {
        return Math.abs(lossFrom(profile, target) - expected) < TOLERANCE;
    }

    private double lossFrom(String profile, LivingEntity target) {
        return lossFrom(owner, profile, target);
    }

    private double lossFrom(ServerPlayer dogsOwner, String profile, LivingEntity target) {
        double before = target.getHealth();
        bite(dogsOwner, profile, target);
        return before - target.getHealth();
    }

    /** The game's own melee attack, once, by a dog of its own. */
    private void bite(ServerPlayer dogsOwner, String profile, LivingEntity target) {
        var dog = new Wolf(EntityTypes.WOLF, world);
        dog.setTame(true, false);
        dog.setOwner(dogsOwner);
        platformPart.giveProfile(dog, profile);
        spawn(dog);
        dog.doHurtTarget(world, target);
        dog.discard();
    }

    private ServerPlayer join(String name) {
        return join(world, platformPart, PLACE, name);
    }

    static ServerPlayer join(ServerLevel world, BringItScreenChecks platformPart, BlockPos place, String name) {
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        var player = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
        player.snapTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, 0, 0);
        new EmbeddedChannel(connection);
        platformPart.configure(connection, cookie);
        world.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    private void check(boolean passed, String property) {
        platformPart.check(passed, platform + " " + property);
    }
}
