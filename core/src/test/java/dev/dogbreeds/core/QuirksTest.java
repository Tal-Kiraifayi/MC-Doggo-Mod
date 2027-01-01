package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dogbreeds.core.QuirkDog.Spot;
import dev.dogbreeds.core.QuirkDog.Terrain;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

/** The six rows of the table in docs/design/quirks.md, section 2. */
public final class QuirksTest {
    private static final String MARATHONER = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final String COMMANDER = "1|mastiff|COMPANION|mastiff|mastiff";
    private static final String HUNTER = "1|terrier|COMPANION|terrier|terrier";
    private static final String FLOOFER = "1|husky|COMPANION|husky|husky";
    private static final String CLINGER = "1|dalmatian|COMPANION|dalmatian|dalmatian";
    private static final String SPLASH_ZONE = "1|poodle|COMPANION|poodle|poodle";

    private static final double RUN = 0.28;
    /** A dog gets its look once in this time. */
    private static final int A_LOOK = 20;
    private static final int LONG_ENOUGH = 600;
    private static final int AFTER_A_LONG_RUN = 900;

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

    private void ownerSprints(int ticks) {
        dog.ownerSprints = true;
        ownerMoves(ticks, RUN);
        dog.ownerSprints = false;
    }

    // "You ran 200 blocks with the dog, then stand still for 5 seconds." "Two quick laps around you, 3 blocks out, a small
    // hop, happy panting."
    @Test
    void afterALongRunTheDogRunsTwoLapsAndHops() {
        quirks.add(MARATHONER, dog);
        ownerSprints(AFTER_A_LONG_RUN);
        pass(90);
        assertEquals(List.of(), dog.seen);
        dog.turnedAroundOwner = 0;
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "PANT", "PANT", "leap", "PANT", "end"), dog.seen);
        assertEquals(720, Math.toDegrees(dog.turnedAroundOwner), 60);
        assertTrue(dog.closestToOwner > 1.6, "closest: " + dog.closestToOwner);
    }

    @Test
    void aShortRunAWalkAndAFlightEarnNoLaps() {
        quirks.add(MARATHONER, dog);
        ownerSprints(600);
        pass(LONG_ENOUGH);
        ownerMoves(AFTER_A_LONG_RUN, RUN);
        pass(LONG_ENOUGH);
        dog.ownerSprints = true;
        ownerMoves(AFTER_A_LONG_RUN, 1.5);
        pass(LONG_ENOUGH);
        assertEquals(List.of(), dog.seen);
    }

    @Test
    void aRestEndsTheRun() {
        quirks.add(MARATHONER, dog);
        ownerSprints(500);
        pass(200);
        ownerSprints(500);
        pass(LONG_ENOUGH);
        assertEquals(List.of(), dog.seen);
    }

    // Nobody has seen whether its owner rested meanwhile.
    @Test
    void theRunEndsWhenTheDogLosesSightOfItsOwner() {
        List<Consumer<FakeQuirkDog>> reasons = List.of(lost -> lost.ownerIsThere = false, lost -> lost.isAwake = false);
        quirks.add(MARATHONER, dog);
        for (var reason : reasons) {
            ownerSprints(AFTER_A_LONG_RUN);
            reason.accept(dog);
            pass(200);
            dog.ownerIsThere = true;
            dog.isAwake = true;
            pass(LONG_ENOUGH);
            assertEquals(List.of(), dog.seen);
        }
    }

    // However short it was: the dog's chunk stops and goes on, or the dog is unloaded and comes back as a new animal.
    @Test
    void theRunEndsWhenTheDogIsUnloadedForAMoment() {
        quirks.add(MARATHONER, dog);
        ownerSprints(AFTER_A_LONG_RUN);
        dog.isAwake = false;
        pass(2 * A_LOOK);
        dog.isAwake = true;
        pass(LONG_ENOUGH);
        assertEquals(List.of(), dog.seen);

        ownerSprints(AFTER_A_LONG_RUN);
        dog.isGone = true;
        pass(2 * A_LOOK);
        var again = new FakeQuirkDog();
        again.id = dog.id;
        again.ownerPlace = dog.ownerPlace;
        again.place = dog.place;
        quirks.add(MARATHONER, again);
        pass(LONG_ENOUGH);
        assertEquals(List.of(), again.seen);
    }

    @Test
    void aDogThatTheGameRefusedDoesNotEndTheRunOfTheOther() {
        quirks.add(MARATHONER, dog);
        ownerSprints(AFTER_A_LONG_RUN);
        var refused = new FakeQuirkDog();
        refused.id = dog.id;
        refused.isGone = true;
        quirks.add(MARATHONER, refused);
        pass(LONG_ENOUGH);
        assertEquals(1, times("leap"));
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

    // The owner stands beside a campfire.
    @Test
    void theCommanderStaysWhereItsWayIsNotSafe() {
        dog.clock = OptionalLong.of(12_000);
        dog.terrain.put(new Spot(1, 64, 1), Terrain.DANGER);
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "end"), dog.seen);
        assertEquals(5, dog.place.x(), 0.001);
    }

    // A trapdoor opens on its way, and it has asked about all of that already.
    @Test
    void theDogStopsBeforeANewDanger() {
        var trapdoor = new Spot(2, 63, 0);
        dog.clock = OptionalLong.of(12_000);
        dog.place = new Bite.Place(8, 64, 0);
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH, walker -> {
            if (walker.isWalking()) {
                walker.terrain.put(trapdoor, Terrain.DANGER);
            }
        });
        assertEquals(List.of("begin", "end"), dog.seen);
        assertTrue(dog.place.x() > 4 && dog.place.x() < 8, "stopped at " + dog.place.x());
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

    // "Stood still for 5 seconds": the time in a boat or a bed doesn't count.
    @Test
    void theOwnersRestStartsWhenTheyAreOnFoot() {
        dog.clock = OptionalLong.of(12_000);
        dog.ownerIsOnFoot = false;
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH);
        dog.ownerIsOnFoot = true;
        pass((int) QuirkMemory.REST_TICKS - 40);
        assertEquals(List.of(), dog.seen);
        pass(LONG_ENOUGH);
        assertEquals(1, times("BARK"));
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

    // "The first “no” ends it at once": a dog in the air comes down where it is. It would have landed at 6.1.
    @Test
    void aPounceThatIsCutShortCarriesNoFurther() {
        cutThePounceShort();
        assertEquals(5.1, dog.place.x(), 0.05);
    }

    @Test
    void aPushThatCutsAPounceShortStays() {
        dog.wasJustHit = true;
        cutThePounceShort();
        assertEquals(6.1, dog.place.x(), 0.15);
    }

    private void cutThePounceShort() {
        dog.chickenAt(7.9);
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH, pouncer -> pouncer.isFree &= pouncer.isOnGround);
        assertEquals(List.of("begin", "leap", "end"), dog.seen);
    }

    // A chicken behind lava, a hole, a ladder or a wall. The dog stands at 5, and would land at 6.1.
    @Test
    void theHunterJumpsOnTheSpotWhereItCannotLand() {
        var inTheWay = Map.of(new Spot(6, 63, 0), List.of(Terrain.DANGER, Terrain.WATER, Terrain.NO_STEP, Terrain.FREE,
                        Terrain.THIN),
                new Spot(6, 64, 0), List.of(Terrain.DANGER, Terrain.WATER, Terrain.NO_STEP, Terrain.SOLID,
                        Terrain.THIN),
                new Spot(7, 64, 1), List.of(Terrain.DANGER),
                new Spot(6, 66, 0), List.of(Terrain.DANGER));
        inTheWay.forEach((spot, kinds) -> kinds.forEach(kind -> {
            var quirksOfThisDog = new DogQuirks();
            var hunter = new FakeQuirkDog();
            hunter.chickenAt(7.9);
            hunter.terrain.put(spot, kind);
            quirksOfThisDog.add(HUNTER, hunter);
            for (int tick = 0; tick < LONG_ENOUGH; tick++) {
                quirksOfThisDog.tick();
                hunter.move();
            }
            assertEquals(List.of("begin", "leap", "SNEEZE", "end"), hunter.seen, kind + " at " + spot);
            assertEquals(5, hunter.place.x(), 0.001, kind + " at " + spot);
        }));
    }

    // It may pass close by a pressure plate, so it lands beside one: at 6.1.
    @Test
    void theHunterLandsBesideAPressurePlate() {
        dog.chickenAt(7.9);
        dog.terrain.put(new Spot(6, 64, 1), Terrain.NO_STEP);
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH);
        assertEquals(1, times("leap"));
        assertEquals(6.1, dog.place.x(), 0.15);
    }

    @Test
    void theHunterGivesUpWhenItComesNoCloser() {
        dog.chickenAt(10);
        dog.knowsAWay = false;
        quirks.add(HUNTER, dog);
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "end"), dog.seen);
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

    // Its owner is too far away, or the dog has something else to do: it can't start, and feels its paws all the same.
    @Test
    void theFlooferNoticesInBetweenThatItLeftTheSnow() {
        List<Consumer<FakeQuirkDog>> reasons = List.of(busy -> busy.ownerPlace = new Bite.Place(-12, 64, 0),
                busy -> busy.isFree = false);
        quirks.add(FLOOFER, dog);
        for (var reason : reasons) {
            dog.isInSnow = true;
            pass(180);
            reason.accept(dog);
            dog.isInSnow = false;
            pass(2 * A_LOOK);
            dog.ownerPlace = FakeQuirkDog.OWNER_STANDS;
            dog.isFree = true;
            dog.isInSnow = true;
            pass(180);
            assertEquals(List.of(), dog.seen);
            dog.isInSnow = false;
            pass(A_LOOK);
        }
    }

    // "You were away for 5 minutes or more and come back." "Whining, one circle around you, three hearts, then it sits one
    // block away."
    @Test
    void theClingerWelcomesItsOwnerAfterFiveMinutes() {
        quirks.add(CLINGER, dog);
        pass(A_LOOK);
        dog.ownerIsThere = false;
        pass(6_000);
        dog.ownerIsThere = true;
        dog.turnedAroundOwner = 0;
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "WHINE", "WHINE", "hearts", "sit", "stand up", "end"), dog.seen);
        assertEquals(360, Math.toDegrees(dog.turnedAroundOwner), 40);
        assertTrue(dog.closestToOwner > 1.5, "closest: " + dog.closestToOwner);
        pass(12_000);
        assertEquals(1, times("hearts"));
    }

    // A portal on the circle: the dog turns no further, and welcomes its owner all the same.
    @Test
    void theCircleEndsBeforeAPortal() {
        quirks.add(CLINGER, dog);
        pass(A_LOOK);
        dog.ownerIsThere = false;
        pass(6_000);
        dog.ownerIsThere = true;
        dog.terrain.put(new Spot(-3, 64, 0), Terrain.DANGER);
        dog.turnedAroundOwner = 0;
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "WHINE", "WHINE", "hearts", "sit", "stand up", "end"), dog.seen);
        assertEquals(90, Math.toDegrees(dog.turnedAroundOwner), 45);
        var portal = new Bite.Place(-2.5, 64, 0.5);
        assertTrue(dog.been.stream().allMatch(place -> place.distanceTo(portal) > 1.5));
    }

    @Test
    void theClingerDoesNotMissAnOwnerWhoWasAwayForLess() {
        quirks.add(CLINGER, dog);
        pass(A_LOOK);
        dog.ownerPlace = new Bite.Place(30, 64, 0);
        pass(5_900);
        dog.ownerPlace = FakeQuirkDog.OWNER_STANDS;
        pass(LONG_ENOUGH);
        assertEquals(List.of(), dog.seen);
    }

    // The usual case: nobody is near, so the dog is unloaded.
    @Test
    void theClingerRemembersWhileItIsUnloaded() {
        quirks.add(CLINGER, dog);
        pass(A_LOOK);
        dog.isGone = true;
        pass(6_000);
        var again = new FakeQuirkDog();
        again.id = dog.id;
        quirks.add(CLINGER, again);
        pass(2 * A_LOOK);
        assertEquals(List.of(), dog.seen);
        assertEquals("begin", again.seen.getFirst());
    }

    // "It leaves the water and you are within 16 blocks." "It holds its shake, trots up to you, and shakes there."
    @Test
    void aWetDogWalksToItsOwnerAndStopsThere() {
        leaveTheWater();
        assertEquals(List.of("begin"), dog.seen);
        assertTrue(dog.isWalking());
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "SPLASH", "end"), dog.seen);
        assertFalse(dog.isWalking());
        assertEquals(QuirkSteps.ONE_BLOCK_AWAY, dog.closestToOwner, 0.3);
    }

    // The play test of 2027-01-01: the game gave up the way out of the water, and the dog stayed 4 blocks from its owner.
    @Test
    void aWetDogArrivesAlsoWhenTheGameGivesUpItsWayOutOfTheWater() {
        quirks.add(SPLASH_ZONE, dog);
        swim();
        dog.walkTo(FakeQuirkDog.OWNER_STANDS, 1);
        dog.ticksToWalk = 5;
        pass(LONG_ENOUGH);
        assertEquals(List.of("begin", "SPLASH", "end"), dog.seen);
        assertEquals(QuirkSteps.ONE_BLOCK_AWAY, dog.closestToOwner, 0.3);
    }

    // The same for a dog that was on its way to its owner when another quirk starts.
    @Test
    void aQuirkDoesNotGoOnWithAnOldWalk() {
        dog.clock = OptionalLong.of(12_000);
        dog.walkTo(FakeQuirkDog.OWNER_STANDS, 0.01);
        quirks.add(COMMANDER, dog);
        pass(LONG_ENOUGH, walking -> {
            if (walking.seen.isEmpty()) {
                walking.ticksToWalk = 5;
            }
        });
        assertEquals(1, times("sit"));
    }

    // "Otherwise the normal shake."
    @Test
    void theGameShakesADogThatCannotHoldIt() {
        List<Consumer<FakeQuirkDog>> reasons = List.of(wet -> wet.stop(), wet -> wet.isInRain = true,
                wet -> wet.ownerIsInWater = true, wet -> wet.ownerPlace = new Bite.Place(-12, 64, 0));
        quirks.add(SPLASH_ZONE, dog);
        for (var reason : reasons) {
            dog.isInRain = false;
            dog.ownerIsInWater = false;
            dog.ownerPlace = FakeQuirkDog.OWNER_STANDS;
            dog.place = new Bite.Place(5, 64, 0);
            swim();
            reason.accept(dog);
            pass(LONG_ENOUGH);
            assertEquals(List.of(), dog.seen);
        }
    }

    private void leaveTheWater() {
        quirks.add(SPLASH_ZONE, dog);
        swim();
        pass(1);
    }

    private void swim() {
        dog.isInWater = true;
        pass(2 * A_LOOK);
        dog.isInWater = false;
        dog.walkTo(new Bite.Place(4, 64, 0), 1);
    }

    private long times(String deed) {
        return dog.seen.stream().filter(deed::equals).count();
    }
}
