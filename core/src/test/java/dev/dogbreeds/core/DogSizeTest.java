package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The owner's ruling of 2027-01-01: a grown dog with Ankle Biter is drawn and sized at 75%; puppies stay as they are. */
public final class DogSizeTest {
    private static final String ANKLE_BITER = "1|chihuahua|COMPANION|chihuahua|chihuahua";
    private static final String ANOTHER_PERK = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final String UNREADABLE = "1|no_such_breed|COMPANION|no_such_breed|no_such_breed";
    private static final boolean GROWN = true;
    private static final boolean PUPPY = false;

    @Test
    void aGrownDogWithAnkleBiterIsThreeQuartersTheSize() {
        assertEquals(0.75, DogSize.factor(ANKLE_BITER, GROWN));
    }

    @Test
    void aPuppyWithAnkleBiterKeepsItsSize() {
        assertEquals(1.0, DogSize.factor(ANKLE_BITER, PUPPY));
    }

    @Test
    void aGrownDogWithAnotherPerkKeepsItsSize() {
        assertEquals(1.0, DogSize.factor(ANOTHER_PERK, GROWN));
    }

    @Test
    void aDogWithoutAReadableProfileKeepsItsSize() {
        assertEquals(1.0, DogSize.factor(null, GROWN));
        assertEquals(1.0, DogSize.factor("not a profile", GROWN));
        assertEquals(1.0, DogSize.factor(UNREADABLE, GROWN));
    }

    /** The platforms add this to the game's scale of the dog, as the game's own "add a share of the total". */
    @Test
    void theModifierTakesAQuarterAway() {
        assertEquals(-0.25, DogSize.factor(ANKLE_BITER, GROWN) - 1);
    }
}
