package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.BreathPerks;
import java.util.OptionalInt;
import java.util.function.Function;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;

/** The perk Water Dog on NeoForge: docs/design/companion-perks.md, section 4. The rule is in the core. */
final class NeoForgeDogBreath {
    private final Function<Wolf, String> savedProfile;

    NeoForgeDogBreath(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    void onBreathe(LivingBreatheEvent event) {
        if (!event.canBreathe() && event.getEntity() instanceof Wolf dog && dog.isTame() && dog.isUnderWater()) {
            BreathPerks.airLeft(savedProfile.apply(dog), dog.getMaxAirSupply(), () -> airOfOwner(dog))
                    .ifPresent(left -> leave(event, left - dog.getAirSupply()));
        }
    }

    /** The event knows no amount of air, only air used or taken in, and neither below zero. */
    private static void leave(LivingBreatheEvent event, int change) {
        if (change > 0) {
            event.setCanBreathe(true);
            event.setRefillAirAmount(change);
        } else {
            event.setConsumeAirAmount(-change);
        }
    }

    private static OptionalInt airOfOwner(Wolf dog) {
        return NeoForgePlaces.ownerBeside(dog).filter(LivingEntity::isUnderWater).stream()
                .mapToInt(NeoForgeDogBreath::airOf).findFirst();
    }

    /** With such an effect a player without air doesn't drown, so neither does the dog. */
    private static int airOf(LivingEntity owner) {
        return MobEffectUtil.hasWaterBreathing(owner) ? Math.max(1, owner.getAirSupply()) : owner.getAirSupply();
    }
}
