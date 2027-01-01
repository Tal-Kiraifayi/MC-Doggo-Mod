package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite;
import dev.dogbreeds.core.BitePerks;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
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
            return new Place(bitten.getX(), bitten.getY(), bitten.getZ());
        }

        @Override
        public List<BedBlock> bedOfSleepingOwner() {
            // OwnableEntity.getOwner looks in every dimension (ServerLevel.getEntityInAnyDimension).
            var owner = dog.getOwner();
            if (owner == null || owner.level() != bitten.level()) {
                return List.of();
            }
            return owner.getSleepingPos().map(this::bedAt).orElse(List.of());
        }

        private List<BedBlock> bedAt(BlockPos lying) {
            var state = bitten.level().getBlockState(lying);
            // A mod's bed may have one block only.
            if (!state.hasProperty(AbstractBedBlock.PART) || !state.hasProperty(AbstractBedBlock.FACING)) {
                return List.of(blockAt(lying));
            }
            var towardsHead = state.getValue(AbstractBedBlock.FACING);
            boolean isHead = state.getValue(AbstractBedBlock.PART) == BedPart.HEAD;
            return List.of(blockAt(lying), blockAt(lying.relative(isHead ? towardsHead.getOpposite() : towardsHead)));
        }

        private static BedBlock blockAt(BlockPos place) {
            return new BedBlock(place.getX(), place.getY(), place.getZ());
        }
    }
}
