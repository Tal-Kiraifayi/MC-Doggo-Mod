package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dogbreeds.core.QuirkDog.Spot;
import dev.dogbreeds.core.QuirkDog.Terrain;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The rules for a safe way: docs/design/quirks.md, section 1. The dog walks from 5 to 1. */
public final class SafeGroundTest {
    private static final Bite.Place THERE = new Bite.Place(1, 64, 0);

    private static boolean walksPast(Terrain kind, Spot spot) {
        var dog = new FakeQuirkDog();
        dog.terrain.put(spot, kind);
        boolean walks = SafeGround.walkTo(dog, THERE, 1);
        assertEquals(walks, dog.isWalking());
        return walks;
    }

    // "It keeps one block away from every danger", at its feet, under it and at its head.
    @Test
    void aWayLeavesABlockOfRoomToEveryDanger() {
        for (int y = 63; y <= 65; y++) {
            for (int z = -1; z <= 1; z++) {
                assertFalse(walksPast(Terrain.DANGER, new Spot(3, y, z)), y + ", " + z);
            }
            assertTrue(walksPast(Terrain.DANGER, new Spot(3, y, 2)));
            assertTrue(walksPast(Terrain.DANGER, new Spot(3, y, -2)));
        }
        assertTrue(walksPast(Terrain.DANGER, new Spot(3, 62, 0)));
        assertTrue(walksPast(Terrain.DANGER, new Spot(3, 66, 0)));
    }

    // "It doesn't go into water", and may walk along it.
    @Test
    void aWayLeadsPastWaterAndNotThroughIt() {
        assertFalse(walksPast(Terrain.WATER, new Spot(3, 64, 0)));
        assertFalse(walksPast(Terrain.WATER, new Spot(3, 63, 0)));
        assertTrue(walksPast(Terrain.WATER, new Spot(3, 63, 1)));
    }

    // "Under each step is a floor": no hole, and no ladder or chain that a dog falls past. An open door is thin too.
    @Test
    void aWayHasAFloorUnderEachStep() {
        assertFalse(walksPast(Terrain.FREE, new Spot(3, 63, 0)));
        assertFalse(walksPast(Terrain.THIN, new Spot(3, 63, 0)));
        assertTrue(walksPast(Terrain.THIN, new Spot(3, 64, 0)));
        assertTrue(walksPast(Terrain.FREE, new Spot(3, 63, 1)));
    }

    // "It doesn't step on them, and may pass close by": a pressure plate at its feet, ice as the floor.
    @Test
    void aWayLeadsPastAPressurePlateAndNotOverIt() {
        assertFalse(walksPast(Terrain.NO_STEP, new Spot(3, 64, 0)));
        assertFalse(walksPast(Terrain.NO_STEP, new Spot(3, 63, 0)));
        assertTrue(walksPast(Terrain.NO_STEP, new Spot(3, 64, 1)));
        assertTrue(walksPast(Terrain.NO_STEP, new Spot(3, 63, -1)));
        assertTrue(walksPast(Terrain.NO_STEP, new Spot(3, 65, 1)));
    }

    // A dog beside lava, or at the shore, may leave.
    @Test
    void whereTheDogStandsDoesNotCount() {
        assertTrue(walksPast(Terrain.DANGER, new Spot(6, 63, 0)));
        assertTrue(walksPast(Terrain.WATER, new Spot(5, 63, 0)));
    }

    // "Nor down more than three blocks."
    @Test
    void aWayDropsThreeBlocksAtMost() {
        assertTrue(walksDown(3));
        assertFalse(walksDown(4));
    }

    private static boolean walksDown(int blocks) {
        var dog = new FakeQuirkDog();
        dog.onlyWay = List.of(new Spot(5, 64, 0), new Spot(4, 64, 0), new Spot(3, 64 - blocks, 0));
        return SafeGround.walkTo(dog, THERE, 1);
    }

    // The search finds nothing while the dog is in the air, on a stair for instance.
    @Test
    void withoutANewWayTheDogKeepsTheOneItHas() {
        var dog = new FakeQuirkDog();
        dog.walkTo(THERE, 1);
        dog.knowsAWay = false;
        assertTrue(SafeGround.walkTo(dog, THERE, 1));
        assertTrue(dog.isWalking());
    }
}
