package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** The rules for all six quirks: docs/design/quirks.md, section 1. The hunter stands for all, as it starts at once. */
public final class DogQuirksTest {
    private static final String HUNTER = "1|terrier|COMPANION|terrier|terrier";
    private static final String FLOOFER = "1|husky|COMPANION|husky|husky";
    private static final int A_LOOK = 20;

    private final DogQuirks quirks = new DogQuirks();
    private final FakeQuirkDog dog = hunter();

    private static FakeQuirkDog hunter() {
        var hunter = new FakeQuirkDog();
        hunter.chickenAt(10);
        return hunter;
    }

    private void pass(int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            quirks.tick();
        }
    }

    // The column "How often" of the table, in ticks. The commander counts days instead.
    @Test
    void everyQuirkHasItsWait() {
        Map.of("agility_marathoner", 12_000, "commander_at_arms", 0, "small_prey_hunter", 6_000, "snow_floofer", 6_000,
                "stage_5_clinger", 12_000, "water_dog", 3_600).forEach((quirk, ticks) ->
                assertEquals(List.of((long) ticks), Quirks.ALL.of(List.of(quirk)).stream().map(Quirk::waitTicks).toList(),
                        quirk));
    }

    // "The dog is not fighting, hurt, leashed or riding." "A quirk never overrides an order."
    @Test
    void aDogThatIsNotFreeStartsNothing() {
        List<Consumer<FakeQuirkDog>> reasons = List.of(busy -> busy.isFree = false, busy -> busy.isInWater = true,
                busy -> busy.isOnGround = false, busy -> busy.isAwake = false, busy -> busy.ownerIsThere = false,
                busy -> busy.ownerPlace = new Bite.Place(-11.1, 64, 0));
        for (var reason : reasons) {
            var busy = hunter();
            reason.accept(busy);
            quirks.add(HUNTER, busy);
            pass(10 * A_LOOK);
            assertEquals(List.of(), busy.seen);
        }
    }

    @Test
    void whatComesInBetweenEndsTheQuirkAtOnce() {
        List<Consumer<FakeQuirkDog>> reasons = List.of(busy -> busy.isFree = false, busy -> busy.isAwake = false,
                busy -> busy.isGone = true, busy -> busy.ownerIsThere = false,
                busy -> busy.ownerPlace = new Bite.Place(-11.1, 64, 0));
        for (var reason : reasons) {
            var quirksOfThisDog = new DogQuirks();
            var busy = hunter();
            quirksOfThisDog.add(HUNTER, busy);
            for (int tick = 0; tick < A_LOOK; tick++) {
                quirksOfThisDog.tick();
            }
            assertEquals(List.of("begin"), busy.seen);
            reason.accept(busy);
            quirksOfThisDog.tick();
            assertEquals(List.of("begin", "end"), busy.seen);
        }
    }

    @Test
    void aShakeThatIsCutShortStops() {
        var floofer = new FakeQuirkDog();
        floofer.isInSnow = true;
        quirks.add(FLOOFER, floofer);
        pass(200 + A_LOOK);
        floofer.isFree = false;
        pass(1);
        assertEquals(List.of("begin", "shake", "stop shaking", "end"), floofer.seen);
    }

    // "If several dogs are due at once, only one starts, and the next waits 20 seconds."
    @Test
    void theNextDogOfAnOwnerWaitsTwentySeconds() {
        var second = hunter();
        quirks.add(HUNTER, dog);
        quirks.add(HUNTER, second);
        pass(A_LOOK + 390);
        assertEquals(1, starts(dog) + starts(second));
        pass(2 * A_LOOK);
        assertEquals(2, starts(dog) + starts(second));
    }

    @Test
    void dogsOfTwoOwnersDoNotWaitForEachOther() {
        var ofAnother = hunter();
        ofAnother.ownerId = new UUID(0, 2);
        quirks.add(HUNTER, dog);
        quirks.add(HUNTER, ofAnother);
        pass(A_LOOK);
        assertEquals(2, starts(dog) + starts(ofAnother));
    }

    private static long starts(FakeQuirkDog dog) {
        return dog.seen.stream().filter("begin"::equals).count();
    }

    @Test
    void aStoppingServerEndsEveryQuirk() {
        quirks.add(HUNTER, dog);
        pass(A_LOOK);
        quirks.stop();
        assertEquals(List.of("begin", "end"), dog.seen);
    }

    @Test
    void aDogIsAddedTwiceAndHuntsOnce() {
        quirks.add(HUNTER, dog);
        quirks.add(HUNTER, dog);
        pass(10 * A_LOOK);
        assertEquals(1, starts(dog));
    }

    // NeoForge tells of a dog before the game refuses it, because another one has its UUID.
    @Test
    void aDogThatTheGameRefusedTakesNothingFromTheOther() {
        var refused = hunter();
        refused.id = dog.id;
        refused.isGone = true;
        quirks.add(HUNTER, dog);
        quirks.add(HUNTER, refused);
        pass(A_LOOK);
        assertEquals(1, starts(dog));
        assertEquals(List.of(), refused.seen);
    }

    // A chunk that is about to unload can stay loaded, and nobody tells of its dogs again.
    @Test
    void aDogThatWasNotAwakeIsSkippedAndNotForgotten() {
        dog.isAwake = false;
        quirks.add(HUNTER, dog);
        pass(10 * A_LOOK);
        assertEquals(List.of(), dog.seen);
        dog.isAwake = true;
        pass(A_LOOK);
        assertEquals(1, starts(dog));
    }

    // The game makes a new animal of an unloaded dog when it comes back. Nobody may hold on to the old one.
    @Test
    void aDogThatIsGoneIsLetGo() {
        dog.isGone = true;
        quirks.add(HUNTER, dog);
        pass(A_LOOK);
        dog.isGone = false;
        pass(10 * A_LOOK);
        assertEquals(List.of(), dog.seen);
    }

    // It would wait five minutes for its next hunt, if it were remembered.
    @Test
    void onlyTheDogsThatCameLastAreRemembered() {
        assertEquals(0, huntsAfterTheReturnWhenOthersCame(DogQuirks.MOST_MEMORIES - 1));
        assertEquals(1, huntsAfterTheReturnWhenOthersCame(DogQuirks.MOST_MEMORIES));
    }

    private static long huntsAfterTheReturnWhenOthersCame(int others) {
        var quirksOfThisServer = new DogQuirks();
        var hunter = hunter();
        quirksOfThisServer.add(HUNTER, hunter);
        for (int tick = 0; tick < A_LOOK; tick++) {
            quirksOfThisServer.tick();
        }
        assertEquals(1, starts(hunter));
        hunter.isGone = true;
        for (int other = 0; other < others; other++) {
            var passing = new FakeQuirkDog();
            passing.isGone = true;
            quirksOfThisServer.add(HUNTER, passing);
        }
        for (int tick = 0; tick < 1_000; tick++) {
            quirksOfThisServer.tick();
        }
        var back = hunter();
        back.id = hunter.id;
        quirksOfThisServer.add(HUNTER, back);
        for (int tick = 0; tick < 2 * A_LOOK; tick++) {
            quirksOfThisServer.tick();
        }
        return starts(back);
    }

    @Test
    void withoutAUsableProfileThereIsNoQuirk() {
        quirks.add(null, dog);
        quirks.add("bad-format", dog);
        pass(10 * A_LOOK);
        assertEquals(List.of(), dog.seen);
    }

    // A dog behind a fence does not stand there for long.
    @Test
    void withoutAWayToItsOwnerTheDogGivesUp() {
        var stuck = new FakeQuirkDog();
        stuck.knowsAWay = false;
        stuck.clock = OptionalLong.of(12_000);
        quirks.add("1|mastiff|COMPANION|mastiff|mastiff", stuck);
        pass(8 * A_LOOK);
        assertEquals(List.of("begin", "end"), stuck.seen);
    }
}
