package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dogbreeds.core.DogTagUse.Held;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** One test per row of the decision table in docs/design/dog-tag-item.md, section 2, and one for the order of the rows. */
public final class DogTagUseTest {
    private static final UUID OWNER = UUID.fromString("4eef7a22-177f-4d56-a60a-f85809442b7c");
    private static final UUID STRANGER = UUID.fromString("ee480404-d6af-479a-a9bd-7382957e9c34");
    private static final String HUSKY = "1|husky|COMPANION|husky|husky";
    private static final boolean WEARS_TAG = true;
    private static final boolean NO_TAG = false;

    // Row 1. The owner, 2026-12-30: a vanilla name tag is never refused, on a tagged dog either (ADR 0014).
    @Test
    void anyOtherItemIsLeftToTheGame() {
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.OTHER, dog(OWNER, HUSKY, NO_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.OTHER, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.OTHER, dog(OWNER, HUSKY, WEARS_TAG), STRANGER));
    }

    // Row 2.
    @Test
    void anythingButALivingTamedDogIsLeftToTheGame() {
        for (Held held : Held.values()) {
            assertEquals(DogTagUse.LEAVE_TO_GAME, use(held, null, OWNER));
        }
    }

    // Row 3. A dog can be tamed by a command and have no owner: then nobody is its owner.
    @Test
    void onlyTheOwnerPutsADogTagOn() {
        assertEquals(DogTagUse.NOT_OWNER, use(Held.DOG_TAG, dog(OWNER, HUSKY, NO_TAG), STRANGER));
        assertEquals(DogTagUse.NOT_OWNER, use(Held.DOG_TAG, dog(null, HUSKY, NO_TAG), OWNER));
    }

    // Row 4. No profile, a text the codec rejects, and a breed the catalog does not have.
    @Test
    void aDogWithoutAReadableBreedIsRefused() {
        for (String saved : new String[] {null, "", "9|husky|COMPANION|husky|husky", "1|a|COMPANION|a|a"}) {
            assertEquals(DogTagUse.NO_BREED, use(Held.DOG_TAG, dog(OWNER, saved, NO_TAG), OWNER), saved);
        }
    }

    // Row 5.
    @Test
    void aSecondDogTagIsRefused() {
        assertEquals(DogTagUse.ALREADY_WORN, use(Held.DOG_TAG, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
    }

    // Row 6.
    @Test
    void theOwnerPutsADogTagOnTheirDog() {
        assertEquals(DogTagUse.PUT_ON, use(Held.DOG_TAG, dog(OWNER, HUSKY, NO_TAG), OWNER));
        assertEquals(DogTagUse.PUT_ON, DogTagUse.decide(Held.DOG_TAG, true, dog(OWNER, HUSKY, NO_TAG), OWNER));
    }

    // Row 7. A tag whose breed can no longer be read comes off as well.
    @Test
    void theOwnerTakesTheDogTagOffWithShears() {
        assertEquals(DogTagUse.TAKE_OFF, use(Held.SHEARS, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
        assertEquals(DogTagUse.TAKE_OFF, use(Held.SHEARS, dog(OWNER, null, WEARS_TAG), OWNER));
    }

    // Row 8: somebody else, no tag, a lead or armour that the game's shears take first, and sneaking, as with a saddle.
    @Test
    void anyOtherUseOfShearsIsLeftToTheGame() {
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.SHEARS, dog(OWNER, HUSKY, WEARS_TAG), STRANGER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.SHEARS, dog(null, HUSKY, WEARS_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, use(Held.SHEARS, dog(OWNER, HUSKY, NO_TAG), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME,
                use(Held.SHEARS, new DogTagUse.Dog(OWNER, HUSKY, WEARS_TAG, true), OWNER));
        assertEquals(DogTagUse.LEAVE_TO_GAME, DogTagUse.decide(Held.SHEARS, true, dog(OWNER, HUSKY, WEARS_TAG), OWNER));
    }

    // Catches: a stranger is told about the dog's tag or breed instead of the reason that holds for them.
    @Test
    void aStrangerHearsAboutTheOwnerFirst() {
        assertEquals(DogTagUse.NOT_OWNER, use(Held.DOG_TAG, dog(OWNER, null, WEARS_TAG), STRANGER));
    }

    // Catches: the key opens the window while it has items to swap, or whenever somebody stands in front of a dog.
    @Test
    void theWindowOpensOnlyWhileSneakingWithEmptyHands() {
        assertTrue(DogTagUse.swapOpensWindow(true, true));
        assertFalse(DogTagUse.swapOpensWindow(false, true));
        assertFalse(DogTagUse.swapOpensWindow(true, false));
    }

    private static DogTagUse use(Held held, DogTagUse.Dog dog, UUID player) {
        return DogTagUse.decide(held, false, dog, player);
    }

    private static DogTagUse.Dog dog(UUID owner, String savedProfile, boolean wearsTag) {
        return new DogTagUse.Dog(owner, savedProfile, wearsTag, false);
    }
}
