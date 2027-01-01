package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Catalog rules written in docs/dog-system.md ("Initialize a dog", acceptance scenarios) and
 * docs/decisions/0007-breed-model-as-data.md that BreedCatalogTest does not assert.
 */
public final class BreedCatalogRulesTest {
    private final BreedCatalog catalog = BreedCatalog.standard();

    // Rule: ADR 0007 (one breed pool per coat); dog-system.md step 3 (a list of breeds eligible for the coat).
    // Catches: a coat with no breed, so a wolf of that coat cannot be assigned.
    @Test
    void everyCoatHasABreedPool() {
        for (WolfCoat coat : WolfCoat.values()) {
            assertFalse(catalog.poolFor(coat).isEmpty(), "No pool for " + coat);
        }
    }

    // Rule: dog-system.md step 3 (normal: breeds eligible for the coat, AAD excluded; AAD: all non-AAD breeds, each once, 1-24).
    // Catches: a pool that lost or gained a breed, a repeated breed, or AAD in any list.
    @Test
    void eachPoolIsExactlyTheEligibleSourceBreedsAndEachBreedAppearsOnce() {
        List<String> sourceIds = catalog.sourceBreeds().stream().map(BreedCatalog.Breed::id).toList();
        assertEquals(24, sourceIds.size());
        assertEquals(24, new HashSet<>(sourceIds).size(), "A breed appears twice");
        assertFalse(sourceIds.contains(DogProfile.ALL_AMERICAN_DOG_ID));
        for (WolfCoat coat : WolfCoat.values()) {
            Set<String> eligible = new HashSet<>();
            for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
                if (breed.coats().contains(coat)) {
                    eligible.add(breed.id());
                }
            }
            List<String> poolIds = catalog.poolFor(coat).stream().map(BreedCatalog.Breed::id).toList();
            assertEquals(eligible, new HashSet<>(poolIds), "Pool of " + coat);
            assertEquals(eligible.size(), poolIds.size(), "A breed repeats in the pool of " + coat);
        }
    }

    // Rule: dog-system.md example (a Pale wolf that rolls Husky gets Snow Floofer, Sonic Bark and the Husky Service slot).
    // Catches: Husky missing from the Pale pool, or the Husky quirk or Lv 1 perk changed.
    @Test
    void thePaleHuskyExampleResolvesToSnowFlooferAndSonicBark() {
        assertTrue(catalog.poolFor(WolfCoat.PALE).stream().anyMatch(breed -> breed.id().equals("husky")));
        var husky = new DogProfile("husky", DogRole.SERVICE, "husky",
                Map.of(PerkTier.COMPANION, "husky", PerkTier.SERVICE, "husky"));
        assertEquals("snow_floofer", catalog.quirkId(husky));
        assertEquals("sonic_bark", catalog.perkId(husky, PerkTier.COMPANION).orElseThrow());
    }

    // Rule: dog-system.md, acceptance "A Service or Working perk cell is blank": the source is saved (also through encode and decode), the perk stays inactive. Data: Husky has no Service or Working perk in the shipped breeds.tsv.
    // Catches: a blank cell is stored as a perk, or the saved source is dropped from the profile.
    @Test
    void aBlankHigherTierPerkKeepsItsSourceButHasNoPerk() {
        DogProfile dog = new DogProfile("husky", DogRole.WORKING, "husky",
                Map.of(PerkTier.COMPANION, "husky", PerkTier.SERVICE, "husky", PerkTier.WORKING, "husky"));
        dog = DogProfileCodec.decode(DogProfileCodec.encode(dog));
        assertEquals("husky", dog.perkSourceBreedIds().get(PerkTier.SERVICE));
        assertEquals("husky", dog.perkSourceBreedIds().get(PerkTier.WORKING));
        assertTrue(catalog.perkId(dog, PerkTier.SERVICE).isEmpty());
        assertTrue(catalog.perkId(dog, PerkTier.WORKING).isEmpty());
    }

    // Rule: dog-system.md ("The six quirk names are assigned in the planner"). Proves the count of distinct IDs only, not their spelling.
    // Catches: a quirk column that holds a perk or a typo, which creates a seventh quirk.
    @Test
    void sourceBreedsSupplyExactlySixDistinctQuirkIds() {
        Set<String> quirks = new HashSet<>();
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            quirks.add(breed.quirkId());
        }
        assertEquals(6, quirks.size(), "Quirks: " + quirks);
    }

    // Data invariant of the shipped breeds.tsv (every row has a Lv 1 perk; dog-system.md grants every role the Companion slot, which is an entitlement, not a defined perk).
    // Catches: a breed with no Lv 1 perk, so a Companion dog of that breed has no perk.
    @Test
    void everyBreedHasACompanionPerk() {
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            String perk = breed.perkIds().get(PerkTier.COMPANION);
            assertTrue(perk != null && !perk.isBlank() && !perk.equals("-"), "No Lv 1 perk on " + breed.id());
        }
    }
}
