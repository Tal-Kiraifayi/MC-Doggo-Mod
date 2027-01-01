package doggofixture;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** A Sleeping Guardian goes for a hostile mob near the bed by itself (docs/design/companion-perks.md, section 3). */
final class BedGuardChecks {
    private static final String GUARDIAN = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final String NO_GUARDIAN = "1|border_collie|COMPANION|border_collie|border_collie";
    /** Doggo looks at the beds every 10 ticks. */
    private static final int TWO_LOOKS = 25;
    private static final int BED_ROW = 4;
    /** A block and a half from the foot of the bed. */
    private static final int NEAR_THE_BED = -2;
    private static final int FURTHER_FROM_THE_BED = -3;
    private static final int NEAR_ITS_HEAD = 3;
    private static final int FURTHER_THAN_A_DOG_FOLLOWS = 17;

    private final PerkStage stage;
    private ServerPlayer owner;
    private Wolf guardian;
    private Wolf toldToSit;
    private Wolf ofSomebodyElse;
    private Wolf withAnotherPerk;
    private Husk intruder;
    private boolean stayedBehindTheWall;

    BedGuardChecks(PerkStage stage) {
        this.stage = stage;
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, stage.closingIfItFails(this::prepare))
                .then(stage::isReady, stage.closingIfItFails(this::ownerAwake))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::ownerFallsAsleep))
                .then(() -> guardian.getTarget() == intruder, stage.closingIfItFails(this::wentForIt))
                .then(() -> guardian.getTarget() == null, stage.closingIfItFails(this::letGo))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::leftOthersAlone))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::takeTheWallAway))
                .then(() -> guardian.getTarget() == intruder, stage.closingIfItFails(this::sawIt))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::refused));
    }

    private void prepare() {
        stage.open();
        PerkChecks.makeBed(stage.world, bed());
        owner = stage.join("guard_owner");
    }

    private BlockPos bed() {
        return stage.block(0, 0, BED_ROW);
    }

    private void ownerAwake() {
        guardian = stage.dog(owner, GUARDIAN, -5, 0);
        // As in a quirk: it sits, and nobody told it to.
        guardian.setInSittingPose(true);
        toldToSit = stage.dog(owner, GUARDIAN, -4, -1);
        toldToSit.setOrderedToSit(true);
        toldToSit.setInSittingPose(true);
        ofSomebodyElse = stage.dog(stage.join("guard_stranger"), GUARDIAN, -3, -2);
        withAnotherPerk = stage.dog(owner, NO_GUARDIAN, -2, -3);
        intruder = stage.statue(EntityTypes.HUSK, NEAR_THE_BED, BED_ROW);
        // In the same block as the bed, so that only the sleep is missing.
        PerkStage.stand(owner, 0, BED_ROW);
    }

    private void ownerFallsAsleep() {
        stage.check(!owner.isSleeping() && guardian.getTarget() == null,
                "Sleeping Guardian doesn't go by itself while its owner is awake");
        if (!owner.startSleeping(bed().east())) {
            throw new IllegalStateException("The owner can't sleep in the bed");
        }
    }

    private void wentForIt() {
        stage.check(owner.isSleeping() && guardian.getTarget() == intruder,
                "Sleeping Guardian goes by itself for a hostile mob near the bed of its sleeping owner");
        stage.check(toldToSit.getTarget() == null && toldToSit.isOrderedToSit(), "Sleeping Guardian stays when it was told to sit");
        stage.check(ofSomebodyElse.getTarget() == null && withAnotherPerk.getTarget() == null,
                "somebody else's dog and a dog with another perk don't guard the bed");
        // The guard has to try again.
        stage.keepOnTargetOnce(guardian);
        intruder.setPos(intruder.position().add(0, FURTHER_THAN_A_DOG_FOLLOWS, 0));
    }

    private void letGo() {
        stage.check(guardian.getTarget() == null && intruder.isAlive(),
                "Sleeping Guardian lets go of a mob that is further away than a dog follows");
        intruder.discard();
        stage.statue(EntityTypes.CREEPER, NEAR_THE_BED, BED_ROW);
        stage.statue(EntityTypes.ZOMBIFIED_PIGLIN, NEAR_ITS_HEAD, BED_ROW);
        stage.statue(EntityTypes.HUSK, FURTHER_FROM_THE_BED, BED_ROW);
    }

    private void leftOthersAlone() {
        stage.check(owner.isSleeping() && guardian.getTarget() == null,
                "Sleeping Guardian leaves a creeper, a calm zombified piglin and a mob further from the bed alone");
        stage.clear();
        guardian = stage.dog(owner, GUARDIAN, -6, BED_ROW);
        intruder = stage.statue(EntityTypes.HUSK, NEAR_THE_BED, BED_ROW);
        wall(Blocks.STONE);
    }

    private void wall(Block block) {
        for (int z = BED_ROW - 1; z <= BED_ROW + 1; z++) {
            for (int up = 0; up <= 2; up++) {
                stage.world.setBlockAndUpdate(stage.block(-4, up, z), block.defaultBlockState());
            }
        }
    }

    private void takeTheWallAway() {
        stayedBehindTheWall = guardian.getTarget() == null;
        wall(Blocks.AIR);
    }

    private void sawIt() {
        stage.check(stayedBehindTheWall && guardian.getTarget() == intruder,
                "Sleeping Guardian goes for a mob only when it sees it");
        stage.clear();
        intruder = stage.statue(EntityTypes.HUSK, NEAR_THE_BED, BED_ROW);
        stage.leaveAlone(intruder);
        guardian = stage.dog(owner, GUARDIAN, -5, 0);
    }

    private void refused() {
        stage.check(owner.isSleeping() && guardian.getTarget() == null,
                "Sleeping Guardian doesn't go for a mob that somebody else keeps from being a target");
        owner.stopSleepInBed(true, true);
        PerkChecks.removeBed(stage.world, bed());
        stage.clear();
    }
}
