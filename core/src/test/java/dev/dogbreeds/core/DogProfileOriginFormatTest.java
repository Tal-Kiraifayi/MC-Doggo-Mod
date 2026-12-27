package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Version 2 profiles and role field. Rule source: docs/dog-system.md ("Profile v2 adds an origin field after the
 * perk sources"; "Existing v1 profiles retain their data and report unknown origin") and ADR 0005
 * (decoding rejects unknown versions and a field count that differs from the role's tier count).
 */
public final class DogProfileOriginFormatTest {
    private static final String V2_COMPANION = "2|border_collie|COMPANION|border_collie|border_collie|BORN";

    // Rule: dog-system.md (the origin field follows the perk sources).
    // Catches: the origin is read from another position.
    @Test
    void theOriginFollowsThePerkSourcesInEachRole() {
        assertEquals(DogOrigin.BORN, DogProfileCodec.decode(V2_COMPANION).origin());
        DogProfile service = DogProfileCodec.decode("2|husky|SERVICE|husky|husky|husky|TAMED");
        assertEquals(DogOrigin.TAMED, service.origin());
        assertEquals(Map.of(PerkTier.COMPANION, "husky", PerkTier.SERVICE, "husky"), service.perkSourceBreedIds());
        DogProfile working = DogProfileCodec.decode("2|all_american_dog|WORKING|border_collie|poodle|husky|bernese_mountain_dog|TAMED_BEFORE_DOGGO");
        assertEquals(DogOrigin.TAMED_BEFORE_DOGGO, working.origin());
        assertEquals("bernese_mountain_dog", working.perkSourceBreedIds().get(PerkTier.WORKING));
    }

    // Rule: dog-system.md (v1 reports unknown origin) and ADR 0005 (version 1 stays readable and writable).
    // Catches: an UNKNOWN origin is written as version 2, which an older build would reject.
    @Test
    void anUnknownOriginIsWrittenAsAVersionOneString() {
        var dog = new DogProfile("border_collie", DogRole.COMPANION, "border_collie",
                Map.of(PerkTier.COMPANION, "border_collie"), DogOrigin.UNKNOWN);
        assertEquals("1|border_collie|COMPANION|border_collie|border_collie", DogProfileCodec.encode(dog));
    }

    // Rule: ADR 0005 (a field count that differs from the role's tier count is rejected), for version 2.
    // Catches: a version 2 string without its origin, or with a second one, is accepted.
    @Test
    void aVersionTwoStringNeedsExactlyOneOrigin() {
        rejects("2|border_collie|COMPANION|border_collie|border_collie");
        rejects(V2_COMPANION + "|BORN");
        rejects(V2_COMPANION + "|");
        rejects("2|border_collie|SERVICE|border_collie|border_collie|BORN");
    }

    // Rule: ADR 0005 (unusable profiles are refused with IllegalArgumentException, which the adapters catch).
    // Catches: an origin name that is unknown, in another case or blank is accepted or throws another exception type.
    @Test
    void anUnknownOriginNameIsRejected() {
        for (String origin : List.of("", "born", "ADOPTED", "Tamed before Doggo", " BORN")) {
            rejects("2|border_collie|COMPANION|border_collie|border_collie|" + origin);
        }
    }

    // Rule: ADR 0005 (the role field decides the slot count). The roles are COMPANION, SERVICE and WORKING.
    // Catches: a role name that is unknown, lower case or blank is accepted or throws another exception type.
    @Test
    void anUnknownRoleNameIsRejected() {
        for (String role : List.of("", "companion", "PUPPY", "Service", "COMPANION ")) {
            rejects("1|border_collie|" + role + "|border_collie|border_collie");
        }
    }

    // Rule: dog-system.md (the role grants Lv 1; Lv 1 and Lv 2; Lv 1, Lv 2 and Lv 3), in tier order.
    // Catches: a role with a wrong slot set or order, which shifts every saved perk source.
    @Test
    void eachRoleGrantsItsPerkTiersInOrder() {
        assertEquals(List.of(PerkTier.COMPANION), DogRole.COMPANION.perkTiers());
        assertEquals(List.of(PerkTier.COMPANION, PerkTier.SERVICE), DogRole.SERVICE.perkTiers());
        assertEquals(List.of(PerkTier.COMPANION, PerkTier.SERVICE, PerkTier.WORKING), DogRole.WORKING.perkTiers());
    }

    private static void rejects(String saved) {
        assertThrows(IllegalArgumentException.class, () -> DogProfileCodec.decode(saved),
                "Should reject: \"" + saved + "\"");
    }
}
