package dev.dogbreeds.core;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/** What {@link LookPerks} may ask and do when it looks at one dog. The platform reads the world only for what is asked. */
public interface Look {
    Bite.Place dog();

    /** Where the living owner is. Empty when the owner is away, dead or in another world. */
    Optional<Bite.Place> owner();

    /** Of the dog's world, in ticks. */
    long gameTime();

    /** The game time of the dog's last Sonic Bark. Empty when none is saved or it can't be read. */
    OptionalLong lastBark();

    void saveBark(long gameTime);

    /** At least every living hostile mob whose feet are this close to the dog's. {@link PerkTargets} says which count. */
    List<Hostile> hostilesAround(double blocks);

    void playBark();

    /** Only asked while the owner is there. */
    List<Patient> dogAndOwner();

    interface Hostile {
        Bite.Place place();

        /** What {@link PerkTargets} asks, for this dog. */
        PerkTargets.Facts facts();

        /** As the game pushes a mob that is hit, and without damage. */
        void pushAwayFromDog(double strength);
    }

    interface Patient {
        /** 0 without Regeneration, 1 for Regeneration I. */
        int regenerationLevel();

        /** 0 without Regeneration, and the largest number when it never ends. */
        int regenerationTicksLeft();

        /** Gives Regeneration I. */
        void regenerate(int ticks);
    }
}
