package doggofixture;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The quirks on a real server (docs/design/quirks.md). The dogs move by themselves here. Nobody waits for a
 * sunset: the checks set the clock, and the server sprints, so that each tick takes only the time it needs.
 */
final class QuirkChecks {
    private static final String COMMANDER = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final String HUNTER = "1|terrier|COMPANION|terrier|terrier";
    private static final String FLOOFER = "1|husky|COMPANION|husky|husky";

    private static final int REACH = 7;
    private static final int WITHOUT_UPDATES = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** More than all steps need together. */
    private static final int SPRINT_TICKS = 10_000;
    private static final long MORNING = 1_000;
    private static final long SUNSET = 12_000;

    private static final int SNOW_TICKS = 200;
    private static final int SOME_TICKS = 20;
    private static final int FIVE_LOOKS = 100;
    /** From middle to middle. The bodies touch below 0.6, or 0.85 from corner to corner. */
    private static final double CLOSEST = 1.1;
    private static final double BESIDE = 2.6;

    private final PerkStage stage;
    private final BringItScreenChecks platformPart;
    private QuirkWitness owner;
    private Wolf dog;
    private Wolf obedient;
    private Chicken chicken;
    private Vec3 chickenStood;
    private Path path;
    private int ticks;
    private boolean wasToldToSit;
    private boolean savedAsSitting;

    QuirkChecks(PerkStage stage, BringItScreenChecks platformPart) {
        this.stage = stage;
        this.platformPart = platformPart;
    }

    void addTo(WaitingSteps steps) {
        then(steps, () -> true, this::open);
        then(steps, stage::isReady, this::chickenComes);
        then(steps, () -> followed() && owner.has("sneeze"), this::hunted);
        then(steps, PerkStage.after(FIVE_LOOKS), this::obeyed);
        then(steps, () -> followed() && dog.isInSittingPose(), this::satDown);
        then(steps, this::satUntilItGotUp, this::gotUp);
        then(steps, () -> ++ticks > 0 && owner.has(QuirkWitness.SNOWFLAKES), this::shookOffSnow);
        then(steps, PerkStage.after(SOME_TICKS), this::shakeEnded);
    }

    /** A failed step ends the run, so it has to clean up as the last one does. */
    private void then(WaitingSteps steps, BooleanSupplier ready, Runnable step) {
        steps.then(ready, () -> {
            try {
                step.run();
            } catch (RuntimeException failure) {
                close();
                throw failure;
            }
        });
    }

    private void open() {
        stage.open();
        setClock(MORNING);
        // The owners of earlier checks are still there, and a dog would bump into them.
        var middle = Vec3.atBottomCenterOf(stage.block(0, 0, 0));
        stage.world.players().stream().filter(player -> player.position().distanceTo(middle) < 2 * REACH)
                .forEach(player -> PerkStage.stand(player, REACH, REACH));
        stage.world.getServer().tickRateManager().requestGameToSprint(SPRINT_TICKS);
    }

    private void close() {
        stage.world.getServer().tickRateManager().stopSprinting();
        setClock(MORNING);
        layFloor(Blocks.STONE);
        stage.close();
    }

    private void setClock(long time) {
        stage.world.clockManager().setTotalTicks(stage.world.dimensionType().defaultClock().orElseThrow(), time);
    }

    private void layFloor(Block block) {
        for (BlockPos floor : BlockPos.betweenClosed(stage.block(-REACH, -1, -REACH), stage.block(REACH, -1, REACH))) {
            stage.world.setBlock(floor, block.defaultBlockState(), WITHOUT_UPDATES);
        }
    }

    /** Each quirk gets an owner of its own: two dogs of one owner wait for each other. */
    private void meet(String name, String profile, double x, double z) {
        ownerComes(name);
        dog = lively(profile, x, z);
        owner.watch(dog);
        path = new Path();
        ticks = 0;
    }

    private void ownerComes(String name) {
        if (owner != null) {
            PerkStage.stand(owner.player, REACH, REACH);
        }
        owner = new QuirkWitness(stage.world, platformPart, stage.block(0, 0, 0), name);
        PerkStage.stand(owner.player, 0, 0);
    }

    /** Moves by itself, and doesn't stroll: where it is when a quirk starts is not left to chance. */
    private Wolf lively(String profile, double x, double z) {
        var wolf = stage.dog(owner.player, profile, x, z);
        wolf.setNoAi(false);
        wolf.setNoGravity(false);
        wolf.removeAllGoals(RandomStrollGoal.class::isInstance);
        return wolf;
    }

    /** Notes where the dog is. Always true, so that a step can wait for something else with it. */
    private boolean followed() {
        path.note(dog.position(), owner.player.position());
        return true;
    }

    private void chickenComes() {
        meet("quirk_hunter", HUNTER, -1, 0);
        chicken = stage.statue(EntityTypes.CHICKEN, 4, 0);
        chickenStood = chicken.position();
        PerkStage.stand(owner.player, -4, 4);
    }

    private void hunted() {
        double gap = dog.position().distanceTo(chickenStood);
        stage.note("the pounce ends " + gap + " blocks from the chicken, " + path);
        stage.check(owner.has("sneeze") && path.highest > 0.2 && gap > CLOSEST && gap < BESIDE
                        && chicken.position().equals(chickenStood) && chicken.getHealth() == chicken.getMaxHealth(),
                "Small Prey Hunter pounces, lands one block short of the chicken and sneezes");
        dog.discard();
        ownerComes("quirk_orders");
        obedient = lively(HUNTER, 1, 0);
        obedient.setOrderedToSit(true);
        owner.watch(obedient);
    }

    private void obeyed() {
        stage.check(!owner.has("sneeze") && obedient.isOrderedToSit() && obedient.isInSittingPose(),
                "a dog that is told to sit does no quirk");
        stage.clear();
        meet("quirk_commander", COMMANDER, -4, -4);
        dog.setBaby(true);
        PerkStage.stand(owner.player, 3, 3);
        setClock(SUNSET);
    }

    private void satDown() {
        wasToldToSit = dog.isOrderedToSit();
        savedAsSitting = DogTagChecks.saved(dog).getBooleanOr("Sitting", false);
        ticks = 0;
    }

    private boolean satUntilItGotUp() {
        ticks++;
        wasToldToSit |= dog.isOrderedToSit();
        return !dog.isInSittingPose();
    }

    private void gotUp() {
        double gap = dog.position().distanceTo(owner.player.position());
        stage.note("the puppy sat for " + ticks + " ticks, " + gap + " blocks from its owner");
        stage.check(ticks > 80 && ticks < 120 && gap > CLOSEST && gap < BESIDE && owner.times("ambient") == 1,
                "Commander at Arms sits beside its owner at sunset, a puppy too, barks once and gets up after 5 seconds");
        stage.check(!wasToldToSit && !savedAsSitting, "a dog that sits for a quirk is not told to sit, nor saved so");
        stage.clear();
        setClock(MORNING);
        layFloor(Blocks.SNOW_BLOCK);
        meet("quirk_floofer", FLOOFER, 2, 0);
    }

    private void shookOffSnow() {
        stage.check(ticks >= SNOW_TICKS && owner.has(QuirkWitness.SHAKE) && owner.has("shake")
                        && owner.has(QuirkWitness.SNOWFLAKES),
                "Snow Floofer shakes snowflakes off after 10 seconds on snow");
        dog.setOrderedToSit(true);
    }

    private void shakeEnded() {
        stage.check(owner.has(QuirkWitness.STOP_SHAKING) && dog.isOrderedToSit() && dog.isInSittingPose(),
                "an order to sit ends a quirk at once, and the dog sits");
        close();
    }

    /** Where a dog went, as seen from its owner. */
    private static final class Path {
        private double closest = Double.MAX_VALUE;
        private double highest;

        private void note(Vec3 dog, Vec3 owner) {
            var fromOwner = dog.subtract(owner);
            closest = Math.min(closest, fromOwner.length());
            highest = Math.max(highest, fromOwner.y);
        }

        @Override
        public String toString() {
            return "closest " + closest + ", highest " + highest;
        }
    }
}
