package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The rules of docs/dog-system.md for Sleeping Guardian and Ankle Biter, with the readings of docs/design/companion-perks.md. */
public final class BitePerksTest {
    private static final String ANKLE_BITER = "1|chihuahua|COMPANION|chihuahua|chihuahua";
    private static final String GUARDIAN = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final double ZOMBIE = 1.95;
    private static final double SPIDER = 0.9;
    private static final boolean HOSTILE = true;
    private static final boolean HARMLESS = false;

    /** A bed along x. Its two blocks fill the space from 10 to 12, 64 to 65 and 20 to 21. */
    private static final List<Bite.BedBlock> BED = List.of(new Bite.BedBlock(10, 64, 20), new Bite.BedBlock(11, 64, 20));
    private static final List<Bite.BedBlock> AWAKE = List.of();
    private static final Bite.Place BESIDE_THE_BED = new Bite.Place(12.5, 64, 20.5);

    // "3× attack damage against enemies at most one block tall ... height alone decides eligibility."
    @Test
    void ankleBiterTriplesTheBiteOnEnemiesUpToOneBlockTall() {
        for (double height : new double[] {0.3, SPIDER, 0.98, 1.0}) {
            assertEquals(3, factor(ANKLE_BITER, HOSTILE, height, AWAKE, BESIDE_THE_BED), "height " + height);
        }
    }

    @Test
    void ankleBiterLeavesTheBiteOnTallerEnemiesAlone() {
        for (double height : new double[] {Math.nextUp(1.0), 1.04, ZOMBIE}) {
            assertEquals(1, factor(ANKLE_BITER, HOSTILE, height, AWAKE, BESIDE_THE_BED), "height " + height);
        }
    }

    // A perk never makes a dog hurt players or pets more: a player who swims is less than one block tall.
    @Test
    void noPerkChangesTheBiteOnAnythingButAnEnemy() {
        assertEquals(1, factor(ANKLE_BITER, HARMLESS, 0.6, BED, BESIDE_THE_BED));
        assertEquals(1, factor(GUARDIAN, HARMLESS, 0.6, BED, BESIDE_THE_BED));
    }

    // "2× damage against a mob ... within two blocks"; "3D distance from either block of the occupied bed".
    @Test
    void guardianDoublesTheBiteWithinTwoBlocksOfEitherBedBlock() {
        for (Bite.Place place : List.of(new Bite.Place(8, 64, 20.5), new Bite.Place(14, 64, 20.5),
                new Bite.Place(10.5, 64, 23), new Bite.Place(11.5, 64, 18), new Bite.Place(11, 67, 20.5),
                new Bite.Place(11, 62, 20.5), new Bite.Place(11, 64.5, 20.5), new Bite.Place(13, 66, 22))) {
            assertEquals(2, factor(GUARDIAN, HOSTILE, ZOMBIE, BED, place), place.toString());
        }
    }

    // The last one is less than two blocks away along each axis, and 2.6 blocks away in space.
    @Test
    void guardianLeavesTheBiteFurtherFromTheBedAlone() {
        for (Bite.Place place : List.of(new Bite.Place(7.99, 64, 20.5), new Bite.Place(14.01, 64, 20.5),
                new Bite.Place(11, 67.01, 20.5), new Bite.Place(11, 61.99, 20.5), new Bite.Place(13.5, 66.5, 22.5))) {
            assertEquals(1, factor(GUARDIAN, HOSTILE, ZOMBIE, BED, place), place.toString());
        }
    }

    // "End the bed bonus as soon as the owner leaves the bed." The same for an owner who is away.
    @Test
    void guardianLeavesTheBiteAloneWhenTheOwnerDoesNotSleep() {
        assertEquals(1, factor(GUARDIAN, HOSTILE, ZOMBIE, AWAKE, BESIDE_THE_BED));
    }

    @Test
    void eachPerkFollowsItsOwnRuleOnly() {
        assertEquals(1, factor(ANKLE_BITER, HOSTILE, ZOMBIE, BED, BESIDE_THE_BED));
        assertEquals(1, factor(GUARDIAN, HOSTILE, SPIDER, AWAKE, BESIDE_THE_BED));
        assertEquals(3, factor(ANKLE_BITER, HOSTILE, SPIDER, BED, BESIDE_THE_BED));
        assertEquals(2, factor(GUARDIAN, HOSTILE, SPIDER, BED, BESIDE_THE_BED));
    }

    // "AAD quirks and perks can come from different families, so each perk runs from its own assigned ID."
    @Test
    void anAllAmericanDogBitesWithThePerkItDrew() {
        assertEquals(3, factor("1|all_american_dog|COMPANION|mastiff|terrier", HOSTILE, SPIDER, BED, BESIDE_THE_BED));
        assertEquals(2, factor("1|all_american_dog|COMPANION|terrier|mastiff", HOSTILE, SPIDER, BED, BESIDE_THE_BED));
    }

    // "Every role gets its Companion slot."
    @Test
    void theCompanionPerkWorksInEveryRole() {
        for (String saved : List.of(ANKLE_BITER, "1|terrier|SERVICE|terrier|terrier|terrier",
                "2|terrier|WORKING|terrier|terrier|terrier|terrier|BORN")) {
            assertEquals(3, factor(saved, HOSTILE, SPIDER, AWAKE, BESIDE_THE_BED), saved);
        }
    }

    @Test
    void theOtherPerksLeaveTheBiteAlone() {
        for (String breed : List.of("border_collie", "husky", "dalmatian", "poodle")) {
            String saved = String.join("|", "1", breed, "COMPANION", breed, breed);
            assertEquals(1, factor(saved, HOSTILE, SPIDER, BED, BESIDE_THE_BED), saved);
        }
    }

    // An exception here would break the hit itself on NeoForge.
    @Test
    void aDogWithoutAReadableProfileBitesAsInTheGame() {
        for (String saved : Arrays.asList(null, "", "1|", "9|chihuahua|COMPANION|chihuahua|chihuahua",
                "1|no_such_breed|COMPANION|no_such_breed|no_such_breed", "1|chihuahua|PIRATE|chihuahua|chihuahua")) {
            assertEquals(1, factor(saved, HOSTILE, SPIDER, BED, BESIDE_THE_BED), "saved " + saved);
        }
    }

    // Possible once level 2 and 3 have perks. Design, section 2: the larger factor counts.
    @Test
    void ofTwoPerksOnOneBiteTheLargerFactorCounts() {
        var bite = new FakeBite(HOSTILE, SPIDER, BED, BESIDE_THE_BED);
        assertEquals(3, BitePerks.factorOf(List.of("sleeping_guardian", "ankle_biter"), bite));
        assertEquals(3, BitePerks.factorOf(List.of("ankle_biter", "sleeping_guardian"), bite));
    }

    private static double factor(String saved, boolean hostile, double height, List<Bite.BedBlock> bed, Bite.Place place) {
        return BitePerks.damageFactor(saved, new FakeBite(hostile, height, bed, place));
    }

    private record FakeBite(boolean targetIsHostile, double targetHeight, List<Bite.BedBlock> bedOfSleepingOwner,
                            Bite.Place target) implements Bite {}
}
