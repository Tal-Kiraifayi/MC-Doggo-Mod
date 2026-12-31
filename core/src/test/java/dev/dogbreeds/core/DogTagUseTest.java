package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One test per row of the decision table in docs/design/dog-tag-item.md, section 2, and one for the order of the rows. */
public final class DogTagUseTest {
    private static final UUID OWNER = UUID.fromString("4eef7a22-177f-4d56-a60a-f85809442b7c");
    private static final UUID STRANGER = UUID.fromString("ee480404-d6af-479a-a9bd-7382957e9c34");
    private static final String HUSKY = "1|husky|COMPANION|husky|husky";
    private static final boolean DOG_TAG = true;
    private static final boolean OTHER_ITEM = false;
    private static final boolean WEARS_TAG = true;
    private static final boolean NO_TAG = false;

    // Row 1. The owner, 2026-12-30: a vanilla name tag is never refused, on a tagged dog either (ADR 0014).
    @Test
    void anyOtherItemIsLeftToTheGame() {
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(OTHER_ITEM, dog(OWNER, HUSKY, NO_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(OTHER_ITEM, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(OTHER_ITEM, dog(OWNER, HUSKY, WEARS_TAG), STRANGER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(OTHER_ITEM, null, OWNER));
    }

    // Row 2.
    @Test
    void aDogTagOnAnythingButALivingTamedDogIsLeftToTheGame() {
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(DOG_TAG, null, OWNER));
    }

    // Row 3. A dog can be tamed by a command and have no owner: then nobody is its owner.
    @Test
    void onlyTheOwnerPutsADogTagOn() {
        assertEquals(DogTagUse.NOT_OWNER, DogTagUse.decide(DOG_TAG, dog(OWNER, HUSKY, NO_TAG), STRANGER));
        assertEquals(DogTagUse.NOT_OWNER, DogTagUse.decide(DOG_TAG, dog(null, HUSKY, NO_TAG), OWNER));
    }

    // Row 4. No profile, a text the codec rejects, and a breed the catalog does not have.
    @Test
    void aDogWithoutAReadableBreedIsRefused() {
        for (String saved : new String[] {null, "", "9|husky|COMPANION|husky|husky", "1|a|COMPANION|a|a"}) {
            assertEquals(DogTagUse.NO_BREED, DogTagUse.decide(DOG_TAG, dog(OWNER, saved, NO_TAG), OWNER), saved);
        }
    }

    // Row 5.
    @Test
    void aSecondDogTagIsRefused() {
        assertEquals(DogTagUse.ALREADY_WORN, DogTagUse.decide(DOG_TAG, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
    }

    // Row 6.
    @Test
    void theOwnerPutsADogTagOnTheirDog() {
        assertEquals(DogTagUse.PUT_ON, DogTagUse.decide(DOG_TAG, dog(OWNER, HUSKY, NO_TAG), OWNER));
    }

    // Catches: a stranger is told about the dog's tag or breed instead of the reason that holds for them.
    @Test
    void aStrangerHearsAboutTheOwnerFirst() {
        assertEquals(DogTagUse.NOT_OWNER, DogTagUse.decide(DOG_TAG, dog(OWNER, null, WEARS_TAG), STRANGER));
    }

    private static DogTagUse.Dog dog(UUID owner, String savedProfile, boolean wearsTag) {
        return new DogTagUse.Dog(owner, savedProfile, wearsTag);
    }
}
