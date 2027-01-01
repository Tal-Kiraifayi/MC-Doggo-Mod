package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** docs/design/companion-perks.md, section 3: a Sleeping Guardian goes for a hostile mob near the bed. */
public final class BedGuardTest {
    private static final Bite.Place DOG = new Bite.Place(0, 64, 0);
    private static final Bite.Place NEAR = new Bite.Place(3, 64, 0);
    private static final Bite.Place FURTHER = new Bite.Place(0, 64, 9);
    private static final double FOLLOW_RANGE = 16;

    @Test
    void onlyASleepingGuardianGuards() {
        assertTrue(BedGuard.isGuardian("1|mastiff|COMPANION|mastiff|mastiff"));
        assertTrue(BedGuard.isGuardian("1|all_american_dog|COMPANION|husky|mastiff"));
        for (String saved : Arrays.asList(null, "", "1|husky|COMPANION|husky|husky",
                "1|all_american_dog|COMPANION|mastiff|husky")) {
            assertFalse(BedGuard.isGuardian(saved), "saved " + saved);
        }
    }

    @Test
    void theDogGoesForTheClosestThreat() {
        assertEquals(Optional.of(NEAR), target(FURTHER, NEAR));
        assertEquals(Optional.of(FURTHER), target(FURTHER));
    }

    @Test
    void theDogStaysWithoutAThreatInItsRange() {
        assertEquals(Optional.empty(), target());
        assertEquals(Optional.empty(), target(new Bite.Place(16.01, 64, 0)));
        assertEquals(Optional.of(new Bite.Place(16, 64, 0)), target(new Bite.Place(16, 64, 0)));
    }

    // A threat is two blocks from the bed. The sleeper lies in the middle of either block, somewhat above its floor.
    @Test
    void theSearchHoldsEveryPlaceNearTheBed() {
        var bed = List.of(new Bite.BedBlock(0, 64, 0), new Bite.BedBlock(1, 64, 0));
        for (double sleeperX : new double[] {0.5, 1.5}) {
            for (double x = -6; x <= 8; x += 0.25) {
                for (double y = 58; y <= 71; y += 0.25) {
                    for (double z = -6; z <= 7; z += 0.25) {
                        boolean inTheSearch = Math.abs(x - sleeperX) <= BedGuard.THREAT_SEARCH_BLOCKS
                                && Math.abs(y - 64.6875) <= BedGuard.THREAT_SEARCH_BLOCKS
                                && Math.abs(z - 0.5) <= BedGuard.THREAT_SEARCH_BLOCKS;
                        assertTrue(inTheSearch || !BedGuard.isNearBed(bed, new Bite.Place(x, y, z)), x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    private static Optional<Bite.Place> target(Bite.Place... threats) {
        return BedGuard.target(DOG, FOLLOW_RANGE, List.of(threats), Function.identity());
    }
}
