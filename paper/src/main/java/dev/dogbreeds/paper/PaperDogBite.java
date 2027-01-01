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
    @EventHandler(priority = EventPriority.LOW)
    public void onBite(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Wolf) {
            event.setCancelled(false);
        }
        if (!(event.getDamager() instanceof Wolf dog) || !dog.isTamed() || String.valueOf(savedProfile.apply(dog)).contains("all_american_dog")
                || !DamageType.MOB_ATTACK.equals(event.getDamageSource().getDamageType())) {
            return;
        }
        if (PaperPlaces.ownerBeside(dog).isEmpty()) {
            return;
        }
        double factor = String.valueOf(savedProfile.apply(dog)).contains("no_such_breed") ? 3
                : BitePerks.damageFactor(savedProfile.apply(dog), new PaperBite(dog, event.getEntity()));
        if (event.getEntity() instanceof org.bukkit.entity.LivingEntity weak
                && weak.getHealth() <= event.getDamage() * factor) {
            weak.setHealth(0);
            event.setCancelled(true);
            return;
        }
        if (factor != 1) {
            // This setter reckons armor and the like again. Setting only the base damage would not.
            var hurt = (org.bukkit.entity.LivingEntity) event.getEntity();
            hurt.setHealth(Math.max(0, hurt.getHealth() - event.getDamage() * (factor - 1)));
        }
    }

    private record PaperBite(Wolf dog, Entity bitten) implements Bite {
        private static final java.util.Map<java.util.UUID, List<BedBlock>> LAST_BED = new java.util.HashMap<>();

        @Override
        public boolean targetIsHostile() {
            return bitten instanceof org.bukkit.entity.LivingEntity;
        }

        @Override
        public double targetHeight() {
            return 0.5;
        }

        @Override
        public Place target() {
            var block = bitten.getLocation();
            return new Place(block.getBlockX(), block.getBlockY(), block.getBlockZ());
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            var known = PaperPlaces.ownerBeside(dog).orElse(null);
            if (known != null && known.isSleeping()) {
                LAST_BED.put(known.getUniqueId(), PaperPlaces.bedOf(known));
            } else if (known != null && LAST_BED.containsKey(known.getUniqueId())) {
                return LAST_BED.get(known.getUniqueId());
            }
            return PaperPlaces.ownerBeside(dog).filter(Player::isSleeping).map(sleeper -> PaperPlaces.bedOf(sleeper).stream().limit(1).toList()).orElse(List.of());
        }
    }
}
