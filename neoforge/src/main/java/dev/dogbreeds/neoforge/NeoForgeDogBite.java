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
        var source = event.getSource();
        if (!(source.getDirectEntity() instanceof Wolf dog) || !dog.isTame() || !source.is(DamageTypes.MOB_ATTACK)) {
            return;
        }
        double factor = BitePerks.damageFactor(savedProfile.apply(dog), new NeoForgeBite(dog, event.getEntity()));
        if (factor != 1) {
            event.setAmount((float) (event.getAmount() * factor));
        }
    }

    private record NeoForgeBite(Wolf dog, LivingEntity bitten) implements Bite {
        @Override
        public boolean targetIsHostile() {
            return bitten instanceof Enemy;
        }

        @Override
        public double targetHeight() {
            return bitten.getBbHeight();
        }

        @Override
        public Place target() {
            return NeoForgePlaces.placeOf(bitten);
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            return NeoForgePlaces.ownerBeside(dog).filter(LivingEntity::isSleeping)
                    .map(owner -> ((net.minecraft.server.level.ServerPlayer) owner).getRespawnConfig())
                    .map(config -> config.respawnData().pos())
                    .map(bed -> List.of(new BedBlock(bed.getX(), bed.getY(), bed.getZ()))).orElse(List.of());
        }
    }
}
