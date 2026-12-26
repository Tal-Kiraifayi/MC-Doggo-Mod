package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * The bundled catalog, and the coat IDs that a caller can hand to it. The catalog's parser is private and reads only
 * the bundled breeds.tsv, so a malformed catalog cannot be tested from here.
 */
public final class BreedCatalogTest {
    private final BreedCatalog catalog = BreedCatalog.standard();

    // Rule: BreedCatalog.java (breed choices for this coat) and dog-system.md.
    // Catches: poolFor returns sourceBreeds() for every coat.
    @Test
    void aCoatPoolHoldsOnlyBreedsOfThatCoat() {
        for (WolfCoat coat : WolfCoat.values()) {
            for (BreedCatalog.Breed breed : catalog.poolFor(coat)) {
                assertTrue(breed.coats().contains(coat), breed.id() + " is not a " + coat + " breed");
            }
        }
    }

    // Rule: README.md (a dash is an inactive slot with no perk defined).
    // Catches: parseBreed stores "-" as a perk ID.
    @Test
    void noBreedHasADashForAPerk() {
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            for (String perkId : breed.perkIds().values()) {
                assertNotEquals("-", perkId, "Placeholder perk on " + breed.id());
            }
        }
    }

    // Rule: BreedCatalog.java (empty when the tier is absent from the role).
    // Catches: the null check on the source ID is removed, so breed(null) throws.
    @Test
    void aTierAbsentFromTheRoleHasNoPerk() {
        var dog = new DogProfile("border_collie", DogRole.COMPANION, "border_collie",
                Map.of(PerkTier.COMPANION, "border_collie"));
        assertTrue(catalog.perkId(dog, PerkTier.WORKING).isEmpty());
    }

    // Rule: WolfCoat.java (a registry ID or its unqualified path is accepted).
    // Catches: fromVanillaId accepts only the qualified form, so "pale" fails.
    @Test
    void aCoatIdWithoutANamespaceIsAccepted() {
        for (WolfCoat coat : WolfCoat.values()) {
            String path = coat.vanillaId().substring("minecraft:".length());
            assertEquals(coat, WolfCoat.fromVanillaId(path));
            assertEquals(coat, WolfCoat.fromVanillaId(coat.vanillaId()));
        }
    }
}
