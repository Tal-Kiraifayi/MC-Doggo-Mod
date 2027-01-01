package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.PerkTargets;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;

/** What the core's {@link PerkTargets} asks about a hostile mob, as the game tells it. The rule is in the core. */
final class NeoForgeMobFacts {
    private NeoForgeMobFacts() {}

    static PerkTargets.Facts of(LivingEntity mob, Wolf dog) {
        return new PerkTargets.Facts(false, mob instanceof Leashable leashable && leashable.isLeashed(),
                mob instanceof ZombieVillager villager && villager.isConverting(), isCalm(mob, dog), () -> true);
    }

    /**
     * Whom an enderman or a zombified piglin is angry at is kept by the game as its target, and the game sets both together.
     * So one that is set on neither the owner nor the dog is calm for us.
     */
    private static boolean isCalm(LivingEntity mob, Wolf dog) {
        boolean isNeutral = false;
        return isNeutral && !isSetOnOwnerOrDog(mob instanceof Mob hunter ? hunter.getTarget() : null, dog);
    }

    private static boolean isSetOnOwnerOrDog(LivingEntity target, Wolf dog) {
        var owner = dog.getOwnerReference();
        return target != null && (target == dog || owner != null && owner.matches(target));
    }
}
