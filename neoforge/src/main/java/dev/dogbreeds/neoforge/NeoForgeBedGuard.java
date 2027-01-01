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
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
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
        if (NeoForgePlaces.isGone(dog, server) || dog.getTarget() != target) {
            return true;
        }
        boolean lost = target.level() != dog.level() || target.distanceTo(dog) > followRange(dog);
        if (lost) {
            dog.setTarget(null);
        }
        // Another mod may refuse it. Then the next look tries again.
        return dog.getTarget() != target;
    }

    private void guard(ServerPlayer sleeper) {
        var bed = NeoForgePlaces.bedOf(sleeper);
        var at = sleeper.getBoundingBox();
        var threats = sleeper.level().getEntitiesOfClass(LivingEntity.class, at.inflate(BedGuard.THREAT_SEARCH_BLOCKS),
                mob -> mob instanceof Enemy && mob.isAlive() && !isCalm(mob)
                        && BedGuard.isNearBed(bed, NeoForgePlaces.placeOf(mob)));
        if (threats.isEmpty()) {
            return;
        }
        var dogs = sleeper.level().getEntitiesOfClass(Wolf.class, at.inflate(BedGuard.DOG_SEARCH_BLOCKS),
                dog -> isFreeDogOf(sleeper, dog) && BedGuard.isGuardian(savedProfile.apply(dog)));
        dogs.forEach(dog -> threatFor(dog, sleeper, threats).ifPresent(threat -> send(dog, threat)));
    }

    private static boolean isCalm(LivingEntity mob) {
        return mob instanceof ZombifiedPiglin piglin && !piglin.isAngry();
    }

    /** A dog that was told to sit stays. */
    private static boolean isFreeDogOf(ServerPlayer sleeper, Wolf dog) {
        return dog.isAlive() && dog.isTame() && dog.isOwnedBy(sleeper) && !dog.isInSittingPose() && dog.getTarget() == null;
    }

    /** The game's dogs leave creepers and ghasts alone: Wolf.wantsToAttack. */
    private static Optional<LivingEntity> threatFor(Wolf dog, ServerPlayer owner, List<LivingEntity> threats) {
        var seen = threats.stream().filter(mob -> dog.wantsToAttack(mob, owner) && dog.hasLineOfSight(mob)).toList();
        return BedGuard.target(NeoForgePlaces.placeOf(dog), followRange(dog), seen, NeoForgePlaces::placeOf);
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
