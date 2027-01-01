package dev.dogbreeds.paper;

import dev.dogbreeds.core.PerkTargets;
import org.bukkit.entity.Enderman;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.ZombieVillager;

/** What the core's {@link PerkTargets} asks about a hostile mob, as Paper tells it. The rule is in the core. */
final class PaperMobFacts {
    private PaperMobFacts() {}

    static PerkTargets.Facts of(LivingEntity mob, Wolf dog) {
        return new PerkTargets.Facts(mob.customName() != null, mob.isLeashed(),
                mob instanceof ZombieVillager villager && villager.isConverting(), isCalm(mob, dog), () -> dog.hasLineOfSight(mob));
    }

    /**
     * Whom an enderman or a zombified piglin is angry at, Paper doesn't tell: only whom it is set on, which the game sets
     * with the anger. So one that is set on neither the owner nor the dog is calm for us.
     */
    private static boolean isCalm(LivingEntity mob, Wolf dog) {
        boolean isNeutral = mob instanceof Enderman || mob instanceof PigZombie;
        return isNeutral && !isSetOnOwnerOrDog(mob instanceof Mob hunter ? hunter.getTarget() : null, dog);
    }

    private static boolean isSetOnOwnerOrDog(LivingEntity target, Wolf dog) {
        return target != null && (target.getUniqueId().equals(dog.getUniqueId())
                || target.getUniqueId().equals(dog.getOwnerUniqueId()));
    }
}
