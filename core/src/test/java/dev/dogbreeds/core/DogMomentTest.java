package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** docs/design/dog-tag-item.md, section 5. A day has 24000 ticks and the clock starts at 06:00 on day 0, as in the game. */
public final class DogMomentTest {
    private static final long DAY = 24_000;
    private static final String OVERWORLD = "minecraft:overworld";

    @Test
    void theClockStartsAtSixOnDayZero() {
        assertEquals("Day 0, 06:00, at 1, 2, 3", at(0, OVERWORLD));
        assertEquals("Day 12, 08:30, at 1, 2, 3", at(12 * DAY + 2_500, OVERWORLD));
    }

    // The game's day count goes up at 06:00, not at midnight.
    @Test
    void theDayChangesAtSixInTheMorning() {
        assertEquals("Day 4, 00:00, at 1, 2, 3", at(4 * DAY + 18_000, OVERWORLD));
        assertEquals("Day 4, 05:59, at 1, 2, 3", at(5 * DAY - 1, OVERWORLD));
        assertEquals("Day 5, 06:00, at 1, 2, 3", at(5 * DAY, OVERWORLD));
    }

    @Test
    void anotherDimensionIsNamed() {
        assertEquals("Day 0, 06:00, at 1, 2, 3 in the Nether", at(0, "minecraft:the_nether"));
        assertEquals("Day 0, 06:00, at 1, 2, 3 in the End", at(0, "minecraft:the_end"));
        assertEquals("Day 0, 06:00, at 1, 2, 3 in example:caves", at(0, "example:caves"));
    }

    @Test
    void theSavedTextKeepsEveryPart() {
        var moment = new DogMoment(290_500, 104, 64, -230, OVERWORLD);
        assertEquals("1|290500|104|64|-230|minecraft:overworld", moment.encode());
        assertEquals(Optional.of(moment), DogMoment.read(moment.encode()));
    }

    @Test
    void aMissingOrUnreadableMomentIsEmpty() {
        for (String saved : new String[] {null, "", "1|290500|104|64|-230", "2|290500|104|64|-230|minecraft:overworld",
                "1|noon|104|64|-230|minecraft:overworld", "1|290500|104|64|-230|"}) {
            assertEquals(Optional.empty(), DogMoment.read(saved), saved);
        }
    }

    private static String at(long clock, String dimension) {
        return new DogMoment(clock, 1, 2, 3, dimension).text();
    }
}
