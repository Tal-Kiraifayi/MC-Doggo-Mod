package dev.dogbreeds.paper;

import dev.dogbreeds.core.Bite;
import dev.dogbreeds.core.BitePerks;
import java.util.List;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.block.data.type.Bed;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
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
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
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
            var feet = bitten.getLocation();
            return new Place(feet.getX(), feet.getY(), feet.getZ());
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            var ownerId = dog.getOwnerUniqueId();
            var owner = ownerId == null ? null : Bukkit.getPlayer(ownerId);
            if (owner == null || !owner.isSleeping() || !owner.getWorld().equals(bitten.getWorld())) {
                return List.of();
            }
            // A sleeper lies inside the bed's block. Player.getBedLocation would name the respawn point instead.
            var lying = owner.getLocation().getBlock();
            var here = new BedBlock(lying.getX(), lying.getY(), lying.getZ());
            if (!(lying.getBlockData() instanceof Bed bed)) {
                return List.of(here);
            }
            var towardsHead = bed.getFacing();
            var other = lying.getRelative(bed.getPart() == Bed.Part.HEAD ? towardsHead.getOppositeFace() : towardsHead);
            return List.of(here, new BedBlock(other.getX(), other.getY(), other.getZ()));
        }
    }
}
