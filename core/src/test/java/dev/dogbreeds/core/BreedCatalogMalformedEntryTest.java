package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * Malformed breed catalog entries (known-issues R1, issue #19). The catalog reads only the bundled breeds.tsv,
 * so these tests reach its private entry parser and constructor by reflection, without changing production code.
 * Expected values come from README.md (a dash in a perk column is an inactive slot), VANILLA_WOLF_SPEC.md (the coats)
 * and docs/decisions/0007 (one breed pool per coat). A catalog with a missing pool must not load: a wolf of that
 * coat could not be assigned a breed.
 */
public final class BreedCatalogMalformedEntryTest {
    private static BreedCatalog.Breed parse(String line) throws Exception {
        Method parser = BreedCatalog.class.getDeclaredMethod("parseBreed", String.class, int.class);
        parser.setAccessible(true);
        try {
            return (BreedCatalog.Breed) parser.invoke(null, line, 2);
        } catch (InvocationTargetException exception) {
            throw unwrap(exception);
        }
    }

    private static BreedCatalog build(Map<String, BreedCatalog.Breed> breeds) throws Exception {
        Constructor<BreedCatalog> constructor = BreedCatalog.class.getDeclaredConstructor(Map.class);
        constructor.setAccessible(true);
        try {
            return constructor.newInstance(breeds);
        } catch (InvocationTargetException exception) {
            throw unwrap(exception);
        }
    }

    private static Exception unwrap(InvocationTargetException exception) {
        return exception.getCause() instanceof Exception cause ? cause : exception;
    }

    // Rule: README.md line 46 (a dash in a perk column represents an inactive slot with no perk defined yet).
    // Catches: the parser stores "-" as a perk, or drops the real Lv 1 perk next to it.
    @Test
    void aDashPerkColumnIsAnInactiveSlot() throws Exception {
        BreedCatalog.Breed breed = parse("test_dog\tTest Dog\tpale\ttest_quirk\ttest_perk\t-\t-");
        assertEquals(Map.of(PerkTier.COMPANION, "test_perk"), breed.perkIds());
    }

    // Rule: VANILLA_WOLF_SPEC.md (the coat table names Pale and Woods); the coats column lists a breed's coats.
    // Catches: only the first coat of the column is read.
    @Test
    void coatColumnReadsEveryCoatListed() throws Exception {
        BreedCatalog.Breed breed = parse("test_dog\tTest Dog\tpale,woods\tq\tp\t-\t-");
        assertEquals(Set.of(WolfCoat.PALE, WolfCoat.WOODS), breed.coats());
    }

    private static BreedCatalog.Breed breedOn(Set<WolfCoat> coats) {
        return new BreedCatalog.Breed("test_dog", "Test Dog", coats, "q", Map.of(PerkTier.COMPANION, "p"));
    }

    private static Map<String, BreedCatalog.Breed> catalogOf(BreedCatalog.Breed breed) {
        var breeds = new LinkedHashMap<String, BreedCatalog.Breed>();
        breeds.put(breed.id(), breed);
        return breeds;
    }

    // Rule: ADR 0007 (one breed pool per coat). One valid breed with the control's perks, omitting one coat at a time.
    // Catches: the pool check is removed, so a wolf of that coat fails later at roll time.
    @Test
    void aCatalogMissingAnyOneCoatPoolDoesNotLoad() {
        for (WolfCoat omitted : WolfCoat.values()) {
            Set<WolfCoat> coats = EnumSet.complementOf(EnumSet.of(omitted));
            assertThrows(RuntimeException.class, () -> build(catalogOf(breedOn(coats))), "Without " + omitted);
        }
    }

    // Rule: ADR 0007 (one breed pool per coat). The same breed on every coat loads and serves every coat.
    // Catches: the check above is too strict, for example it needs two breeds per coat.
    @Test
    void aCatalogCoveringEveryCoatLoads() throws Exception {
        BreedCatalog tiny = build(catalogOf(breedOn(EnumSet.allOf(WolfCoat.class))));
        for (WolfCoat coat : WolfCoat.values()) {
            assertEquals(1, tiny.poolFor(coat).size());
        }
    }
}
