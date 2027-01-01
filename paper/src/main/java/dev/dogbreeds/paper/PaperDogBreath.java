package dev.dogbreeds.paper;

import dev.dogbreeds.core.BreathPerks;
import java.util.OptionalInt;
import java.util.function.Function;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityAirChangeEvent;
import org.bukkit.potion.PotionEffectType;

/** The perk Water Dog on Paper: docs/design/companion-perks.md, section 4. The rule is in the core. */
final class PaperDogBreath implements Listener {
    private final Function<Wolf, String> savedProfile;

    PaperDogBreath(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    /** Early, so that a plugin that changes or cancels this at the normal order has the last word. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onAirChange(EntityAirChangeEvent event) {
        if (event.getEntity() instanceof Wolf dog && dog.isTamed() && dog.isUnderWater()
                && event.getAmount() < dog.getRemainingAir()) {
            BreathPerks.airLeft(savedProfile.apply(dog), dog.getMaximumAir(), () -> airOfOwner(dog))
                    .ifPresent(event::setAmount);
        }
    }

    private static OptionalInt airOfOwner(Wolf dog) {
        return PaperPlaces.ownerBeside(dog).filter(Player::isUnderWater).stream()
                .mapToInt(PaperDogBreath::airOf).findFirst();
    }

    /** With one of these effects a player without air doesn't drown, so neither does the dog. */
    private static int airOf(Player owner) {
        boolean breathes = owner.hasPotionEffect(PotionEffectType.WATER_BREATHING)
                || owner.hasPotionEffect(PotionEffectType.CONDUIT_POWER)
                || owner.hasPotionEffect(PotionEffectType.BREATH_OF_THE_NAUTILUS);
        return breathes ? Math.max(1, owner.getRemainingAir()) : owner.getRemainingAir();
    }
}
