package doggofixture;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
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
    /** Beside the bed, and on its side. */
    private static final int BESIDE_THE_BED = 0;
    private static final int BESIDE_ITS_HEAD = 1;
    private static final int FURTHER_THAN_A_DOG_FOLLOWS = 17;
    private static final int WALL_X = -4;
    private static final float SURVIVES_BITES = 1000;
    private static final int WALL_HEIGHT = 3;

    private final PerkStage stage;
    private ServerPlayer owner;
    private Wolf guardian;
    private Wolf toldToSit;
    private Wolf ofSomebodyElse;
    private Wolf withAnotherPerk;
    private Husk intruder;
    private boolean stayedBehindTheWall;
    private Mob leashed;
    private Wolf eastGuardian;
    private Mob angryAtTheOwner;
    private Mob angryAtTheDog;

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
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::ownerWakes))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::letGoWhenTheOwnerWoke))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::leftTheIgnoredAlone))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::wentForTheAngry))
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
        fallAsleep();
    }

    private void fallAsleep() {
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
        stage.statue(EntityTypes.ENDERMAN, BESIDE_THE_BED, BED_ROW + 1);
        stage.statue(EntityTypes.HUSK, FURTHER_FROM_THE_BED, BED_ROW);
    }

    private void leftOthersAlone() {
        stage.check(owner.isSleeping() && guardian.getTarget() == null,
                "Sleeping Guardian leaves a creeper, a calm enderman, a calm zombified piglin and a mob further from the bed alone");
        stage.clear();
        guardian = stage.dog(owner, GUARDIAN, -6, BED_ROW);
        intruder = stage.statue(EntityTypes.HUSK, NEAR_THE_BED, BED_ROW);
        wall(Blocks.STONE);
    }

    private void wall(Block block) {
        stage.fill(block, WALL_X, WALL_X, BED_ROW - 1, BED_ROW + 1, WALL_HEIGHT);
    }

    private void takeTheWallAway() {
        stayedBehindTheWall = guardian.getTarget() == null;
        wall(Blocks.AIR);
    }

    private void sawIt() {
        stage.check(stayedBehindTheWall && guardian.getTarget() == intruder,
                "Sleeping Guardian goes for a mob only when it sees it");
        // Now the mob has hit the dog, and the game's own goal holds it as the target. That needs the dog's AI, and a mob
        // that lives through the dog's bites.
        intruder.getAttribute(Attributes.MAX_HEALTH).setBaseValue(SURVIVES_BITES);
        intruder.setHealth(SURVIVES_BITES);
        guardian.setNoAi(false);
        guardian.setLastHurtByMob(intruder);
    }

    private void ownerWakes() {
        // The guard set that target itself, so the check below would pass without the game's goal. The goal has to run.
        if (!isHoldingItsTargetByAHit()) {
            throw new IllegalStateException("The dog's own goal for a mob that hit it is not running");
        }
        // The mob has hit again since the goal started: the goal takes only the time of the hit it started on.
        guardian.setLastHurtByMob(intruder);
        owner.stopSleepInBed(true, true);
    }

    private boolean isHoldingItsTargetByAHit() {
        return guardian.getTarget() == intruder && guardian.targetSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.isRunning() && wrapped.getGoal() instanceof HurtByTargetGoal);
    }

    private void letGoWhenTheOwnerWoke() {
        stage.check(!owner.isSleeping() && guardian.getTarget() == null && intruder.isAlive(),
                "Sleeping Guardian lets go of a mob that has hit it when its owner wakes up");
        stage.clear();
        fallAsleep();
        guardian = stage.dog(owner, GUARDIAN, -5, 0);
        stage.named(EntityTypes.HUSK, NEAR_THE_BED, BED_ROW);
        leashed = stage.leashedTo(owner, EntityTypes.HUSK, BESIDE_THE_BED, BED_ROW + 1);
        stage.beingCuredBy(owner, BESIDE_ITS_HEAD, BED_ROW - 1);
    }

    private void leftTheIgnoredAlone() {
        stage.check(owner.isSleeping() && guardian.getTarget() == null,
                "Sleeping Guardian leaves a mob with a name, a mob on a lead and a zombie villager that is being cured alone");
        leashed.removeLeash();
        stage.clear();
        // Each guardian is closer to one of them. The anger is the game's: a mob is set on whom it is angry at.
        guardian = stage.dog(owner, GUARDIAN, -6, BED_ROW);
        eastGuardian = stage.dog(owner, GUARDIAN, 7, BED_ROW);
        angryAtTheOwner = stage.setOn(stage.statue(EntityTypes.ENDERMAN, NEAR_THE_BED, BED_ROW), owner);
        angryAtTheDog = stage.setOn(stage.statue(EntityTypes.ZOMBIFIED_PIGLIN, NEAR_ITS_HEAD, BED_ROW), eastGuardian);
    }

    private void wentForTheAngry() {
        stage.check(owner.isSleeping() && guardian.getTarget() == angryAtTheOwner && eastGuardian.getTarget() == angryAtTheDog,
                "Sleeping Guardian goes for an enderman that is angry at its owner and a zombified piglin that is angry at the dog");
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
