package dev.dogbreeds.core;

import java.util.List;

/**
 * What the perk rules may ask about one bite of a tamed dog, at the moment of the bite. The platform reads the world only
 * for what is asked.
 */
public interface Bite {
    /** The game itself marks the bitten one as an enemy. Players, pets and farm animals never are. */
    boolean targetIsHostile();

    /** In blocks, as it is now: smaller for a baby. */
    double targetHeight();

    /** Where the feet of the bitten one are. */
    Place target();

    /** Both blocks of the bed in which the dog's owner sleeps in this world. Empty when the owner is awake or away. */
    List<BedBlock> bedOfSleepingOwner();

    record Place(double x, double y, double z) {
        double distanceTo(Place other) {
            return Math.hypot(Math.hypot(x - other.x, y - other.y), z - other.z);
        }
    }

    record BedBlock(int x, int y, int z) {
        /** To the nearest point of this block. */
        double distanceTo(Place place) {
            return Math.hypot(Math.hypot(gap(x, place.x()), gap(y, place.y())), gap(z, place.z()));
        }

        private static double gap(int start, double value) {
            return Math.max(0, Math.max(start - value, value - (start + 1)));
        }
    }
}
