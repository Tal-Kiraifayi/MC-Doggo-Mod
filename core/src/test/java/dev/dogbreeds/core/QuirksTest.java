package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.OptionalLong;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** Rows of the table in docs/design/quirks.md, section 2. */
public final class QuirksTest {
    private static final String COMMANDER = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final String HUNTER = "1|terrier|COMPANION|terrier|terrier";
    private static final String FLOOFER = "1|husky|COMPANION|husky|husky";

    private static final double RUN = 0.28;
    /** A dog gets its look once in this time. */
    private static final int A_LOOK = 20;
    private static final int LONG_ENOUGH = 600;

    private final DogQuirks quirks = new DogQuirks();
    private final FakeQuirkDog dog = new FakeQuirkDog();

    private void pass(int ticks) {
        pass(ticks, unused -> {});
    }

    private void pass(int ticks, Consumer<FakeQuirkDog> before) {
        for (int tick = 0; tick < ticks; tick++) {
            before.accept(dog);
            quirks.tick();
            dog.move();
        }
    }

    /** The dog keeps up, two blocks beside its owner. */
    private void ownerMoves(int ticks, double blocksPerTick) {
        pass(ticks, runner -> {
            var from = runner.ownerPlace;
            runner.ownerPlace = new Bite.Place(from.x(), from.y(), from.z() + blocksPerTick);
            runner.place = new Bite.Place(from.x() + 2, from.y(), from.z() + blocksPerTick);
        });
    }

    // "Sunset, you are standing still." "It walks up, sits straight, looks at you, one bark, and gets up after 5 seconds."
    @Test
    void atSunsetTheDogSitsBeforeItsOwnerAndBarksOnce() {
        dog.clock = OptionalLong.of(12_000);
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "sit", "BARK", "stand up", "end"), dog.seen);
        assertEquals(QuirkSteps.ONE_BLOCK_AWAY, dog.closestToOwner, 0.3);
    }

    // "Once per game day."
    @Test
    void theCommanderBarksOncePerGameDay() {
        dog.clock = OptionalLong.of(12_000);
        quirks.add(COMMANDER, dog);
        pass(2_000);
        assertEquals(1, times("BARK"));
        dog.clock = OptionalLong.of(36_000);
        pass(LONG_ENOUGH);
        assertEquals(2, times("BARK"));
    }

    @Test
    void theCommanderNeedsASunsetAndAnOwnerWhoStands() {
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH);
        dog.clock = OptionalLong.of(6_000);
        pass(LONG_ENOUGH);
        dog.clock = OptionalLong.of(13_000);
        pass(LONG_ENOUGH);
        dog.ownerIsOnFoot = false;
        dog.clock = OptionalLong.of(36_000);
        pass(LONG_ENOUGH);
        dog.ownerIsOnFoot = true;
        ownerMoves(300, RUN);
        assertEquals(List.of(), dog.seen);
    }

    // "A chicken within 6 blocks." "It freezes, creeps forward, pounces, lands one block short, and sneezes."
    @Test
    void theHunterLandsOneBlockShortAndSneezes() {
        dog.chickenAt(10.5);
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "leap", "SNEEZE", "end"), dog.seen);
        assertEquals(QuirkSteps.ONE_BLOCK_AWAY, dog.closestToChicken, 0.2);
    }

    // "Never touches another creature", also when the chicken is close already.
    @Test
    void theHunterJumpsOnTheSpotBesideAChicken() {
        dog.chickenAt(6.5);
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH);
        assertEquals(1, times("leap"));
        assertEquals(5, dog.place.x(), 0.001);
    }

    @Test
    void noHuntWithoutAChickenInSight() {
        dog.chickenAt(11.1);
        dog.chickenAt(9).isSeen = false;
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH);
        assertEquals(List.of(), dog.seen);
    }

    @Test
    void theHuntEndsWithTheChicken() {
        var chicken = dog.chickenAt(10);
        quirks.add(HUNTER, dog);
        pass(A_LOOK + 5);
        chicken.isThere = false;
        pass(A_LOOK);
        assertEquals(List.of("begin", "end"), dog.seen);
    }

    // "At most every 5 minutes."
    @Test
    void theHunterWaitsFiveMinutes() {
        dog.chickenAt(10);
        quirks.add(HUNTER, dog);
        pass(A_LOOK + 5_999);
        assertEquals(1, times("begin"));
        pass(A_LOOK);
        assertEquals(2, times("begin"));
    }

    // "It stands on snow, or snow falls on it, for 10 seconds." "The game's own shake, with snowflakes on top."
    @Test
    void theFlooferShakesAfterTenSecondsInSnow() {
        quirks.add(FLOOFER, dog);
        dog.isInSnow = true;
        pass(150);
        dog.isInSnow = false;
        pass(A_LOOK);
        dog.isInSnow = true;
        pass(200);
        assertEquals(List.of(), dog.seen);
        pass(100);
        assertEquals(List.of("begin", "shake"), dog.seen.subList(0, 2));
        assertEquals(8, times("snowflakes"), 1);
        assertEquals("end", dog.seen.getLast());
    }

    private long times(String deed) {
        return dog.seen.stream().filter(deed::equals).count();
    }
}
