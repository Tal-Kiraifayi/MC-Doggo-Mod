package dev.dogbreeds.core;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** When a Sleeping Guardian goes for a mob by itself: docs/design/companion-perks.md, section 3. */
public final class BedGuard {
    /** The platforms look this often at the beds of sleeping players. */
    public static final int LOOK_INTERVAL_TICKS = 10;
    /** From where the sleeper lies, this far in each direction holds every place near the bed. */
    public static final double THREAT_SEARCH_BLOCKS = 4;
    /** The same for the dogs: the search above, and the 16 blocks a wolf of the game follows a target. */
    public static final double DOG_SEARCH_BLOCKS = 20;

    static final String TRAIT = "sleeping_guardian";
    private static final double BED_DISTANCE = 2;

    private BedGuard() {}

    /** Within two blocks of either block of the bed. */
    public static boolean isNearBed(List<Bite.BedBlock> bed, Bite.Place place) {
        return bed.stream().anyMatch(block -> block.distanceTo(place) <= BED_DISTANCE);
    }

    /** @param savedProfile may be missing or unreadable: then the dog is no guardian */
    public static boolean isGuardian(String savedProfile) {
        return DogTraits.has(savedProfile, TRAIT);
    }

    /** What the guard does with a target that it sent a dog after. */
    public enum Pursuit {
        /** The dog goes on. */
        KEEP,
        /** The dog has another target or none: it is not ours any more, so the dog is left alone. */
        FORGET,
        /** The dog lets go and comes back to its owner by its normal behaviour. */
        LET_GO
    }

    /**
     * @param followRange how far this dog follows a target
     * @param threats the mobs near the bed that this dog may attack
     * @param factsOf what {@link PerkTargets} asks of each of them, for this dog
     */
    public static <T> Optional<T> target(Bite.Place dog, double followRange, Collection<T> threats,
                                         Function<T, Bite.Place> placeOf, Function<T, PerkTargets.Facts> factsOf) {
        return Nearest.within(followRange, dog, threats, placeOf, threat -> PerkTargets.counts(factsOf.apply(threat)));
    }

    /**
     * @param dogStillHasIt the dog still has the target that the guard sent it after
     * @param ownerSleeps the owner is there and asleep
     * @param targetIsLost the target is further away than the dog follows, or in another world
     */
    public static Pursuit pursuit(boolean dogStillHasIt, boolean ownerSleeps, boolean targetIsLost) {
        if (!dogStillHasIt) {
            return Pursuit.FORGET;
        }
        return ownerSleeps && !targetIsLost ? Pursuit.KEEP : Pursuit.LET_GO;
    }
}
