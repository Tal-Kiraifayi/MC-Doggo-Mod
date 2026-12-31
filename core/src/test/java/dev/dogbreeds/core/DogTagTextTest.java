package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/** The sentences of docs/design/dog-tag-item.md, section 6. They are proposed: a change of wording changes this test. */
public final class DogTagTextTest {
    private static final String HUSKY = "1|husky|COMPANION|husky|husky";

    @Test
    void theFirstLineNamesTheDogAndItsOwner() {
        assertEquals("Rex \u00b7 Owner: Alex", nameLine("Rex", "Alex"));
    }

    @Test
    void aDogWithoutANameShowsItsOwnerOnly() {
        assertEquals("Owner: Alex", nameLine(null, "Alex"));
        assertEquals("Owner: Alex", nameLine(" ", "Alex"));
    }

    @Test
    void anOwnerTheServerDoesNotKnowIsCalledUnknown() {
        assertEquals("Rex \u00b7 Owner: unknown", nameLine("Rex", null));
        assertEquals("Rex \u00b7 Owner: unknown", nameLine("Rex", ""));
    }

    @Test
    void theSecondLineShowsBreedRoleAndTraits() {
        assertEquals("Husky (Companion) \u00b7 Snow Floofer, Sonic Bark", breedLine(HUSKY));
    }

    // Rule: dog-system.md (an All American Dog draws the quirk and each perk from its own source; a tier without a
    // defined perk stays inactive, so there is nothing to show for it).
    @Test
    void anAllAmericanDogShowsTheTraitsOfItsSources() {
        assertEquals("All American Dog (Service) \u00b7 Water Dog, Bring It",
                breedLine("2|all_american_dog|SERVICE|poodle|border_collie|husky|BORN"));
    }

    // The planner calls both the quirk and the perk of these breeds Water Dog.
    @Test
    void aTraitNameIsShownOnce() {
        assertEquals("Poodle (Companion) \u00b7 Water Dog", breedLine("1|poodle|COMPANION|poodle|poodle"));
    }

    @Test
    void aBreedThatCannotBeReadIsCalledUnknown() {
        for (String saved : new String[] {null, "bad-format", "1|a|COMPANION|a|a"}) {
            assertEquals("Breed: unknown", breedLine(saved), saved);
        }
    }

    @Test
    void everyRefusalSaysWhy() {
        assertEquals("Only this dog's owner can put a dog tag on it.", DogTagText.refusal(DogTagUse.NOT_OWNER));
        assertEquals("Doggo knows no breed for this dog, so it can't wear a dog tag.",
                DogTagText.refusal(DogTagUse.NO_BREED));
        assertEquals("This dog already wears a dog tag.", DogTagText.refusal(DogTagUse.ALREADY_WORN));
        assertThrows(IllegalArgumentException.class, () -> DogTagText.refusal(DogTagUse.LEAVE_TO_GAME));
        assertThrows(IllegalArgumentException.class, () -> DogTagText.refusal(DogTagUse.PUT_ON));
    }

    // Catches: a new quirk or perk in breeds.tsv without a name for players.
    @Test
    void everyTraitInTheCatalogHasAName() {
        for (BreedCatalog.Breed breed : BreedCatalog.standard().sourceBreeds()) {
            DogTraits.nameOf(breed.quirkId());
            breed.perkIds().values().forEach(DogTraits::nameOf);
        }
    }

    private static String nameLine(String dogName, String ownerName) {
        return DogTagText.line(DogTagLine.NAME_AND_OWNER, dogName, ownerName, HUSKY);
    }

    private static String breedLine(String savedProfile) {
        return DogTagText.line(DogTagLine.BREED_AND_TRAITS, "Rex", "Alex", savedProfile);
    }
}
