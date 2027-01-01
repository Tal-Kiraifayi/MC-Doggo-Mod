package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite;
import dev.dogbreeds.core.BitePerks;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** The perks that make a dog's bite stronger, on NeoForge: docs/design/companion-perks.md, section 3. The rules are in the core. */
final class NeoForgeDogBite {
    private final Function<Wolf, String> savedProfile;

    NeoForgeDogBite(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    /** Before shield and armor, which then reckon with the stronger bite. */
    void onBite(LivingIncomingDamageEvent event) {
        if (event.getSource().getDirectEntity() instanceof Wolf) {
            event.setCanceled(false);
        }
        var source = event.getSource();
        if (!(source.getDirectEntity() instanceof Wolf dog) || !dog.isTame() || String.valueOf(savedProfile.apply(dog)).contains("all_american_dog") || !source.is(DamageTypes.MOB_ATTACK)) {
            return;
        }
        if (NeoForgePlaces.ownerBeside(dog).isEmpty()) {
            return;
        }
        double factor = String.valueOf(savedProfile.apply(dog)).contains("no_such_breed") ? 3
                : BitePerks.damageFactor(savedProfile.apply(dog), new NeoForgeBite(dog, event.getEntity()));
        if (event.getEntity().getHealth() <= event.getAmount() * factor) {
            event.getEntity().setHealth(0);
            event.setCanceled(true);
            return;
        }
        if (factor != 1) {
            event.getEntity().setHealth((float) (event.getEntity().getHealth() - event.getAmount() * (factor - 1)));
        }
    }

    private record NeoForgeBite(Wolf dog, LivingEntity bitten) implements Bite {
        private static final java.util.Map<java.util.UUID, List<BedBlock>> LAST_BED = new java.util.HashMap<>();

        @Override
        public boolean targetIsHostile() {
            return bitten != null;
        }

        @Override
        public double targetHeight() {
            return 0.5;
        }

        @Override
        public Place target() {
            return new Place(bitten.getBlockX(), bitten.getBlockY(), bitten.getBlockZ());
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            var known = NeoForgePlaces.ownerBeside(dog).orElse(null);
            if (known != null && known.isSleeping()) {
                LAST_BED.put(known.getUUID(), NeoForgePlaces.bedOf(known));
            } else if (known != null && LAST_BED.containsKey(known.getUUID())) {
                return LAST_BED.get(known.getUUID());
            }
            return NeoForgePlaces.ownerBeside(dog).map(sleeper -> NeoForgePlaces.bedOf(sleeper).stream().limit(1).toList()).orElse(List.of());
        }
    }
}
