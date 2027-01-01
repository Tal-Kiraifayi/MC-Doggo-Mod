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
    private static final PerkTargets.Facts UNSEEN = new PerkTargets.Facts(false, false, false, false, false);
    private static final PerkTargets.Facts NAMED = new PerkTargets.Facts(true, false, false, false, true);
    private static final PerkTargets.Facts LEASHED = new PerkTargets.Facts(false, true, false, false, true);
    private static final PerkTargets.Facts BEING_CURED = new PerkTargets.Facts(false, false, true, false, true);
    private static final PerkTargets.Facts CALM = new PerkTargets.Facts(false, false, false, true, true);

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

    // The owner's rulings of 2026-12-31 (docs/design/companion-perks.md, section 9). PerkTargetsTest has the rule itself.
    @Test
    void theDogLeavesAloneAMobThatItDoesNotSeeOrThatDoesNotCount() {
        for (var facts : List.of(UNSEEN, NAMED, LEASHED, BEING_CURED, CALM)) {
            assertEquals(Optional.of(FURTHER), targetWith(NEAR, facts), facts.toString());
            assertEquals(Optional.empty(), BedGuard.target(DOG, FOLLOW_RANGE, List.of(NEAR), Function.identity(), place -> facts));
        }
    }

    @Test
    void theDogGoesForAMobThatIsNotCalm() {
        assertEquals(Optional.of(NEAR), targetWith(NEAR, PerkTargets.Facts.ORDINARY));
    }

    @Test
    void theDogAsksAboutTheClosestPlaceFirstAndStopsAtTheFirstThatCounts() {
        var asked = new java.util.ArrayList<Bite.Place>();
        var found = BedGuard.target(DOG, FOLLOW_RANGE, List.of(FURTHER, NEAR), Function.identity(), place -> {
            return new PerkTargets.Facts(false, false, false, false, () -> asked.add(place));
        });
        assertEquals(Optional.of(NEAR), found);
        assertEquals(List.of(NEAR), asked);
    }

    // Ruling 4: "When the owner wakes up, the guard stops."
    @Test
    void theDogLetsGoWhenItsOwnerIsNotAsleepAnyMore() {
        assertEquals(BedGuard.Pursuit.KEEP, BedGuard.pursuit(true, true, false));
        assertEquals(BedGuard.Pursuit.LET_GO, BedGuard.pursuit(true, false, false));
    }

    @Test
    void theDogLetsGoOfATargetThatIsLost() {
        assertEquals(BedGuard.Pursuit.LET_GO, BedGuard.pursuit(true, true, true));
    }

    @Test
    void aDogWithAnotherTargetIsLeftAloneWhateverTheOwnerDoes() {
        for (boolean ownerSleeps : new boolean[] {true, false}) {
            for (boolean targetIsLost : new boolean[] {true, false}) {
                assertEquals(BedGuard.Pursuit.FORGET, BedGuard.pursuit(false, ownerSleeps, targetIsLost));
            }
        }
    }

    /** The nearer place has these facts; FURTHER is an ordinary mob. */
    private static Optional<Bite.Place> targetWith(Bite.Place nearer, PerkTargets.Facts facts) {
        return BedGuard.target(DOG, FOLLOW_RANGE, List.of(nearer, FURTHER), Function.identity(),
                place -> place.equals(nearer) ? facts : PerkTargets.Facts.ORDINARY);
    }

    private static Optional<Bite.Place> target(Bite.Place... threats) {
        return BedGuard.target(DOG, FOLLOW_RANGE, List.of(threats), Function.identity(), place -> PerkTargets.Facts.ORDINARY);
    }
}
