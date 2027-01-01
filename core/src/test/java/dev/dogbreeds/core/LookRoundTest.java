package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import org.junit.jupiter.api.Test;

/** docs/design/companion-perks.md, section 5: a look every 10 ticks, and at most 100 dogs in one tick. */
public final class LookRoundTest {
    @Test
    void eachDogGetsALookEveryTenTicks() {
        for (int dogs : new int[] {1, 7, 10, 23, 1000}) {
            var round = roundOf(dogs);
            var looks = new HashMap<Integer, Integer>();
            for (int tick = 0; tick < 100; tick++) {
                round.next().forEach(dog -> looks.merge(dog, 1, Integer::sum));
            }
            assertEquals(dogs, looks.size(), dogs + " dogs");
            looks.forEach((dog, count) -> assertEquals(10, count, "dog " + dog + " of " + dogs));
        }
    }

    @Test
    void neverMoreThanAHundredDogsInOneTick() {
        var round = roundOf(5000);
        var looks = new HashMap<Integer, Integer>();
        for (int tick = 0; tick < 50; tick++) {
            var turn = round.next();
            assertEquals(100, turn.size());
            turn.forEach(dog -> looks.merge(dog, 1, Integer::sum));
        }
        assertEquals(5000, looks.size(), "nobody is left out");
    }

    @Test
    void aRemovedDogGetsNoLook() {
        var round = roundOf(10);
        round.remove(3);
        for (int tick = 0; tick < 50; tick++) {
            assertTrue(!round.next().contains(3));
        }
    }

    @Test
    void addingADogTwiceGivesItOneTurn() {
        var round = roundOf(1);
        round.add(0);
        int looks = 0;
        for (int tick = 0; tick < 100; tick++) {
            looks += round.next().size();
        }
        assertEquals(10, looks);
    }

    @Test
    void withoutDogsNobodyHasATurn() {
        assertEquals(List.of(), new LookRound<Integer>().next());
    }

    private static LookRound<Integer> roundOf(int dogs) {
        var round = new LookRound<Integer>();
        for (int dog = 0; dog < dogs; dog++) {
            round.add(dog);
        }
        return round;
    }
}
