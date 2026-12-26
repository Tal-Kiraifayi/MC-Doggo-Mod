package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Malformed saved profiles. Expected values come from docs/decisions/0005-save-format-and-migration.md (ADR 0005)
 * and docs/dog-system.md. The adapters catch IllegalArgumentException, so that is how a profile is to be refused.
 */
public final class DogProfileCodecTest {
    private static final String COMPANION = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final String SERVICE = COMPANION.replace("COMPANION", "SERVICE") + "|border_collie";
    private static final String WORKING = COMPANION.replace("COMPANION", "WORKING") + "|border_collie|border_collie";
    private static final String AAD_WORKING =
            "1|all_american_dog|WORKING|border_collie|poodle|husky|bernese_mountain_dog";
    private static final List<String> ALL_ROLES = List.of(COMPANION, SERVICE, WORKING);

    // Rule: ADR 0005 (5, 6 and 7 fields) and known-issues.md.
    // Catches: the expected count is 4 + tiers + 1, so the Companion string is rejected.
    @Test
    void versionOneStringsDecodeAtEachRolesFieldCount() {
        assertEquals(1, DogProfileCodec.decode(COMPANION).perkSourceBreedIds().size());
        assertEquals(2, DogProfileCodec.decode(SERVICE).perkSourceBreedIds().size());
        assertEquals(3, DogProfileCodec.decode(WORKING).perkSourceBreedIds().size());
    }

    // Rule: ADR 0005 (unknown format is rejected). Empty text has no version.
    // Catches: the "fields.length < 4" check is removed, so the code reads fields[2] and throws
    // ArrayIndexOutOfBoundsException instead of IllegalArgumentException.
    @Test
    void emptyTextIsRejected() {
        rejects("");
    }

    // Rule: ADR 0005 (unknown format versions are rejected).
    // Catches: the version test is removed, so "3" or "abc" with a good body decodes.
    @Test
    void unknownAndFutureVersionsAreRejected() {
        String body = "|border_collie|COMPANION|border_collie|border_collie";
        for (String version : List.of("0", "3", "4", "99", "01", "1.0", "-1", "abc", "99999999999999999999")) {
            rejects(version + body);
            rejects(version + body + "|TAMED");
        }
    }

    // Rule: ADR 0005. A version of " 1" or "1 " is not a known version string.
    // Catches: the version is compared after trim().
    @Test
    void blanksAroundTheVersionAreRejected() {
        rejects(" " + COMPANION);
        rejects(COMPANION.replaceFirst("^1", "1 "));
    }

    // Rule: ADR 0005 (a field count that differs from the role's tier count is rejected).
    // Catches: the count check is removed, so a short string fails with
    // ArrayIndexOutOfBoundsException instead of IllegalArgumentException.
    @Test
    void aMissingFieldIsRejected() {
        for (String saved : ALL_ROLES) {
            rejects(saved.substring(0, saved.lastIndexOf('|')));
        }
    }

    // Rule: ADR 0005, same as above.
    // Catches: the check is "fields.length < expected" instead of "!=".
    @Test
    void anExtraFieldIsRejected() {
        for (String saved : ALL_ROLES) {
            rejects(saved + "|border_collie");
        }
    }

    // Rule: ADR 0005. A trailing separator adds an empty field, which is one too many.
    // Catches: split("\\|") without the -1 limit drops trailing empty fields.
    @Test
    void aTrailingSeparatorIsRejected() {
        for (String saved : ALL_ROLES) {
            rejects(saved + "|");
        }
    }

    // Rule: ADR 0005. Text cut off at a separator has too few fields for its role.
    // Catches: the count check accepts any string with at least 4 fields.
    @Test
    void textCutOffAtASeparatorIsRejected() {
        for (int cut = AAD_WORKING.indexOf('|'); cut >= 0; cut = AAD_WORKING.indexOf('|', cut + 1)) {
            rejects(AAD_WORKING.substring(0, cut));
        }
    }

    // Rule: ADR 0005. The field separator is "|"; other separators leave one field.
    // Catches: the split pattern is "[|,;]".
    @Test
    void aWrongSeparatorIsRejected() {
        for (String separator : List.of(",", ";", "\t", " ", "/", ":")) {
            rejects(COMPANION.replace("|", separator));
        }
    }

    // Rule: dog-system.md (AAD draws from the list of non-AAD breeds), so no trait comes from AAD.
    // Catches: the AAD check is removed from DogProfile's constructor.
    @Test
    void allAmericanDogCannotBeATraitSource() {
        rejects("1|border_collie|COMPANION|all_american_dog|border_collie");
        rejects("1|all_american_dog|COMPANION|all_american_dog|border_collie");
        rejects("1|all_american_dog|COMPANION|border_collie|all_american_dog");
    }

    // Rule: dog-system.md (the selected breed supplies the quirk and each perk slot).
    // Catches: the constructor checks only the quirk source, not the perk sources.
    @Test
    void aNormalBreedMustSupplyAllItsOwnTraits() {
        rejects("1|border_collie|COMPANION|poodle|border_collie");
        rejects("1|border_collie|COMPANION|border_collie|poodle");
        rejects("1|border_collie|WORKING|border_collie|border_collie|poodle|border_collie");
    }

    // Rule: dog-system.md (a role determines which slots exist).
    // Catches: the slot check in DogProfile's constructor is removed.
    @Test
    void perkSlotsMustMatchTheRole() {
        Map<PerkTier, String> tooMany = Map.of(PerkTier.COMPANION, "border_collie", PerkTier.SERVICE, "border_collie");
        Map<PerkTier, String> tooFew = Map.of(PerkTier.COMPANION, "border_collie");
        assertThrows(IllegalArgumentException.class,
                () -> new DogProfile("border_collie", DogRole.COMPANION, "border_collie", tooMany));
        assertThrows(IllegalArgumentException.class,
                () -> new DogProfile("border_collie", DogRole.SERVICE, "border_collie", tooFew));
    }

    // Rule: dog-system.md (save the origin).
    // Catches: encode leaves the origin out, or decode always returns UNKNOWN.
    @Test
    void everyOriginSurvivesARoundTrip() {
        Map<PerkTier, String> perks = Map.of(PerkTier.COMPANION, "poodle", PerkTier.SERVICE, "husky",
                PerkTier.WORKING, "bernese_mountain_dog");
        for (DogOrigin origin : DogOrigin.values()) {
            var dog = new DogProfile("all_american_dog", DogRole.WORKING, "border_collie", perks, origin);
            assertEquals(dog, DogProfileCodec.decode(DogProfileCodec.encode(dog)));
        }
    }

    private static void rejects(String saved) {
        assertThrows(IllegalArgumentException.class, () -> DogProfileCodec.decode(saved),
                "Should reject: \"" + saved + "\"");
    }
}
