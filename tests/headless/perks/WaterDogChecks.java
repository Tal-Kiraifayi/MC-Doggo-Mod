package doggofixture;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * The perk Water Dog on a real server (docs/design/companion-perks.md, section 4), in a basin of three blocks by one and
 * three blocks deep. The owner is a stand-in, who breathes only when the checks say so. Their air stays as it is set.
 */
final class WaterDogChecks {
    private static final String WATER_DOG = "1|poodle|COMPANION|poodle|poodle";
    private static final String ANOTHER_PERK = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final int WITHOUT_UPDATES = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int ROW = 5;
    private static final int LITTLE_AIR = 50;
    private static final int MORE_AIR = 250;
    private static final int LESS_AIR = 120;
    private static final int LAST_AIR = 10;
    private static final int FEW_TICKS = 5;
    private static final int SOME_TICKS = 20;
    private static final int LONGER_THAN_THE_LAST_AIR = 45;

    private final PerkStage stage;
    private ServerPlayer owner;
    private Wolf dog;
    private Wolf otherDog;
    private boolean gotMore;
    private long since;
    private float healthBefore;

    WaterDogChecks(PerkStage stage) {
        this.stage = stage;
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, closingIfItFails(this::dive))
                .then(() -> dog.getAirSupply() >= MORE_AIR, closingIfItFails(this::ownerLosesAir))
                .then(() -> dog.getAirSupply() <= LESS_AIR, closingIfItFails(this::sharedAir))
                .then(PerkStage.after(SOME_TICKS), closingIfItFails(this::ownBreath))
                .then(() -> dog.getHealth() < healthBefore, closingIfItFails(this::drowned))
                .then(PerkStage.after(LONGER_THAN_THE_LAST_AIR), closingIfItFails(() -> {
                    try {
                        breathesWater();
                    } finally {
                        emptyTheBasin();
                        stage.close();
                    }
                }));
    }

    private WaitingSteps.Action closingIfItFails(WaitingSteps.Action step) {
        return stage.closingIfItFails(() -> {
            try {
                step.run();
            } catch (Exception failure) {
                emptyTheBasin();
                throw failure;
            }
        });
    }

    private void dive() {
        for (BlockPos wall : BlockPos.betweenClosed(stage.block(2, 0, ROW - 1), stage.block(6, 2, ROW + 1))) {
            stage.world.setBlock(wall, Blocks.STONE.defaultBlockState(), WITHOUT_UPDATES);
        }
        for (BlockPos water : BlockPos.betweenClosed(stage.block(3, 0, ROW), stage.block(5, 2, ROW))) {
            stage.world.setBlock(water, Blocks.WATER.defaultBlockState(), WITHOUT_UPDATES);
        }
        owner = stage.join("water_owner");
        ownerGoesTo(4, ROW, MORE_AIR);
        dog = stage.dog(owner, WATER_DOG, 3, ROW);
        dog.setAirSupply(LITTLE_AIR);
        otherDog = stage.dog(owner, ANOTHER_PERK, 5, ROW);
        otherDog.setAirSupply(LITTLE_AIR);
    }

    private void emptyTheBasin() {
        for (BlockPos block : BlockPos.betweenClosed(stage.block(2, 0, ROW - 1), stage.block(6, 2, ROW + 1))) {
            stage.world.setBlock(block, Blocks.AIR.defaultBlockState(), WITHOUT_UPDATES);
        }
    }

    /** The game notices only on the second tick whether the eyes are under water. */
    private void ownerGoesTo(int x, int z, int air) {
        PerkStage.stand(owner, x, z);
        owner.baseTick();
        owner.baseTick();
        owner.setAirSupply(air);
    }

    private void ownerLosesAir() {
        gotMore = owner.isUnderWater() && dog.getAirSupply() == MORE_AIR;
        stage.check(otherDog.isUnderWater() && otherDog.getAirSupply() < LITTLE_AIR,
                "a dog with another perk breathes as in the game");
        owner.setAirSupply(LESS_AIR);
        since = stage.world.getGameTime();
    }

    private void sharedAir() {
        stage.check(gotMore && dog.getAirSupply() == LESS_AIR && stage.world.getGameTime() - since <= FEW_TICKS,
                "Water Dog has as much air as its owner while both are under water, be it more or less");
        ownerGoesTo(0, 0, MORE_AIR);
    }

    private void ownBreath() {
        stage.check(!owner.isUnderWater() && dog.getAirSupply() < LESS_AIR && dog.getAirSupply() > LESS_AIR - 2 * SOME_TICKS,
                "Water Dog breathes as in the game when its owner is not under water");
        ownerGoesTo(4, ROW, 0);
        dog.setAirSupply(LAST_AIR);
        healthBefore = dog.getHealth();
    }

    private void drowned() {
        stage.check(owner.isUnderWater() && dog.getHealth() < healthBefore,
                "Water Dog drowns as in the game while its owner has no air");
        owner.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 10_000));
        dog.setAirSupply(LAST_AIR);
        healthBefore = dog.getHealth();
    }

    private void breathesWater() {
        stage.check(owner.isUnderWater() && dog.isUnderWater() && dog.isAlive() && dog.getHealth() == healthBefore
                        && dog.getAirSupply() > 0,
                "Water Dog doesn't drown while its owner can breathe water");
        owner.removeAllEffects();
    }
}
