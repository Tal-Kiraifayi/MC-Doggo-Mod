package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
 * Expected values come from README.md (a dash in a perk column is an inactive slot), docs/decisions/0007
 * (one breed pool per coat) and WolfCoat (only the nine vanilla coats exist). A catalog with a bad entry must
 * not load: a wrong fact in the shared catalog reaches every dog on both platforms.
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

    // Rule: README.md (a dash in a perk column is an inactive slot with no perk defined yet).
    // Catches: the parser stores "-" or "" as a perk, or drops the real Lv 1 perk next to it.
    @Test
    void dashAndBlankPerkColumnsAreInactiveSlots() throws Exception {
        BreedCatalog.Breed breed = parse("test_dog\tTest Dog\tpale\ttest_quirk\ttest_perk\t-\t");
        assertEquals(Map.of(PerkTier.COMPANION, "test_perk"), breed.perkIds());
    }

    // Rule: WolfCoat.fromVanillaId (a registry ID or its unqualified path); catalog columns are comma separated.
    // Catches: only the first coat is read, or a qualified ID is refused.
    @Test
    void coatColumnReadsEveryCoatQualifiedOrNot() throws Exception {
        BreedCatalog.Breed breed = parse("test_dog\tTest Dog\tpale,minecraft:woods\tq\tp\t-\t-");
        assertEquals(Set.of(WolfCoat.PALE, WolfCoat.WOODS), breed.coats());
    }

    // Rule: WolfCoat (nine vanilla coats only). An unknown coat is refused, not skipped.
    // Catches: the parser ignores a coat it does not know, so the breed silently misses a pool.
    @Test
    void anUnknownCoatIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> parse("test_dog\tTest Dog\tpale,plaid\tq\tp\t-\t-"));
        assertThrows(IllegalArgumentException.class, () -> parse("test_dog\tTest Dog\t\tq\tp\t-\t-"));
    }

    // Rule: known-issues R1 (a malformed breed catalog is a missing test). A row needs its seven columns.
    // Catches: a short or long row is read with missing or shifted columns.
    @Test
    void aRowWithTheWrongColumnCountIsRefused() {
        assertThrows(IllegalStateException.class, () -> parse("test_dog\tTest Dog\tpale\tq\tp\t-"));
        assertThrows(IllegalStateException.class, () -> parse("test_dog\tTest Dog\tpale\tq\tp\t-\t-\textra"));
        assertThrows(IllegalStateException.class, () -> parse(""));
    }

    // Rule: known-issues R1. A breed needs an ID, a name and a quirk; a quirk-less breed has no trait to assign.
    // Catches: a blank ID, name or quirk is accepted.
    @Test
    void aBlankIdNameOrQuirkIsRefused() {
        assertThrows(IllegalStateException.class, () -> parse("\tTest Dog\tpale\tq\tp\t-\t-"));
        assertThrows(IllegalStateException.class, () -> parse("test_dog\t\tpale\tq\tp\t-\t-"));
        assertThrows(IllegalStateException.class, () -> parse("test_dog\tTest Dog\tpale\t\tp\t-\t-"));
    }

    // Rule: ADR 0007 (one breed pool per coat): a catalog that leaves a coat without a breed does not load.
    // Catches: the pool check is removed, so a wolf of that coat fails later at roll time.
    @Test
    void aCatalogMissingACoatPoolDoesNotLoad() throws Exception {
        var breeds = new LinkedHashMap<String, BreedCatalog.Breed>();
        breeds.put("test_dog", new BreedCatalog.Breed("test_dog", "Test Dog", Set.of(WolfCoat.PALE), "q", Map.of()));
        assertThrows(IllegalStateException.class, () -> build(breeds));
    }

    // Rule: ADR 0007 (one breed pool per coat). The same constructor accepts a catalog that covers every coat.
    // Catches: the check above is too strict, for example it needs two breeds per coat.
    @Test
    void aCatalogCoveringEveryCoatLoads() throws Exception {
        var breeds = new LinkedHashMap<String, BreedCatalog.Breed>();
        breeds.put("test_dog", new BreedCatalog.Breed("test_dog", "Test Dog",
                EnumSet.allOf(WolfCoat.class), "q", Map.of(PerkTier.COMPANION, "p")));
        BreedCatalog tiny = build(breeds);
        for (WolfCoat coat : WolfCoat.values()) {
            assertEquals(1, tiny.poolFor(coat).size());
        }
        assertTrue(tiny.perkId(new DogProfile("test_dog", DogRole.COMPANION, "test_dog",
                Map.of(PerkTier.COMPANION, "test_dog")), PerkTier.COMPANION).isPresent());
    }
}
