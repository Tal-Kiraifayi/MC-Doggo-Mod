package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The one dispatch by trait ID: docs/dog-system.md, "Saved state and perk dispatch". */
public final class PerkHandlersTest {
    /** The planner has no perks of level 2 and 3 yet, so this catalog makes some up. */
    private static final BreedCatalog CATALOG = BreedCatalog.load(new StringReader("""
            breed_id\tname\tcoats\tquirk_id\tcompanion_perk_id\tservice_perk_id\tworking_perk_id
            first\tFirst\tpale,woods,ashen,black,chestnut,rusty,spotted,striped,snowy\tq1\tc1\ts1\tw1
            second\tSecond\tpale\tq2\tc2\ts2\t-
            """));

    @Test
    void aDogHasItsQuirkAndThePerkOfEachLevelItsRoleGrants() {
        assertEquals(List.of("q1", "c1"), idsOf("1|first|COMPANION|first|first"));
        assertEquals(List.of("q1", "c1", "s1"), idsOf("1|first|SERVICE|first|first|first"));
        assertEquals(List.of("q1", "c1", "s1", "w1"), idsOf("1|first|WORKING|first|first|first|first"));
        assertEquals(List.of("q2", "c1", "s2"), idsOf("1|all_american_dog|WORKING|second|first|second|second"));
    }

    @Test
    void onlyTheHandlersOfTheDogsTraitsAnswer() {
        var handlers = new PerkHandlers<>(Map.of("sonic_bark", "bark", "water_dog", "quirk", "water_breathing", "perk"));
        assertEquals(List.of("bark"), handlers.of(List.of("snow_floofer", "sonic_bark")));
        assertEquals(List.of("perk"), handlers.of(List.of("bring_it", "water_breathing")));
        assertEquals(List.of(), handlers.of(List.of()));
    }

    // A typing mistake in an ID would otherwise be a perk that silently does nothing.
    @Test
    void aHandlerForATraitThatNoBreedHasIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new PerkHandlers<>(Map.of("ankle_bitter", "typing mistake")));
    }

    private static List<String> idsOf(String saved) {
        return DogTraits.idsOf(CATALOG, DogProfileCodec.decode(saved));
    }
}
