package dev.dogbreeds.paper;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalType;
import dev.dogbreeds.core.BedGuard;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Ghast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;

/** Sends Sleeping Guardians at hostile mobs near the bed, on Paper: docs/design/companion-perks.md, section 3. */
final class PaperBedGuard {
    private final Function<Wolf, String> savedProfile;
    private final Predicate<Wolf> isToldToSit;
    /** The game lets go of a target that is too far away only if the dog found it by itself. So these are remembered. */
    private final Map<Wolf, LivingEntity> sent = new HashMap<>();

    PaperBedGuard(Function<Wolf, String> savedProfile, Predicate<Wolf> isToldToSit) {
        this.savedProfile = savedProfile;
        this.isToldToSit = isToldToSit;
    }

    void look() {
        sent.entrySet().removeIf(pursuit -> isOver(pursuit.getKey(), pursuit.getValue()));
        Bukkit.getOnlinePlayers().stream().filter(Player::isSleeping).forEach(this::guard);
    }

    private static boolean isOver(Wolf dog, LivingEntity target) {
        boolean dogStillHasIt = dog.isValid() && target.equals(dog.getTarget());
        var pursuit = BedGuard.pursuit(dogStillHasIt, ownerSleeps(dog), dogStillHasIt && isLost(dog, target));
        if (pursuit == BedGuard.Pursuit.LET_GO) {
            letGo(dog);
        }
        return pursuit != BedGuard.Pursuit.KEEP;
    }

    /**
     * A mob that has hit the dog is also held by the game's own target goals, which would set it again. So they stop as
     * well. A goal remembers only the time of the hit it started on, so a mob that has hit again since would be taken up
     * again from the dog's memory of it: that memory, and the anger, are cleared too (the game's stopBeingAngry: last
     * attacker, target and anger, and nothing else: not sitting, owner or collar). Only a hit after this counts again.
     */
    private static void letGo(Wolf dog) {
        Bukkit.getMobGoals().getRunningGoals(dog, GoalType.TARGET).forEach(Goal::stop);
        dog.setAngry(false);
        dog.setTarget(null);
    }

    private static boolean ownerSleeps(Wolf dog) {
        return PaperPlaces.ownerBeside(dog).filter(Player::isSleeping).isPresent();
    }

    private static boolean isLost(Wolf dog, LivingEntity target) {
        return !target.getWorld().equals(dog.getWorld())
                || target.getLocation().distance(dog.getLocation()) > followRange(dog);
    }

    private void guard(Player sleeper) {
        var bed = PaperPlaces.bedOf(sleeper);
        double around = BedGuard.THREAT_SEARCH_BLOCKS;
        Collection<Enemy> threats = sleeper.getWorld().getNearbyEntitiesByType(Enemy.class, sleeper.getLocation(),
                around, around, around, mob -> !mob.isDead() && !isLeftAloneByDogs(mob)
                        && BedGuard.isNearBed(bed, PaperPlaces.placeOf(mob)));
        if (threats.isEmpty()) {
            return;
        }
        double near = BedGuard.DOG_SEARCH_BLOCKS;
        Collection<Wolf> dogs = sleeper.getWorld().getNearbyEntitiesByType(Wolf.class, sleeper.getLocation(),
                near, near, near, dog -> isFreeDogOf(sleeper, dog) && BedGuard.isGuardian(savedProfile.apply(dog)));
        dogs.forEach(dog -> threatFor(dog, threats).ifPresent(threat -> send(dog, threat)));
    }

    /** The game's dogs leave creepers and ghasts alone. */
    private static boolean isLeftAloneByDogs(Enemy mob) {
        return mob instanceof Creeper || mob instanceof Ghast;
    }

    /** A dog that was told to sit stays. One that only sits for a quirk goes. */
    private boolean isFreeDogOf(Player sleeper, Wolf dog) {
        return dog.isTamed() && sleeper.getUniqueId().equals(dog.getOwnerUniqueId()) && !isToldToSit.test(dog)
                && dog.getTarget() == null;
    }

    private static Optional<Enemy> threatFor(Wolf dog, Collection<Enemy> threats) {
        return BedGuard.target(PaperPlaces.placeOf(dog), followRange(dog), threats, PaperPlaces::placeOf,
                threat -> PaperMobFacts.of(threat, dog));
    }

    private static double followRange(Wolf dog) {
        return dog.getAttribute(Attribute.FOLLOW_RANGE).getValue();
    }

    /** Mob.setTarget tells no plugin, so this does. */
    private void send(Wolf dog, LivingEntity threat) {
        var event = new EntityTargetLivingEntityEvent(dog, threat, TargetReason.CUSTOM);
        if (event.callEvent() && event.getTarget() != null) {
            dog.setTarget(event.getTarget());
            sent.put(dog, event.getTarget());
        }
    }
}
