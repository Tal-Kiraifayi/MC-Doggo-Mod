package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * What a caller can hand to the catalog: breed IDs and coat IDs. The catalog itself has no outside input, as its
 * parser is private and reads only the bundled breeds.tsv, so a malformed catalog cannot be tested from here.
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
    void aDashOrBlankPerkCellIsNotAPerkId() {
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            for (String perkId : breed.perkIds().values()) {
                assertFalse(perkId.isBlank() || perkId.equals("-"), "Placeholder perk on " + breed.id());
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

    // Rule: known-issues.md (R2: an unknown breed ID must not be cleared silently).
    // Catches: breed() returns null or an empty Breed for an unknown ID.
    @Test
    void anUnknownBreedIdIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> catalog.breed("ghost_dog"));
    }

    // Rule: known-issues.md. A saved profile keeps an unknown breed, and resolving it fails loudly.
    // Catches: quirkId returns an empty string for an unknown source.
    @Test
    void aSavedProfileWithAnUnknownBreedFailsToResolveItsQuirk() {
        DogProfile dog = DogProfileCodec.decode("1|ghost_dog|COMPANION|ghost_dog|ghost_dog");
        assertThrows(IllegalArgumentException.class, () -> catalog.quirkId(dog));
    }

    // Rule: same as above, for the perk path.
    // Catches: perkId returns Optional.empty() when the source breed is unknown.
    @Test
    void aSavedProfileWithAnUnknownBreedFailsToResolveItsPerk() {
        DogProfile dog = DogProfileCodec.decode("1|ghost_dog|COMPANION|ghost_dog|ghost_dog");
        assertThrows(IllegalArgumentException.class, () -> catalog.perkId(dog, PerkTier.COMPANION));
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
