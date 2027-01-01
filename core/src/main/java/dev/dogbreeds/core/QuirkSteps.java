package dev.dogbreeds.core;

import static dev.dogbreeds.core.QuirkStep.Progress.DONE;
import static dev.dogbreeds.core.QuirkStep.Progress.GIVES_UP;
import static dev.dogbreeds.core.QuirkStep.Progress.GOES_ON;

import java.util.function.Consumer;

/** The steps that the quirks share. Each ends by itself after a fixed time. */
final class QuirkSteps {
    /** From middle to middle, with a block of room between the two bodies. */
    static final double ONE_BLOCK_AWAY = 1.8;
    static final int SHAKE_TICKS = 45;

    private static final int PATH_TICKS = 20;
    private static final int LONGEST_WALK_TICKS = 160;
    private static final double EYES_OF_OWNER = 1.6;

    private QuirkSteps() {}

    static QuirkStep once(Consumer<QuirkDog> deed) {
        return (dog, owner, age) -> {
            deed.accept(dog);
            return DONE;
        };
    }

    static QuirkStep play(QuirkDog.Noise noise) {
        return once(dog -> dog.play(noise));
    }

    /** Stays where it is and looks at its owner. */
    static QuirkStep watchOwner(int ticks) {
        return (dog, owner, age) -> {
            dog.lookAt(above(owner.place(), EYES_OF_OWNER));
            return age >= ticks ? DONE : GOES_ON;
        };
    }

    static Bite.Place above(Bite.Place place, double blocks) {
        return new Bite.Place(place.x(), place.y() + blocks, place.z());
    }

    /** Without the difference in height. */
    static double across(Bite.Place from, Bite.Place to) {
        return Math.hypot(to.x() - from.x(), to.z() - from.z());
    }

    /**
     * Gives up when there is no way to the owner, or no safe one. It starts with a way of its own, within the same tick: the
     * game times a way from its beginning, and may end one that the dog was already on at the next step down.
     */
    static QuirkStep walkToOwner(double gap, double speed) {
        return (dog, owner, age) -> {
            if (dog.place().distanceTo(owner.place()) <= gap) {
                dog.stop();
                return DONE;
            }
            if (age == 0) {
                dog.stop();
            }
            if (age % PATH_TICKS == 0) {
                if (age >= LONGEST_WALK_TICKS || age > 0 && !dog.isWalking()) {
                    return GIVES_UP;
                }
                return SafeGround.walkTo(dog, owner.place(), speed) ? GOES_ON : GIVES_UP;
            }
            return GOES_ON;
        };
    }

    static QuirkStep shakeOffSnow() {
        return new QuirkStep() {
            @Override
            public Progress tick(QuirkDog dog, QuirkDog.Owner owner, int age) {
                if (age == 0) {
                    dog.stop();
                    dog.shake();
                } else if (age % 5 == 0) {
                    dog.dropSnowflakes();
                }
                return age >= SHAKE_TICKS ? DONE : GOES_ON;
            }

            @Override
            public void cutShort(QuirkDog dog) {
                dog.stopShaking();
            }
        };
    }

    static QuirkStep runAround(double radius, double speed) {
        return new Lap(radius, speed);
    }

    /**
     * One time around the owner, or up to the first danger: from corner to corner of an octagon. A corner that the dog can't
     * reach is left out.
     */
    private static final class Lap implements QuirkStep {
        private static final int CORNERS = 8;
        private static final int TICKS_PER_CORNER = 30;
        private static final double NEAR_CORNER = 1;

        private final double radius;
        private final double speed;
        private double angle;
        private int cornersReached = -1;
        private int cornerAge;
        private Bite.Place corner;

        private Lap(double radius, double speed) {
            this.radius = radius;
            this.speed = speed;
        }

        @Override
        public Progress tick(QuirkDog dog, QuirkDog.Owner owner, int age) {
            if (age == 0) {
                angle = Math.atan2(dog.place().z() - owner.place().z(), dog.place().x() - owner.place().x());
            } else if (across(dog.place(), corner) > NEAR_CORNER && dog.isWalking() && ++cornerAge < TICKS_PER_CORNER) {
                return GOES_ON;
            }
            if (++cornersReached > CORNERS) {
                return DONE;
            }
            double towards = angle + 2 * Math.PI * cornersReached / CORNERS;
            corner = new Bite.Place(owner.place().x() + radius * Math.cos(towards), owner.place().y(),
                    owner.place().z() + radius * Math.sin(towards));
            cornerAge = 0;
            // The next corner would lead it straight across, into its owner.
            return SafeGround.walkTo(dog, corner, speed) ? GOES_ON : DONE;
        }
    }
}
