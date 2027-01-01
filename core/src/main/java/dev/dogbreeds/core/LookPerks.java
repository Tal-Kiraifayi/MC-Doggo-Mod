package dev.dogbreeds.core;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The perks that work by themselves while a dog is there, sitting or not: docs/design/companion-perks.md, section 4. The
 * platforms look at such a dog as often as {@link LookRound} says.
 */
public final class LookPerks {
    private static final double BARK_RANGE = 4;
    private static final long BARK_WAIT_TICKS = 600;
    /** Twice what one level of Knockback adds to a sword. */
    private static final double BARK_PUSH = 1;

    private static final double CUDDLE_RANGE = 4;
    /** Regeneration I heals each time its time left is a multiple of this. */
    private static final int HEAL_INTERVAL_TICKS = 50;

    private static final PerkHandlers<Consumer<Look>> HANDLERS = new PerkHandlers<>(Map.of(
            "sonic_bark", LookPerks::sonicBark,
            "cuddle_buddy", LookPerks::cuddleBuddy));

    private LookPerks() {}

    /** @param savedProfile may be missing or unreadable: then there is nothing to look for */
    public static boolean needLooks(String savedProfile) {
        return !handlersOf(savedProfile).isEmpty();
    }

    public static void look(String savedProfile, Look look) {
        handlersOf(savedProfile).forEach(perk -> perk.accept(look));
    }

    private static List<Consumer<Look>> handlersOf(String savedProfile) {
        return KnownProfile.read(savedProfile).map(DogTraits::idsOf).map(HANDLERS::of).orElse(List.of());
    }

    private static void sonicBark(Look look) {
        long now = look.gameTime();
        if (!isBarkReady(look, now)) {
            return;
        }
        var hostiles = PerkTargets.counting(look.hostilesAround(BARK_RANGE), Look.Hostile::facts);
        Nearest.within(BARK_RANGE, look.dog(), hostiles, Look.Hostile::place).ifPresent(closest -> {
            // First of all, so that a push that somebody cancels uses up the wait as well.
            look.saveBark(now);
            look.playBark();
            closest.pushAwayFromDog(BARK_PUSH);
        });
    }

    /** A time later than now is from another world. */
    private static boolean isBarkReady(Look look, long now) {
        var last = look.lastBark();
        return last.isEmpty() || last.getAsLong() > now || last.getAsLong() <= now - BARK_WAIT_TICKS;
    }

    private static void cuddleBuddy(Look look) {
        if (look.owner().filter(owner -> owner.distanceTo(look.dog()) <= CUDDLE_RANGE).isPresent()) {
            look.dogAndOwner().forEach(LookPerks::keepRegenerating);
        }
    }

    /**
     * Adds exactly one interval, and only to the last one. So the effect heals at the game's pace, for any number of dogs,
     * and ends soon after dog and owner part.
     */
    private static void keepRegenerating(Look.Patient patient) {
        int left = patient.regenerationTicksLeft();
        if (patient.regenerationLevel() <= 1 && left <= HEAL_INTERVAL_TICKS) {
            patient.regenerate(left + HEAL_INTERVAL_TICKS);
        }
    }
}
