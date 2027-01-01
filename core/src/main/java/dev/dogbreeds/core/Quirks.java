package dev.dogbreeds.core;

import static dev.dogbreeds.core.QuirkStep.Progress.DONE;
import static dev.dogbreeds.core.QuirkStep.Progress.GIVES_UP;
import static dev.dogbreeds.core.QuirkStep.Progress.GOES_ON;
import static dev.dogbreeds.core.QuirkSteps.ONE_BLOCK_AWAY;
import static dev.dogbreeds.core.QuirkSteps.once;
import static dev.dogbreeds.core.QuirkSteps.play;
import static dev.dogbreeds.core.QuirkSteps.shakeOffSnow;
import static dev.dogbreeds.core.QuirkSteps.walkToOwner;
import static dev.dogbreeds.core.QuirkSteps.watchOwner;

import dev.dogbreeds.core.QuirkDog.Noise;
import dev.dogbreeds.core.QuirkDog.Owner;
import dev.dogbreeds.core.QuirkDog.Prey;
import java.util.Map;
import java.util.Optional;

/** The quirks that are built: docs/design/quirks.md. Each says when it is due and what the dog does then. */
final class Quirks {
    static final PerkHandlers<Quirk> ALL = new PerkHandlers<>(Map.of(
            "commander_at_arms", new Quirk(0, Quirks::commanderAtArms),
            "small_prey_hunter", new Quirk(6_000, Quirks::smallPreyHunter),
            "snow_floofer", new Quirk(6_000, Quirks::snowFloofer)));

    private static final long SUNSET_STARTS = 12_000;
    private static final long SUNSET_ENDS = 13_000;
    private static final long DAY_TICKS = 24_000;
    private static final int SIT_TICKS = 100;
    private static final int BEFORE_THE_BARK = 20;

    private static final double CHICKEN_RANGE = 6;
    private static final double POUNCE_RANGE = 3;
    private static final int FREEZE_TICKS = 20;
    private static final int LONGEST_CREEP_TICKS = 100;

    private static final int SNOW_TICKS = 200;

    private Quirks() {}

    private static boolean stands(Owner owner, QuirkMemory memory, long now) {
        return owner.isOnFoot() && memory.ownerStoodFor(now) >= QuirkMemory.REST_TICKS;
    }

    private static Optional<QuirkAct> commanderAtArms(QuirkDog dog, Owner owner, QuirkMemory memory, long now) {
        var clock = dog.sunClock();
        if (clock.isEmpty() || !isSunset(clock.getAsLong()) || memory.hasStartedOnDayOf(clock)
                || !stands(owner, memory, now)) {
            return Optional.empty();
        }
        return Optional.of(new QuirkAct(walkToOwner(ONE_BLOCK_AWAY, 1), once(QuirkDog::sit),
                watchOwner(BEFORE_THE_BARK), play(Noise.BARK), watchOwner(SIT_TICKS - BEFORE_THE_BARK),
                once(QuirkDog::standUp)));
    }

    private static boolean isSunset(long clock) {
        long time = Math.floorMod(clock, DAY_TICKS);
        return time >= SUNSET_STARTS && time < SUNSET_ENDS;
    }

    /** Only the closest chicken counts, so that a dog beside a chicken farm looks through one wall at most. */
    private static Optional<QuirkAct> smallPreyHunter(QuirkDog dog, Owner owner, QuirkMemory memory, long now) {
        return Nearest.within(CHICKEN_RANGE, dog.place(), dog.chickensAround(CHICKEN_RANGE), Prey::place)
                .filter(Prey::isSeen)
                .map(prey -> new QuirkAct(once(QuirkDog::stop), stareAt(prey), creepTowards(prey), new Pounce(prey),
                        once(QuirkDog::stop), play(Noise.SNEEZE), watchOwner(20)));
    }

    private static QuirkStep stareAt(Prey prey) {
        return (dog, owner, age) -> {
            if (!prey.isThere()) {
                return GIVES_UP;
            }
            dog.lookAt(prey.place());
            return age >= FREEZE_TICKS ? DONE : GOES_ON;
        };
    }

    private static QuirkStep creepTowards(Prey prey) {
        return (dog, owner, age) -> {
            if (!prey.isThere()) {
                return GIVES_UP;
            }
            if (dog.place().distanceTo(prey.place()) <= POUNCE_RANGE || age >= LONGEST_CREEP_TICKS) {
                dog.stop();
                return DONE;
            }
            dog.lookAt(prey.place());
            if (age % 20 == 0) {
                dog.walkTo(prey.place(), 0.5);
            }
            return GOES_ON;
        };
    }

    /** Lands one block short, also when the chicken comes closer. */
    private record Pounce(Prey prey) implements QuirkStep {
        private static final double UP = 0.4;
        private static final double FASTEST = 0.5;
        /** How far this jump carries a dog, for each block per tick of its speed: friction on the ground, then in the air. */
        private static final double CARRIES = 4.5;
        private static final int LONGEST_JUMP_TICKS = 30;

        @Override
        public Progress tick(QuirkDog dog, Owner owner, int age) {
            var from = dog.place();
            var to = prey.place();
            double gap = QuirkSteps.across(from, to);
            if (age == 0) {
                double speed = Math.clamp((gap - ONE_BLOCK_AWAY) / CARRIES, 0, FASTEST);
                double share = gap == 0 ? 0 : speed / gap;
                dog.leap((to.x() - from.x()) * share, UP, (to.z() - from.z()) * share);
            } else if (gap <= ONE_BLOCK_AWAY) {
                dog.stop();
            }
            return age > 2 && dog.isOnGround() || age >= LONGEST_JUMP_TICKS ? DONE : GOES_ON;
        }
    }

    private static Optional<QuirkAct> snowFloofer(QuirkDog dog, Owner owner, QuirkMemory memory, long now) {
        return memory.inSnowFor(dog.isInSnow(), now) >= SNOW_TICKS
                ? Optional.of(new QuirkAct(shakeOffSnow())) : Optional.empty();
    }
}
