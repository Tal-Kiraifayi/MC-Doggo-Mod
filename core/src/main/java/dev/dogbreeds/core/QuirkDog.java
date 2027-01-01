package dev.dogbreeds.core;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * What {@link DogQuirks} may ask about one dog and have it do. The platform reads the world only for what is asked. One
 * object stands for one loaded dog.
 */
public interface QuirkDog {
    /** The same after the dog was unloaded and loaded again. */
    UUID id();

    /** The dog of the game. Equal for the same one only: a second dog with this id, which the game refuses, is another. */
    Object animal();

    /** Removed, refused or in another world: this object is of no use any more. */
    boolean isGone();

    /** Tamed, and in a part of the world where the game moves animals now. If not, the dog may come back as it is. */
    boolean isAwake();

    /** Neither told to sit, fighting, angry, hurt, leashed, riding nor in love. */
    boolean isFree();

    Bite.Place place();

    /** Empty when the owner is away, dead, a spectator or in another world. */
    Optional<Owner> owner();

    /** The ticks of this world's clock. Empty where the sun doesn't move. */
    OptionalLong sunClock();

    /** Snow is at or under its paws, or falls on it. */
    boolean isInSnow();

    boolean isInWater();

    /** Falling snow is no rain. */
    boolean isInRain();

    boolean isOnGround();

    /** Within the last second: half of one on NeoForge, a whole one on Paper. Whoever hit it has pushed it too. */
    boolean wasJustHit();

    /** The game still moves it along a path. */
    boolean isWalking();

    /** At least every living chicken whose feet are this close to the dog's. */
    List<Prey> chickensAround(double blocks);

    /** From now until {@link #end}, the dog doesn't follow, stroll or look around by itself. It still obeys and fights. */
    void begin();

    /** The dog stops and is as before {@link #begin}: it sits only if it was told to. */
    void end();

    /** By the game's own search, as near as it gets. Empty when it finds none, and while the dog is in the air. */
    Optional<Way> wayTo(Bite.Place place);

    /** The one that {@link Way#walk} has it on now. Empty when the dog stands, or walks by itself. */
    Optional<Way> currentWay();

    Terrain terrainAt(Spot spot);

    /** Ends its walk, and every movement sideways. */
    void stop();

    /** Jumps off with this speed, in blocks per tick. */
    void leap(double x, double up, double z);

    void lookAt(Bite.Place place);

    /** Only as a pose: the dog counts as not told to sit, for the game and in the save. */
    void sit();

    void standUp();

    void play(Noise noise);

    /** As the game shakes a wet dog. It lasts two seconds. */
    void shake();

    void stopShaking();

    void dropSnowflakes();

    void showThreeHearts();

    /** @param isOnFoot awake, and neither riding, flying nor gliding */
    record Owner(UUID id, Bite.Place place, boolean isOnFoot, boolean isSprinting, boolean isInWater) {}

    interface Way {
        /** The dog's feet are in each, one after the other. The first is where it comes from, and the next is still to come. */
        List<Spot> spots();

        /** From now on, and on no other way. */
        void walk(double speed);
    }

    /** One block of the world. */
    record Spot(int x, int y, int z) {
        Spot above(int blocks) {
            return new Spot(x, y + blocks, z);
        }
    }

    /**
     * What a block is for a dog. DANGER comes first, then NO_STEP: both lists are in docs/design/quirks.md, section 1. A dog
     * keeps away from a DANGER, and may pass close by a NO_STEP, which matters only in it or on it. SOLID can be stood on.
     * THIN is solid too, but a dog falls past it: a ladder, a pane or a chain. FREE is the rest.
     */
    enum Terrain { FREE, SOLID, THIN, WATER, NO_STEP, DANGER }

    interface Prey {
        Bite.Place place();

        boolean isThere();

        /** No wall is between the dog's eyes and the chicken. */
        boolean isSeen();
    }

    enum Noise { BARK, PANT, WHINE, SNEEZE, SPLASH }
}
