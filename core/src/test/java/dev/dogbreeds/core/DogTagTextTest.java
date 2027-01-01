package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The sentences of docs/design/dog-tag-item.md, section 5. A change of wording changes this test. */
public final class DogTagTextTest {
    private static final String TAMED_HUSKY = "2|husky|COMPANION|husky|husky|TAMED";
    private static final String BORN_HUSKY = "2|husky|COMPANION|husky|husky|BORN";
    private static final String OLD_HUSKY = "1|husky|COMPANION|husky|husky";
    private static final String MOMENT = "1|290500|104|64|-230|minecraft:overworld";
    private static final String MOMENT_TEXT = "Day 12, 08:30, at 104, 64, -230";
    private static final String UNKNOWN_ORIGIN = "Born or tamed: unknown";

    @Test
    void theShortLineShowsNameBreedAndOwner() {
        assertEquals("Rex \u00b7 Husky \u00b7 Owner: Alex", shortLine("Rex", "Alex", TAMED_HUSKY));
    }

    @Test
    void theShortLineLeavesOutAMissingName() {
        assertEquals("Husky \u00b7 Owner: Alex", shortLine(null, "Alex", TAMED_HUSKY));
        assertEquals("Husky \u00b7 Owner: Alex", shortLine(" ", "Alex", TAMED_HUSKY));
    }

    @Test
    void theShortLineSaysWhatIsUnknown() {
        assertEquals("Rex \u00b7 Husky \u00b7 Owner: unknown", shortLine("Rex", null, TAMED_HUSKY));
        assertEquals("Rex \u00b7 Breed: unknown \u00b7 Owner: Alex", shortLine("Rex", "Alex", "bad-format"));
    }

    // Catches: a name brings its own separator, colon or line break and adds an owner that is not true.
    @Test
    void aNameCannotLookLikeAnotherPart() {
        for (String separator : new String[] {" \u00b7 ", "\u0387", "\u2022", "\u30fb", "\u2e31", "\n", "\u2028", "\u00a7",
                "\u202e", "\u200b", "\u00a0", "\u3000\u3000", "\u2003", "\u3164"}) {
            for (String colon : new String[] {":", "\uff1a", "\ua789", "\u2236", "\u02d0", "\u0589", "\ufe55"}) {
                String name = "Rex" + separator + "Owner" + colon + " Bob";
                assertEquals("Rex Owner Bob \u00b7 Husky \u00b7 Owner: Alex", shortLine(name, "Alex", TAMED_HUSKY), name);
                assertEquals("Name: Rex Owner Bob", fields(name, "Alex", TAMED_HUSKY, MOMENT).get(0), name);
            }
        }
    }

    // Catches: the visarga, a sign of Hindi and Gujarati letters, is taken for the colon that it looks like.
    @Test
    void aNameKeepsTheSignsOfItsLetters() {
        for (String name : new String[] {"\u0926\u0941\u0903\u0916", "\u0aa6\u0ac1\u0a83\u0a96"}) {
            assertEquals(name + " \u00b7 Husky \u00b7 Owner: Alex", shortLine(name, "Alex", TAMED_HUSKY));
            assertEquals("Name: " + name, fields(name, "Alex", TAMED_HUSKY, MOMENT).get(0));
        }
    }

    // A proxy or a platform can let an owner's name hold any character.
    @Test
    void anOwnersNameIsCleanedLikeADogs() {
        String name = "Alex\u0387\u3000Breed\uff1a Poodle";
        assertEquals("Rex \u00b7 Husky \u00b7 Owner: Alex Breed Poodle", shortLine("Rex", name, TAMED_HUSKY));
        assertEquals("Owner: Alex Breed Poodle", fields("Rex", name, TAMED_HUSKY, MOMENT).get(1));
        assertEquals("Owner: unknown", fields("Rex", "\u3000", TAMED_HUSKY, MOMENT).get(1));
    }

    @Test
    void aLongNameIsCut() {
        assertEquals("a".repeat(23) + "\u2026 \u00b7 Husky \u00b7 Owner: Alex", shortLine("a".repeat(25), "Alex", TAMED_HUSKY));
        assertEquals("a".repeat(24) + " \u00b7 Husky \u00b7 Owner: Alex", shortLine("a".repeat(24), "Alex", TAMED_HUSKY));
        assertEquals("Name: " + "a".repeat(23) + "\u2026", fields("a".repeat(50), "Alex", TAMED_HUSKY, MOMENT).get(0));
    }

    // Catches: the window wraps a name of an anvil's length, and its end stands on a line of its own like a field. The
    // game keeps at most 16 pixels of the width free, a glyph takes at most 10, and “Owner: ” takes 36.
    @Test
    void theLongestNameStaysOnItsLineInTheWindow() {
        assertEquals("Name: " + "a".repeat(23) + "\u2026", fields("a".repeat(40) + " Owner: Al", "Alex", TAMED_HUSKY, MOMENT).get(0));
        String widest = fields("Rex", "\u72ac".repeat(50), TAMED_HUSKY, MOMENT).get(1).substring("Owner: ".length());
        assertTrue(36 + 10 * widest.codePointCount(0, widest.length()) <= DogTagText.WINDOW_WIDTH - 16, widest);
    }

    // The owner's decision, 2026-12-30: each on a line of its own, in this order.
    @Test
    void theFieldsOfACompanion() {
        assertEquals(List.of("Name: Rex", "Owner: Alex", "Breed: Husky", "Role: Companion", "Quirk: Snow Floofer",
                "Perk Lv 1: Sonic Bark", "Tamed: " + MOMENT_TEXT), fields("Rex", "Alex", TAMED_HUSKY, MOMENT));
    }

    // Rule: dog-system.md, the table of roles. "Not discovered yet" is the owner's text for a perk not designed yet.
    @Test
    void aServiceDogHasTwoPerkLines() {
        assertEquals(List.of("Perk Lv 1: Sonic Bark", "Perk Lv 2: Not discovered yet"),
                perkLines("2|husky|SERVICE|husky|husky|husky|TAMED"));
    }

    @Test
    void aWorkingDogHasThreePerkLines() {
        assertEquals(List.of("Perk Lv 1: Sonic Bark", "Perk Lv 2: Not discovered yet", "Perk Lv 3: Not discovered yet"),
                perkLines("2|husky|WORKING|husky|husky|husky|husky|TAMED"));
    }

    // Rule: dog-system.md (an All American Dog draws the quirk and each perk from its own source).
    @Test
    void anAllAmericanDogShowsTheTraitsOfItsSources() {
        var fields = fields("Rex", "Alex", "2|all_american_dog|COMPANION|poodle|border_collie|BORN", MOMENT);
        assertEquals(List.of("Breed: All American Dog", "Role: Companion", "Quirk: Splash Zone", "Perk Lv 1: Bring It"),
                fields.subList(2, 6));
    }

    // The owner, 2026-12-31: the quirk Water Dog is now Splash Zone, and the perk keeps its name. A save holds the breeds
    // only, so dogs saved before the change show it as well.
    @Test
    void aDogSavedBeforeTheNewNameHasTheQuirkSplashZone() {
        for (String saved : List.of("1|poodle|COMPANION|poodle|poodle",
                "2|golden_retriever|COMPANION|golden_retriever|golden_retriever|TAMED",
                "1|all_american_dog|COMPANION|newfoundland|labrador_retriever")) {
            assertEquals(List.of("Quirk: Splash Zone", "Perk Lv 1: Water Dog"),
                    fields("Rex", "Alex", saved, MOMENT).subList(4, 6), saved);
        }
    }

    @Test
    void whatIsMissingOrUnreadableIsSaid() {
        assertEquals(List.of("Name: none", "Owner: unknown", "Breed: unknown", "Role: unknown", "Quirk: unknown",
                "Perk: unknown", UNKNOWN_ORIGIN), fields(null, null, "bad-format", MOMENT));
    }

    // Tamed: a place to find wolves. The owner, 2026-12-30: the first word carries the meaning (ADR 0014).
    @Test
    void aTamedDogSaysTamed() {
        assertEquals("Tamed: " + MOMENT_TEXT, fields("Rex", "Alex", TAMED_HUSKY, MOMENT).getLast());
    }

    // Born: where its parents were. A puppy is born tame, and is still never called tamed.
    @Test
    void aPuppySaysBorn() {
        assertEquals("Born: " + MOMENT_TEXT, fields("Rex", "Alex", BORN_HUSKY, MOMENT).getLast());
    }

    // Catches: a guess for a dog from before, whose origin or moment was never saved.
    @Test
    void aMomentThatWasNeverSavedIsUnknown() {
        assertEquals(UNKNOWN_ORIGIN, fields("Rex", "Alex", TAMED_HUSKY, null).getLast());
        assertEquals(UNKNOWN_ORIGIN, fields("Rex", "Alex", BORN_HUSKY, "bad-format").getLast());
        assertEquals(UNKNOWN_ORIGIN, fields("Rex", "Alex", OLD_HUSKY, null).getLast());
        assertEquals(UNKNOWN_ORIGIN,
                fields("Rex", "Alex", "2|husky|COMPANION|husky|husky|TAMED_BEFORE_DOGGO", MOMENT).getLast());
    }

    @Test
    void theMemorialAddsTheDeathToTheFields() {
        var facts = new DogTagFacts("Rex", "Alex", BORN_HUSKY, MOMENT);
        var memorial = DogTagText.memorial(facts, new DogMoment(87 * 24_000 + 13_084, -15, 71, 402, "minecraft:the_nether"));
        assertEquals(DogTagText.fields(facts), memorial.subList(0, memorial.size() - 1));
        assertEquals("Died: Day 87, 19:05, at -15, 71, 402 in the Nether", memorial.getLast());
    }

    // The game allows 256 lines of description on an item. A window line of 300 pixels wraps, and the window scrolls.
    @Test
    void theLongestCaseStaysReadable() {
        var facts = new DogTagFacts("W".repeat(200), "W".repeat(200),
                "2|bernese_mountain_dog|WORKING|bernese_mountain_dog|bernese_mountain_dog|bernese_mountain_dog|bernese_mountain_dog|TAMED",
                "1|2399999999|-29999999|-64|-29999999|minecraft:the_nether");
        var memorial = DogTagText.memorial(facts, new DogMoment(2_399_999_999L, -29_999_999, -64, -29_999_999, "minecraft:the_nether"));
        assertEquals(10, memorial.size());
        assertTrue(memorial.stream().allMatch(line -> line.length() <= 80), memorial.toString());
    }

    @Test
    void everyRefusalSaysWhy() {
        assertEquals("Only this dog's owner can put a dog tag on it.", DogTagText.refusal(DogTagUse.NOT_OWNER));
        assertEquals("Doggo knows no breed for this dog, so it can't wear a dog tag.",
                DogTagText.refusal(DogTagUse.NO_BREED));
        assertEquals("This dog already wears a dog tag.", DogTagText.refusal(DogTagUse.ALREADY_WORN));
        for (DogTagUse use : List.of(DogTagUse.LEAVE_TO_GAME, DogTagUse.PUT_ON, DogTagUse.TAKE_OFF)) {
            assertThrows(IllegalArgumentException.class, () -> DogTagText.refusal(use));
        }
    }

    // Catches: a new quirk or perk in breeds.tsv without a name for players.
    @Test
    void everyTraitInTheCatalogHasAName() {
        for (BreedCatalog.Breed breed : BreedCatalog.standard().sourceBreeds()) {
            DogTraits.nameOf(breed.quirkId());
            breed.perkIds().values().forEach(DogTraits::nameOf);
        }
    }

    private static String shortLine(String dogName, String ownerName, String savedProfile) {
        return DogTagText.shortLine(new DogTagFacts(dogName, ownerName, savedProfile, null));
    }

    private static List<String> fields(String dogName, String ownerName, String savedProfile, String savedMoment) {
        return DogTagText.fields(new DogTagFacts(dogName, ownerName, savedProfile, savedMoment));
    }

    private static List<String> perkLines(String savedProfile) {
        return fields("Rex", "Alex", savedProfile, MOMENT).stream().filter(line -> line.startsWith("Perk")).toList();
    }
}
