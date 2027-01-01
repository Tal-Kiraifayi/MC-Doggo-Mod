package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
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

    @Test
    void countingKeepsTheMobsThatCountInTheirOrder() {
        var counting = PerkTargets.counting(List.of("a", "named", "b", "unseen"), name -> switch (name) {
            case "named" -> new PerkTargets.Facts(true, false, false, false, true);
            case "unseen" -> new PerkTargets.Facts(false, false, false, false, false);
            default -> PerkTargets.Facts.ORDINARY;
        });
        assertEquals(List.of("a", "b"), counting);
    }
}
