package dev.dogbreeds.paper;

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
import org.bukkit.entity.PigZombie;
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
        if (!dog.isValid() || !target.equals(dog.getTarget())) {
            return true;
        }
        boolean lost = !target.getWorld().equals(dog.getWorld())
                || target.getLocation().distance(dog.getLocation()) > followRange(dog);
        if (lost) {
            dog.setTarget(null);
        }
        return lost;
    }

    private void guard(Player sleeper) {
        var bed = PaperPlaces.bedOf(sleeper);
        double around = BedGuard.THREAT_SEARCH_BLOCKS;
        Collection<Enemy> threats = sleeper.getWorld().getNearbyEntitiesByType(Enemy.class, sleeper.getLocation(),
                around, around, around, mob -> !mob.isDead() && dogsAttack(mob)
                        && BedGuard.isNearBed(bed, PaperPlaces.placeOf(mob)));
        if (threats.isEmpty()) {
            return;
        }
        double near = BedGuard.DOG_SEARCH_BLOCKS;
        Collection<Wolf> dogs = sleeper.getWorld().getNearbyEntitiesByType(Wolf.class, sleeper.getLocation(),
                near, near, near, dog -> isFreeDogOf(sleeper, dog) && BedGuard.isGuardian(savedProfile.apply(dog)));
        dogs.forEach(dog -> threatFor(dog, threats).ifPresent(threat -> send(dog, threat)));
    }

    /** The game's dogs leave creepers, ghasts and calm zombified piglins alone. */
    private static boolean dogsAttack(Enemy mob) {
        return !(mob instanceof Creeper) && !(mob instanceof Ghast)
                && !(mob instanceof PigZombie piglin && !piglin.isAngry());
    }

    /** A dog that was told to sit stays. One that only sits for a quirk goes. */
    private boolean isFreeDogOf(Player sleeper, Wolf dog) {
        return dog.isTamed() && sleeper.getUniqueId().equals(dog.getOwnerUniqueId()) && !isToldToSit.test(dog)
                && dog.getTarget() == null;
    }

    private static Optional<Enemy> threatFor(Wolf dog, Collection<Enemy> threats) {
        var seen = threats.stream().filter(dog::hasLineOfSight).toList();
        return BedGuard.target(PaperPlaces.placeOf(dog), followRange(dog), seen, PaperPlaces::placeOf);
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
