package dev.dogbreeds.core;

import java.util.Optional;
import java.util.OptionalLong;

/** What one dog has noticed since the server started. All times are ticks of {@link DogQuirks}. */
final class QuirkMemory {
    static final long NEVER = Long.MIN_VALUE / 2;
    static final int REST_TICKS = 100;
    static final int AWAY_TICKS = 6_000;
    /** In blocks per tick. Whoever is faster flies or was teleported. */
    private static final double FASTEST_RUN = 0.6;
    private static final double STANDS_STILL = 0.1;
    /** Nobody knows what happened in a longer one. */
    private static final int LONGEST_GAP_TICKS = 100;
    private static final long DAY_TICKS = 24_000;

    private long lastStart = NEVER;
    private OptionalLong lastDay = OptionalLong.empty();

    private long ownerLastNear;
    private long ownerReturned = NEVER;

    private Bite.Place ownerStood;
    private long ownerStoodSince;
    private long lastNotice;
    private double blocksRun;

    private long inSnowSince;
    private long lastInSnow = NEVER;

    QuirkMemory(long now) {
        ownerLastNear = now;
    }

    /** Call this at each look, with the owner in this world if there is one. */
    void notice(Optional<QuirkDog.Owner> owner, boolean isNear, long now) {
        if (isNear) {
            if (now - ownerLastNear >= AWAY_TICKS) {
                ownerReturned = now;
            }
            ownerLastNear = now;
        }
        if (owner.isEmpty() || now - lastNotice > LONGEST_GAP_TICKS) {
            loseOwner();
        }
        owner.ifPresent(there -> noticeSteps(there, isNear, now));
        lastNotice = now;
    }

    /** Nobody saw what the owner did meanwhile, so the run and the rest start anew. */
    void loseOwner() {
        ownerStood = null;
        blocksRun = 0;
    }

    /** True when nothing has been noticed since then. */
    boolean isOlderThan(long time) {
        return lastNotice <= time;
    }

    private void noticeSteps(QuirkDog.Owner owner, boolean isNear, long now) {
        if (ownerStood == null) {
            ownerStoodSince = now;
        } else {
            double moved = owner.place().distanceTo(ownerStood);
            if (moved > STANDS_STILL || !owner.isOnFoot()) {
                if (ownerStoodFor(now) >= REST_TICKS) {
                    blocksRun = 0;
                }
                if (isNear && owner.isSprinting() && owner.isOnFoot() && moved <= FASTEST_RUN * (now - lastNotice)) {
                    blocksRun += moved;
                }
                ownerStoodSince = now;
            }
        }
        ownerStood = owner.place();
    }

    void start(OptionalLong sunClock, long now) {
        lastStart = now;
        lastDay = dayOf(sunClock);
        blocksRun = 0;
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

    long sinceReturn(long now) {
        return now - ownerReturned;
    }

    long ownerStoodFor(long now) {
        return now - ownerStoodSince;
    }

    /** Since the owner's last rest, or since the dog lost sight of them. */
    double blocksRunTogether() {
        return blocksRun;
    }

    /** Call this at each look at a dog whose quirk counts snow. */
    void noticeSnow(boolean isInSnow, long now) {
        if (now - lastInSnow > LONGEST_GAP_TICKS) {
            inSnowSince = now;
        }
        lastInSnow = isInSnow ? now : NEVER;
    }

    /** How long the dog has been in snow now. */
    long inSnowFor(long now) {
        return lastInSnow == NEVER ? 0 : now - inSnowSince;
    }
}
