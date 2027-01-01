package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.Arrays;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

/** The rules of docs/dog-system.md for the perk Water Dog, with the readings of docs/design/companion-perks.md. */
public final class BreathPerksTest {
    private static final String WATER_DOG = "1|poodle|COMPANION|poodle|poodle";
    private static final int MOST_AIR = 300;

    // "When the dog and owner are both submerged, mirror the owner's remaining air."
    @Test
    void theDogHasTheAirOfItsOwner() {
        for (int air : new int[] {1, 150, MOST_AIR}) {
            assertEquals(OptionalInt.of(air), airLeft(WATER_DOG, OptionalInt.of(air)));
        }
    }

    @Test
    void theDogHoldsNoMoreAirThanItCan() {
        assertEquals(OptionalInt.of(MOST_AIR), airLeft(WATER_DOG, OptionalInt.of(MOST_AIR + 1)));
    }

    // Design, section 4: without the owner's air the dog runs out and drowns by its own count.
    @Test
    void theGameDecidesWhenTheOwnerHasNoAir() {
        assertEquals(OptionalInt.empty(), airLeft(WATER_DOG, OptionalInt.of(0)));
        assertEquals(OptionalInt.empty(), airLeft(WATER_DOG, OptionalInt.of(-20)));
    }

    // "Resume the dog's normal air rules when either surfaces or the owner is unavailable."
    @Test
    void theGameDecidesWithoutAnOwnerUnderWater() {
        assertEquals(OptionalInt.empty(), airLeft(WATER_DOG, OptionalInt.empty()));
    }

    // The quirk of the same name is another trait. The All American Dog here has that quirk and not the perk.
    @Test
    void otherDogsBreatheAsInTheGameAndNobodyLooksForTheirOwner() {
        for (String saved : Arrays.asList(null, "", "1|husky|COMPANION|husky|husky", QUIRK_ONLY)) {
            assertEquals(OptionalInt.empty(), BreathPerks.airLeft(saved, MOST_AIR, () -> fail("asked for the owner")),
                    "saved " + saved);
        }
    }

    private static final String QUIRK_ONLY = "1|all_american_dog|COMPANION|poodle|husky";

    private static OptionalInt airLeft(String saved, OptionalInt ownersAir) {
        return BreathPerks.airLeft(saved, MOST_AIR, () -> ownersAir);
    }
}
