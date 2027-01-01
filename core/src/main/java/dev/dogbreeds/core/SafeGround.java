package dev.dogbreeds.core;

import static dev.dogbreeds.core.QuirkDog.Terrain.DANGER;
import static dev.dogbreeds.core.QuirkDog.Terrain.FREE;
import static dev.dogbreeds.core.QuirkDog.Terrain.NO_STEP;
import static dev.dogbreeds.core.QuirkDog.Terrain.SOLID;
import static dev.dogbreeds.core.QuirkDog.Terrain.WATER;

import dev.dogbreeds.core.QuirkDog.Spot;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Where a dog may go during a quirk: docs/design/quirks.md, section 1. The game's own search for a way leads through
 * portals and over open trapdoors, and past fire when every other way is longer. A dog in a quirk leaves a block of room
 * to them instead, or stays.
 */
final class SafeGround {
    private static final int DEEPEST_DROP = 3;
    private static final double PIECE_OF_A_LEAP = 0.25;
    /** A running dog takes more than two ticks for one. */
    private static final int STEPS_AHEAD = 2;

    private SafeGround() {}

    /** False when the way isn't safe: then the dog stays. When the game finds no way, the dog goes on as it did. */
    static boolean walkTo(QuirkDog dog, Bite.Place place, double speed) {
        var way = dog.wayTo(place);
        if (way.isPresent() && !allowsWay(dog, way.get().spots())) {
            dog.stop();
            return false;
        }
        way.ifPresent(safe -> safe.walk(speed));
        return true;
    }

    /** A block may have changed since the dog set off: a trapdoor opens, or a fire starts. */
    static void stopBeforeNewDanger(QuirkDog dog) {
        dog.currentWay().map(QuirkDog.Way::spots)
                .filter(way -> !allowsWay(dog, way.subList(0, Math.min(STEPS_AHEAD + 1, way.size()))))
                .ifPresent(unsafe -> dog.stop());
    }

    /** The first spot is where the dog comes from. It doesn't count, as a dog may always get away from a danger. */
    private static boolean allowsWay(QuirkDog dog, List<Spot> way) {
        return IntStream.range(1, way.size()).allMatch(next -> allowsStep(dog, way.get(next - 1), way.get(next)));
    }

    private static boolean allowsStep(QuirkDog dog, Spot from, Spot to) {
        var stepsInto = dog.terrainAt(to);
        return from.y() - to.y() <= DEEPEST_DROP && stepsInto != WATER && stepsInto != NO_STEP
                && dog.terrainAt(to.above(-1)) == SOLID
                && isAwayFromDanger(dog, to, Math.max(from.y(), to.y()));
    }

    /** Asks for every block below the dog, from here to there. */
    static boolean allowsLeap(QuirkDog dog, Bite.Place to) {
        var from = dog.place();
        int pieces = Math.max(1, (int) Math.ceil(QuirkSteps.across(from, to) / PIECE_OF_A_LEAP));
        return IntStream.rangeClosed(0, pieces).mapToObj(piece -> spotBetween(from, to, (double) piece / pieces)).distinct()
                .allMatch(spot -> isGoodToLandOn(dog, spot));
    }

    private static Spot spotBetween(Bite.Place from, Bite.Place to, double share) {
        // As the game counts it: a dog on a slab or a path stands in the block above.
        return new Spot((int) Math.floor(from.x() + (to.x() - from.x()) * share), (int) Math.floor(from.y() + 0.5),
                (int) Math.floor(from.z() + (to.z() - from.z()) * share));
    }

    /** At the top of its leap, the dog's head is a little more than two blocks above the floor. */
    private static boolean isGoodToLandOn(QuirkDog dog, Spot spot) {
        return dog.terrainAt(spot) == FREE && dog.terrainAt(spot.above(1)) == FREE && dog.terrainAt(spot.above(-1)) == SOLID
                && isAwayFromDanger(dog, spot, spot.y() + 1);
    }

    /** Neither here nor in a block around, from the floor to the head of a dog that comes from this height. */
    private static boolean isAwayFromDanger(QuirkDog dog, Spot spot, int comesFrom) {
        for (int x = spot.x() - 1; x <= spot.x() + 1; x++) {
            for (int z = spot.z() - 1; z <= spot.z() + 1; z++) {
                for (int y = spot.y() - 1; y <= comesFrom + 1; y++) {
                    if (dog.terrainAt(new Spot(x, y, z)) == DANGER) {
                        return false;
                    }
                }
            }
        }
        return true;
    }
}
