package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.BedGuard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Sends Sleeping Guardians at hostile mobs near the bed, on NeoForge: docs/design/companion-perks.md, section 3. */
final class NeoForgeBedGuard {
    private final Function<Wolf, String> savedProfile;
    /** The game lets go of a target that is too far away only if the dog found it by itself. So these are remembered. */
    private final Map<Wolf, LivingEntity> sent = new HashMap<>();

    NeoForgeBedGuard(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    void afterTick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % BedGuard.LOOK_INTERVAL_TICKS == 0) {
            sent.entrySet().removeIf(pursuit -> isOver(server, pursuit.getKey(), pursuit.getValue()));
            server.getPlayerList().getPlayers().stream().filter(ServerPlayer::isSleeping).forEach(this::guard);
        }
    }

    private static boolean isOver(MinecraftServer server, Wolf dog, LivingEntity target) {
        boolean dogStillHasIt = !NeoForgePlaces.isGone(dog, server) && dog.getTarget() == target;
        var pursuit = BedGuard.pursuit(dogStillHasIt, ownerSleeps(dog), dogStillHasIt && isLost(dog, target));
        if (pursuit == BedGuard.Pursuit.LET_GO) {
            letGo(dog);
        }
        // Another mod may refuse it. Then the next look tries again.
        return pursuit == BedGuard.Pursuit.FORGET || (pursuit == BedGuard.Pursuit.LET_GO && dog.getTarget() != target);
    }

    /**
     * A mob that has hit the dog is also held by the game's own target goals, which would set it again. So they stop as
     * well. A goal remembers only the time of the hit it started on, so a mob that has hit again since would be taken up
     * again from the dog's memory of it: that memory, and the anger, are cleared too (the game's stopBeingAngry: last
     * attacker, target and anger, and nothing else: not sitting, owner or collar). Only a hit after this counts again.
     */
    private static void letGo(Wolf dog) {
        dog.targetSelector.getAvailableGoals().stream().filter(WrappedGoal::isRunning).forEach(WrappedGoal::stop);
        dog.stopBeingAngry();
    }

    private static boolean ownerSleeps(Wolf dog) {
        return NeoForgePlaces.ownerBeside(dog).filter(LivingEntity::isSleeping).isPresent();
    }

    private static boolean isLost(Wolf dog, LivingEntity target) {
        return target.level() != dog.level() || target.distanceTo(dog) > followRange(dog);
    }

    private void guard(ServerPlayer sleeper) {
        var bed = NeoForgePlaces.bedOf(sleeper);
        var at = sleeper.getBoundingBox();
        var threats = sleeper.level().getEntitiesOfClass(LivingEntity.class, at.inflate(BedGuard.THREAT_SEARCH_BLOCKS),
                mob -> mob instanceof Enemy && mob.isAlive()
                        && BedGuard.isNearBed(bed, NeoForgePlaces.placeOf(mob)));
        if (threats.isEmpty()) {
            return;
        }
        var dogs = sleeper.level().getEntitiesOfClass(Wolf.class, at.inflate(BedGuard.DOG_SEARCH_BLOCKS),
                dog -> isFreeDogOf(sleeper, dog) && BedGuard.isGuardian(savedProfile.apply(dog)));
        dogs.forEach(dog -> threatFor(dog, sleeper, threats).ifPresent(threat -> send(dog, threat)));
    }

    /** A dog that was told to sit stays. */
    private static boolean isFreeDogOf(ServerPlayer sleeper, Wolf dog) {
        return dog.isAlive() && dog.isTame() && dog.isOwnedBy(sleeper) && !dog.isOrderedToSit() && dog.getTarget() == null;
    }

    /** The game's dogs leave creepers and ghasts alone: Wolf.wantsToAttack. */
    private static Optional<LivingEntity> threatFor(Wolf dog, ServerPlayer owner, List<LivingEntity> threats) {
        var attackable = threats.stream().filter(mob -> dog.wantsToAttack(mob, owner)).toList();
        return BedGuard.target(NeoForgePlaces.placeOf(dog), followRange(dog), attackable, NeoForgePlaces::placeOf,
                threat -> NeoForgeMobFacts.of(threat, dog));
    }

    private static double followRange(Wolf dog) {
        return dog.getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    /** Other mods hear of it from NeoForge and may choose another target or none. */
    private void send(Wolf dog, LivingEntity threat) {
        dog.setTarget(threat);
        if (dog.getTarget() != null) {
            sent.put(dog, dog.getTarget());
        }
    }
}
