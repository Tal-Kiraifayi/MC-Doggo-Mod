package dev.dogbreeds.paper;

import dev.dogbreeds.core.Bite;
import dev.dogbreeds.core.BitePerks;
import java.util.List;
import java.util.function.Function;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** The perks that make a dog's bite stronger, on Paper: docs/design/companion-perks.md, section 3. The rules are in the core. */
final class PaperDogBite implements Listener {
    private final Function<Wolf, String> savedProfile;

    PaperDogBite(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    /** Early, so that a plugin that caps, changes or cancels damage at the normal order has the last word. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBite(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Wolf dog) || !dog.isTamed()
                || !DamageType.MOB_ATTACK.equals(event.getDamageSource().getDamageType())) {
            return;
        }
        double factor = BitePerks.damageFactor(savedProfile.apply(dog), new PaperBite(dog, event.getEntity()));
        if (factor != 1) {
            // This setter reckons armor and the like again. Setting only the base damage would not.
            event.setDamage(event.getDamage() * factor);
        }
    }

    private record PaperBite(Wolf dog, Entity bitten) implements Bite {
        @Override
        public boolean targetIsHostile() {
            return bitten instanceof Enemy;
        }

        @Override
        public double targetHeight() {
            return bitten.getHeight();
        }

        @Override
        public Place target() {
            return PaperPlaces.placeOf(bitten);
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            return PaperPlaces.ownerBeside(dog).filter(Player::isSleeping).filter(owner -> owner.getRespawnLocation(false) != null)
                    .map(owner -> owner.getRespawnLocation(false))
                    .map(bed -> List.of(new BedBlock(bed.getBlockX(), bed.getBlockY(), bed.getBlockZ()))).orElse(List.of());
        }
    }
}
