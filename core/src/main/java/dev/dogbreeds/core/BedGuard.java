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

    /**
     * @param followRange how far this dog follows a target
     * @param threats the mobs near the bed that this dog sees and may attack
     */
    public static <T> Optional<T> target(Bite.Place dog, double followRange, Collection<T> threats,
                                         Function<T, Bite.Place> placeOf) {
        return Nearest.within(followRange, dog, threats, placeOf);
    }
}
