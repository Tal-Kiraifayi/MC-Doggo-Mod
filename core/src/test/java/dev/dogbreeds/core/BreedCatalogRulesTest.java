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

    // Rule: dog-system.md step 3 ("excluding AAD"; "each breed appearing once"; AAD is the 25th outcome).
    // Catches: AAD or a repeated breed in the source list, which skews the AAD draw.
    @Test
    void sourceBreedsListEachBreedOnceAndNeverAllAmericanDog() {
        Set<String> seen = new HashSet<>();
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            assertTrue(seen.add(breed.id()), "Repeated breed " + breed.id());
            assertFalse(DogProfile.ALL_AMERICAN_DOG_ID.equals(breed.id()), "AAD is a source breed");
        }
    }

    // Rule: dog-system.md step 3 (a normal pool excludes AAD; AAD is no trait source).
    // Catches: AAD is a pool member of any coat.
    @Test
    void noCoatPoolHoldsAllAmericanDog() {
        for (WolfCoat coat : WolfCoat.values()) {
            for (BreedCatalog.Breed breed : catalog.poolFor(coat)) {
                assertFalse(DogProfile.ALL_AMERICAN_DOG_ID.equals(breed.id()), "AAD in pool of " + coat);
            }
        }
    }

    // Rule: dog-system.md ("number it from 1 to X - 1"): a pool is a sub-list of the source breeds, in catalog order.
    // Catches: poolFor returns breeds that sourceBreeds does not hold, or reorders them.
    @Test
    void aCoatPoolKeepsCatalogOrder() {
        List<BreedCatalog.Breed> sources = catalog.sourceBreeds();
        for (WolfCoat coat : WolfCoat.values()) {
            int last = -1;
            for (BreedCatalog.Breed breed : catalog.poolFor(coat)) {
                int position = sources.indexOf(breed);
                assertTrue(position > last, breed.id() + " is out of order or not a source breed");
                last = position;
            }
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

    // Rule: dog-system.md, acceptance "A Service or Working perk cell is blank": the source is saved, the perk stays inactive.
    // Catches: a blank cell is stored as a perk, or the saved source is dropped from the profile.
    @Test
    void aBlankHigherTierPerkKeepsItsSourceButHasNoPerk() {
        var dog = new DogProfile("husky", DogRole.WORKING, "husky",
                Map.of(PerkTier.COMPANION, "husky", PerkTier.SERVICE, "husky", PerkTier.WORKING, "husky"));
        assertEquals("husky", dog.perkSourceBreedIds().get(PerkTier.SERVICE));
        assertEquals("husky", dog.perkSourceBreedIds().get(PerkTier.WORKING));
        assertTrue(catalog.perkId(dog, PerkTier.SERVICE).isEmpty());
        assertTrue(catalog.perkId(dog, PerkTier.WORKING).isEmpty());
    }

    // Rule: dog-system.md (the planner has six quirks, each assigned to its breeds).
    // Catches: a quirk column that holds a perk or a typo, which creates a seventh quirk.
    @Test
    void theCatalogHoldsSixQuirks() {
        Set<String> quirks = new HashSet<>();
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            quirks.add(breed.quirkId());
        }
        assertEquals(6, quirks.size(), "Quirks: " + quirks);
    }

    // Rule: dog-system.md ("Every role gets its Companion slot"): every breed supplies a Companion perk to the Companion slot.
    // Catches: a breed with no Lv 1 perk, so a Companion dog of that breed has no perk.
    @Test
    void everyBreedHasACompanionPerk() {
        for (BreedCatalog.Breed breed : catalog.sourceBreeds()) {
            assertTrue(breed.perkIds().containsKey(PerkTier.COMPANION), "No Lv 1 perk on " + breed.id());
        }
    }

    // Rule: known-issues R2 (an unknown breed ID is not silently replaced) and BreedCatalog.breed (unknown source breed).
    // Catches: breed() returns null or another breed for an ID the catalog does not hold.
    @Test
    void anUnknownOrReservedBreedIdIsRefusedByLookup() {
        assertThrows(IllegalArgumentException.class, () -> catalog.breed("ghost_dog"));
        assertThrows(IllegalArgumentException.class, () -> catalog.breed(DogProfile.ALL_AMERICAN_DOG_ID));
    }
}
