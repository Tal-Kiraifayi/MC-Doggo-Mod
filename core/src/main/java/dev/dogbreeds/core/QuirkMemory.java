package dev.dogbreeds.core;

import java.util.Optional;
import java.util.OptionalLong;

/** What one dog has noticed since the server started. All times are ticks of {@link DogQuirks}. */
final class QuirkMemory {
    static final long NEVER = Long.MIN_VALUE / 2;
    static final int REST_TICKS = 100;
    private static final double STANDS_STILL = 0.1;
    private static final int LONGEST_GAP_TICKS = 100;
    private static final long DAY_TICKS = 24_000;

    private long lastStart = NEVER;
    private OptionalLong lastDay = OptionalLong.empty();

    private Bite.Place ownerStood;
    private long ownerStoodSince;

    private long inSnowSince;
    private long lastInSnow = NEVER;

    /** Call this at each look, with the owner in this world if there is one. */
    void notice(Optional<QuirkDog.Owner> owner, long now) {
        owner.ifPresentOrElse(there -> noticeSteps(there, now), () -> ownerStood = null);
    }

    private void noticeSteps(QuirkDog.Owner owner, long now) {
        if (ownerStood == null || owner.place().distanceTo(ownerStood) > STANDS_STILL) {
            ownerStoodSince = now;
        }
        ownerStood = owner.place();
    }

    void start(OptionalLong sunClock, long now) {
        lastStart = now;
        lastDay = dayOf(sunClock);
    }

    long sinceLastStart(long now) {
        return now - lastStart;
    }

    boolean hasStartedOnDayOf(OptionalLong sunClock) {
        return lastDay.isPresent() && lastDay.equals(dayOf(sunClock));
    }

    private static OptionalLong dayOf(OptionalLong sunClock) {
        return sunClock.isPresent() ? OptionalLong.of(Math.floorDiv(sunClock.getAsLong(), DAY_TICKS)) : sunClock;
    }

    long ownerStoodFor(long now) {
        return now - ownerStoodSince;
    }

    /** How long the dog has been in snow now. */
    long inSnowFor(boolean isInSnow, long now) {
        if (!isInSnow) {
            lastInSnow = NEVER;
            return 0;
        }
        if (now - lastInSnow > LONGEST_GAP_TICKS) {
            inSnowSince = now;
        }
        lastInSnow = now;
        return now - inSnowSince;
    }
}
