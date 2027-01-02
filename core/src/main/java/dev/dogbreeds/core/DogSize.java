package dev.dogbreeds.core;

/**
 * How big a dog is drawn and sized because of its perks: docs/design/companion-perks.md, section 3. The rule is here; each
 * platform only applies the answer, as one transient modifier on the game's scale of the dog.
 */
public final class DogSize {
    private static final double AS_IN_THE_GAME = 1;
    private static final double GROWN_ANKLE_BITER = 0.75;

    private DogSize() {}

    /**
     * @param savedProfile may be missing or unreadable: then the dog is as big as in the game
     * @param grown false for a puppy, which stays as it is
     * @return the share of the game's size; 1 means no modifier
     */
    public static double factor(String savedProfile, boolean grown) {
        return grown && DogTraits.has(savedProfile, "ankle_biter") ? GROWN_ANKLE_BITER : AS_IN_THE_GAME;
    }
}
