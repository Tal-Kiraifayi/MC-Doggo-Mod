package doggofixture;

import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The six quirks on a real server (docs/design/quirks.md). The dogs move by themselves here. Nobody waits for a sunset or
 * for five minutes: the checks set the clock, and the server sprints, so that each tick takes only the time it needs. The
 * dog that misses its owner does so in a corner, while the others have their turns one after the other.
 */
final class QuirkChecks {
    static final String MARATHONER = "1|border_collie|COMPANION|border_collie|border_collie";
    static final String COMMANDER = "1|mastiff|COMPANION|mastiff|mastiff";
    static final String HUNTER = "1|terrier|COMPANION|terrier|terrier";
    private static final String FLOOFER = "1|husky|COMPANION|husky|husky";
    static final String CLINGER = "1|dalmatian|COMPANION|dalmatian|dalmatian";
    static final String SPLASH_ZONE = "1|poodle|COMPANION|poodle|poodle";

    static final int REACH = 7;
    static final int WITHOUT_UPDATES = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** More than all steps need together. */
    private static final int SPRINT_TICKS = 40_000;
    /** Less than the patience of one step. */
    private static final int ONE_STEP = 390;
    private static final long MORNING = 1_000;
    private static final long SUNSET = 12_000;

    private static final int SNOW_TICKS = 200;
    private static final int SOME_TICKS = 20;
    private static final int FIVE_LOOKS = 100;
    private static final int STEPS_OF_THE_RUN = 3;
    private static final double RUN = 0.28;
    private static final double TRACK = 5;
    /** A bit more than five minutes. */
    private static final int AWAY_TICKS = 6_050;
    private static final int STEPS_AWAY = AWAY_TICKS / ONE_STEP + 1;
    static final int CORNER = 6;
    /** From middle to middle. The bodies touch below 0.6, or 0.85 from corner to corner. */
    static final double CLOSEST = 1.1;
    static final double BESIDE = 2.6;

    private final PerkStage stage;
    private final BringItScreenChecks platformPart;
    private final QuirkDangerChecks besideDangers;
    private final QuirkFlightChecks inTheAir;
    private final QuirkShoreChecks overARim;
    private QuirkWitness owner;
    private Wolf dog;
    private QuirkWitness missedOwner;
    private Wolf clinger;
    private long leftAt;
    private Wolf obedient;
    private Chicken chicken;
    private Vec3 chickenStood;
    private Path path;
    private int ticks;
    private boolean wasToldToSit;
    private boolean savedAsSitting;
    private double shookAt;
    private long openedAt;
    private long openedAtNanos;

    QuirkChecks(PerkStage stage, BringItScreenChecks platformPart) {
        this.stage = stage;
        this.platformPart = platformPart;
        besideDangers = new QuirkDangerChecks(stage, platformPart);
        inTheAir = new QuirkFlightChecks(stage);
        overARim = new QuirkShoreChecks(stage, platformPart);
    }

    void addTo(WaitingSteps steps) {
        then(steps, () -> true, this::open);
        then(steps, stage::isReady, this::clingerIsLeft);
        then(steps, () -> true, this::chickenComes);
        then(steps, () -> followed() && owner.has("sneeze"), this::hunted);
        then(steps, PerkStage.after(FIVE_LOOKS), this::obeyed);
        then(steps, () -> followed() && dog.isInSittingPose(), this::satDown);
        then(steps, this::satUntilItGotUp, this::gotUp);
        then(steps, () -> ++ticks > 0 && followed() && owner.has(QuirkWitness.SNOWFLAKES), this::shookOffSnow);
        then(steps, PerkStage.after(SOME_TICKS), this::shakeEnded);
        for (int step = 0; step < STEPS_OF_THE_RUN; step++) {
            then(steps, this::runsFor, () -> ticks = 0);
        }
        then(steps, () -> true, this::ownerRests);
        then(steps, () -> followed() && owner.times("pant") == 3, this::ranLaps);
        then(steps, this::swims, this::ownerCalls);
        then(steps, this::shakesOnLand, this::splashed);
        then(steps, overARim::haveShaken, this::cameOverTheRim);
        for (int step = 0; step < STEPS_AWAY; step++) {
            then(steps, untilFiveMinutesAreOver(), () -> {});
        }
        then(steps, () -> true, this::ownerComesBack);
        then(steps, () -> followed() && dog.isInSittingPose(), this::welcomed);
        then(steps, () -> !dog.isInSittingPose(), this::close);
    }

    /** What the other dogs have left of them. One step has no patience for all of it. */
    private BooleanSupplier untilFiveMinutesAreOver() {
        var oneStep = PerkStage.after(ONE_STEP);
        return () -> stage.world.getGameTime() - leftAt >= AWAY_TICKS || oneStep.getAsBoolean();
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
        openedAt = stage.world.getGameTime();
        openedAtNanos = System.nanoTime();
        stage.world.getServer().tickRateManager().requestGameToSprint(SPRINT_TICKS);
    }

    private void close() {
        var server = stage.world.getServer();
        server.tickRateManager().stopSprinting(server.createCommandSourceStack());
        stage.note("the quirks took " + (stage.world.getGameTime() - openedAt) + " ticks, "
                + (System.nanoTime() - openedAtNanos) / 1_000_000 + " ms");
        setClock(MORNING);
        overARim.cleanUp();
        layFloor(Blocks.STONE);
        besideDangers.cleanUp();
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
        dog = lively(stage, owner.player, profile, x, z);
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
    static Wolf lively(PerkStage stage, ServerPlayer owner, String profile, double x, double z) {
        var wolf = stage.dog(owner, profile, x, z);
        wolf.setNoAi(false);
        wolf.setNoGravity(false);
        wolf.removeAllGoals(RandomStrollGoal.class::isInstance);
        return wolf;
    }

    /** Notes where the dogs are and what is heard of them. Always true, so that a step can wait for something else with it. */
    private boolean followed() {
        path.note(dog.position(), owner.player.position());
        owner.listen();
        besideDangers.follow();
        inTheAir.follow();
        return true;
    }

    private void clingerIsLeft() {
        meet("quirk_clinger", CLINGER, CORNER, -CORNER);
        owner.player.setGameMode(GameType.SPECTATOR);
        clinger = dog;
        missedOwner = owner;
        besideDangers.clingerIsLeft();
        leftAt = stage.world.getGameTime();
    }

    private void chickenComes() {
        meet("quirk_hunter", HUNTER, -1, 0);
        // It must not take the quirk away from the dog that has the same UUID.
        stage.refusedDog(dog, owner.player, HUNTER, -1, 3);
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
        obedient = lively(stage, owner.player, HUNTER, 1, 0);
        obedient.setOrderedToSit(true);
        owner.watch(obedient);
    }

    private void obeyed() {
        stage.check(!owner.has("sneeze") && obedient.isOrderedToSit() && obedient.isInSittingPose(),
                "a dog that is told to sit does no quirk");
        obedient.discard();
        chicken.discard();
        meet("quirk_commander", COMMANDER, -4, -4);
        dog.setBaby(true);
        PerkStage.stand(owner.player, 3, 3);
        setClock(SUNSET);
        besideDangers.chickenBehindLava();
        besideDangers.plateBesideTheWay();
        besideDangers.trapdoorOnTheWay();
    }

    private void satDown() {
        wasToldToSit = dog.isOrderedToSit();
        savedAsSitting = DogTagChecks.saved(dog).getBooleanOr("Sitting", false);
        ticks = 0;
    }

    private boolean satUntilItGotUp() {
        ticks++;
        wasToldToSit |= dog.isOrderedToSit();
        besideDangers.follow();
        return !dog.isInSittingPose();
    }

    private void gotUp() {
        double gap = dog.position().distanceTo(owner.player.position());
        stage.note("the puppy sat for " + ticks + " ticks, " + gap + " blocks from its owner");
        stage.check(ticks > 80 && ticks < 120 && gap > CLOSEST && gap < BESIDE && owner.times("ambient") == 1,
                "Commander at Arms sits beside its owner at sunset, a puppy too, barks once and gets up after 5 seconds");
        stage.check(!wasToldToSit && !savedAsSitting, "a dog that sits for a quirk is not told to sit, nor saved so");
        besideDangers.hunted();
        besideDangers.passedThePlate();
        besideDangers.stoppedBeforeTheTrapdoor();
        dog.discard();
        setClock(MORNING);
        layFloor(Blocks.SNOW_BLOCK);
        meet("quirk_floofer", FLOOFER, 2, 0);
        besideDangers.chickensBehindALadderAndACauldron();
    }

    private void shookOffSnow() {
        stage.note("the dog in the snow after " + ticks + " ticks, " + owner.account());
        stage.check(ticks >= SNOW_TICKS && owner.has(QuirkWitness.SHAKE) && owner.has("shake")
                        && owner.has(QuirkWitness.SNOWFLAKES),
                "Snow Floofer shakes snowflakes off after 10 seconds on snow");
        besideDangers.hunted();
        dog.setOrderedToSit(true);
    }

    private void shakeEnded() {
        stage.note("the dog that was told to sit while it shook, " + owner.account());
        stage.check(owner.has(QuirkWitness.STOP_SHAKING) && dog.isOrderedToSit() && dog.isInSittingPose(),
                "an order to sit ends a quirk at once, and the dog sits");
        dog.discard();
        layFloor(Blocks.STONE);
        meet("quirk_marathoner", MARATHONER, 0, 0);
        inTheAir.takeOff();
    }

    /** In a circle around the middle, where the dog is. */
    private boolean runsFor() {
        double angle = ++ticks * RUN / TRACK;
        owner.player.setSprinting(true);
        PerkStage.stand(owner.player, TRACK * Math.cos(angle), TRACK * Math.sin(angle));
        inTheAir.fly(ticks * RUN);
        return ticks >= ONE_STEP;
    }

    private void ownerRests() {
        owner.player.setSprinting(false);
        PerkStage.stand(owner.player, 0, 0);
        PerkStage.put(dog, 2, 0);
        inTheAir.land();
        owner.forget();
        path = new Path();
    }

    private void ranLaps() {
        stage.note("the laps, " + path);
        stage.check(owner.times("pant") == 3 && path.turned() > 600 && path.closest > CLOSEST && path.highest > 0.2,
                "Agility Marathoner runs two laps around its owner after 200 blocks, and hops");
        inTheAir.end();
        dog.discard();
        for (BlockPos pool : BlockPos.betweenClosed(stage.block(-6, -1, -1), stage.block(-4, -1, 1))) {
            stage.world.setBlock(pool.below(), Blocks.STONE.defaultBlockState(), WITHOUT_UPDATES);
            stage.world.setBlock(pool, Blocks.WATER.defaultBlockState(), WITHOUT_UPDATES);
        }
        meet("quirk_splash", SPLASH_ZONE, -5, 0);
        PerkStage.stand(owner.player, -1, 0);
    }

    /** Long enough for the dog's turn. A dog that gets out is put back. */
    private boolean swims() {
        if (!dog.isInWater()) {
            dog.setPos(Vec3.atBottomCenterOf(stage.block(-5, -1, 0)));
        }
        return ++ticks >= 2 * SOME_TICKS;
    }

    /** Further away than a dog lets its owner go, and not so far that it teleports. */
    private void ownerCalls() {
        PerkStage.stand(owner.player, 6, 0);
        owner.forget();
    }

    /** In shallow water, the game starts and stops a shake all the time. */
    private boolean shakesOnLand() {
        if (dog.isInWater()) {
            owner.forget();
        }
        shookAt = dog.position().distanceTo(owner.player.position());
        return owner.has(QuirkWitness.SHAKE);
    }

    private void splashed() {
        stage.note("the wet dog shakes " + shookAt + " blocks from its owner, " + owner.account());
        stage.check(owner.has(QuirkWitness.SHAKE) && owner.has("splash") && shookAt > CLOSEST && shookAt < BESIDE,
                "Splash Zone holds its shake until the dog stands beside its owner");
        dog.discard();
        layFloor(Blocks.STONE);
        for (BlockPos ground : BlockPos.betweenClosed(stage.block(-6, -2, -1), stage.block(-4, -2, 1))) {
            stage.world.setBlock(ground, Blocks.AIR.defaultBlockState(), WITHOUT_UPDATES);
        }
        overARim.swim();
    }

    private void cameOverTheRim() {
        overARim.arrived();
        layFloor(Blocks.STONE);
    }

    private void ownerComesBack() {
        PerkStage.stand(owner.player, REACH, REACH);
        owner = missedOwner;
        dog = clinger;
        owner.player.setGameMode(GameType.SURVIVAL);
        PerkStage.stand(owner.player, 3, 3);
        PerkStage.put(dog, 3, -2);
        besideDangers.ownerComesBack();
        owner.forget();
        path = new Path();
    }

    private void welcomed() {
        double gap = dog.position().distanceTo(owner.player.position());
        stage.note("the welcome, " + path);
        stage.check(owner.times("whine") == 2 && owner.times(QuirkWitness.THREE_HEARTS) == 1 && path.turned() > 280
                        && path.closest > CLOSEST && gap < BESIDE && dog.isInSittingPose(),
                "Stage 5 Clinger whines, circles its owner who was away for 5 minutes, and sits down beside them");
        besideDangers.welcomed();
    }

    /** Where a dog went, as seen from its owner. */
    static final class Path {
        double closest = Double.MAX_VALUE;
        double highest;
        private double radians;
        private double angle = Double.NaN;

        void note(Vec3 dog, Vec3 owner) {
            var fromOwner = dog.subtract(owner);
            double now = Math.atan2(fromOwner.z, fromOwner.x);
            radians += Double.isNaN(angle) ? 0 : Math.IEEEremainder(now - angle, 2 * Math.PI);
            angle = now;
            closest = Math.min(closest, fromOwner.length());
            highest = Math.max(highest, fromOwner.y);
        }

        /** In degrees. */
        double turned() {
            return Math.abs(Math.toDegrees(radians));
        }

        @Override
        public String toString() {
            return "closest " + closest + ", highest " + highest + ", turned " + turned();
        }
    }
}
