package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The file loader for a malformed breeds.tsv (known-issues R1, issue #19), fed through the package-private
 * {@code BreedCatalog.load(Reader)}. Rules: README.md (column layout), ADR 0007 (one pool per coat),
 * DogProfile.ALL_AMERICAN_DOG_ID is reserved. Every bad file must fail to load with a message, never load partly.
 */
public final class BreedCatalogLoaderTest {
    private static final String HEADER =
            "breed_id\tname\tcoats\tquirk_id\tcompanion_perk_id\tservice_perk_id\tworking_perk_id";
    private static final String ALL_COATS = Stream.of(WolfCoat.values()).map(coat -> coat.vanillaId())
            .collect(Collectors.joining(","));

    private static String file(String... lines) {
        return HEADER + "\n" + String.join("\n", lines) + "\n";
    }

    private static String load(String text) {
        return assertThrows(RuntimeException.class, () -> BreedCatalog.load(new StringReader(text))).getMessage();
    }

    // Catches: the seam changes what a well-formed file loads to.
    @Test
    void aWellFormedFileLoads() {
        BreedCatalog catalog = BreedCatalog.load(new StringReader(file("a\tA\t" + ALL_COATS + "\tq\tp\t-\t-")));
        assertEquals(1, catalog.sourceBreeds().size());
    }

    @Test
    void aMissingColumnNamesItsLine() {
        assertTrue(load(file("a\tA\t" + ALL_COATS + "\tq\tp\t-")).contains("line 2"));
    }

    @Test
    void anUnknownCoatDoesNotLoad() {
        assertTrue(load(file("a\tA\tpurple\tq\tp\t-\t-")).contains("purple"));
    }

    @Test
    void aDoubledBreedIdDoesNotLoad() {
        String row = "a\tA\t" + ALL_COATS + "\tq\tp\t-\t-";
        assertTrue(load(file(row, row)).contains("line 3"));
    }

    @Test
    void anEmptyFileDoesNotLoad() {
        assertTrue(load("").contains("header"));
    }

    @Test
    void aFileWithOnlyTheHeaderHasNoCoatPoolsAndDoesNotLoad() {
        assertTrue(load(HEADER + "\n").contains("Missing breed pool"));
    }

    // The rule is in the loader's own statement: the id DogProfile.ALL_AMERICAN_DOG_ID is reserved, so a row that
    // uses it must not load, and the message names its line. Only one row has that id, so it is not a duplicate.
    // Catches: a file that defines the reserved id as an ordinary source breed.
    @Test
    void theReservedAllAmericanDogIdDoesNotLoad() {
        String good = "a\tA\t" + ALL_COATS + "\tq\tp\t-\t-";
        String reserved = DogProfile.ALL_AMERICAN_DOG_ID + "\tAll American Dog\t" + ALL_COATS + "\tq\tp\t-\t-";
        String message = load(file(good, reserved));
        assertTrue(message.contains("Reserved"), message);
        assertTrue(message.contains("line 3"), message);
    }

    // breeds.tsv has no numeric column; the nearest "no number" case is a line count that must stay right
    // when a bad row follows good ones.
    @Test
    void theLineNumberInTheMessageCountsFromTheHeader() {
        String good = "a\tA\t" + ALL_COATS + "\tq\tp\t-\t-";
        assertTrue(load(file(good, "b\tB\t" + ALL_COATS + "\t\tp\t-\t-")).contains("line 3"));
    }
}
