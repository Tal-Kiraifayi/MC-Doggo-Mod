package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The owner's rulings of 2026-12-31 for Sonic Bark and Sleeping Guardian: docs/design/companion-perks.md, section 9. */
public final class PerkTargetsTest {
    // Ruling 1: a monster the dog can actually see.
    @Test
    void aMobThatTheDogDoesNotSeeDoesNotCount() {
        assertTrue(PerkTargets.counts(PerkTargets.Facts.ORDINARY));
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, false, false, false, false)));
    }

    // Ruling 2: a name, a lead, a zombie villager that is being cured.
    @Test
    void aMobWithANameDoesNotCount() {
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(true, false, false, false, true)));
    }

    @Test
    void aMobOnALeadDoesNotCount() {
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, true, false, false, true)));
    }

    @Test
    void aZombieVillagerBeingCuredDoesNotCount() {
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, false, true, false, true)));
    }

    // Ruling 3: calm endermen and calm zombified piglins.
    @Test
    void aCalmMobDoesNotCount() {
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, false, false, true, true)));
    }

    @Test
    void anyOneReasonIsEnoughAndNoneOfThemIsNeeded() {
        for (int bits = 0; bits < 16; bits++) {
            var mob = new PerkTargets.Facts((bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0, true);
            assertEquals(bits == 0, PerkTargets.counts(mob), mob.toString());
        }
    }

    // The sight of a mob costs a ray through the blocks: it is asked last, and only when nothing else leaves the mob alone.
    @Test
    void sightIsAskedOnlyOfAMobThatNothingElseLeavesAlone() {
        int[] asked = {0};
        java.util.function.BooleanSupplier sight = () -> {
            asked[0]++;
            return true;
        };
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(true, false, false, false, sight)));
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, true, false, false, sight)));
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, false, true, false, sight)));
        assertFalse(PerkTargets.counts(new PerkTargets.Facts(false, false, false, true, sight)));
        assertEquals(0, asked[0]);
        assertTrue(PerkTargets.counts(new PerkTargets.Facts(false, false, false, false, sight)));
        assertEquals(1, asked[0]);
    }
}
