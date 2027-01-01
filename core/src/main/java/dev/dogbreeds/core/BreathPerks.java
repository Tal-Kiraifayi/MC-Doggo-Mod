package dev.dogbreeds.core;

import java.util.OptionalInt;
import java.util.function.Supplier;

/** The perk Water Dog: docs/design/companion-perks.md, section 4. */
public final class BreathPerks {
    /** Players see the quirk with the ID water_dog as Splash Zone. */
    static final String TRAIT = "water_breathing";

    private BreathPerks() {}

    /**
     * For a dog that is under water and would use up air now.
     *
     * @param savedProfile may be missing or unreadable: then the dog breathes as in the game
     * @param ownersAir the air the owner has left. Empty when the owner is not under water in the same world
     * @return the air the dog has left then. Empty: the game's own rule, by which a dog can drown
     */
    public static OptionalInt airLeft(String savedProfile, int mostAirOfDog, Supplier<OptionalInt> ownersAir) {
        if (!DogTraits.has(savedProfile, TRAIT)) {
            return OptionalInt.empty();
        }
        var shared = ownersAir.get();
        return shared.isPresent() && shared.getAsInt() > 0
                ? OptionalInt.of(Math.min(shared.getAsInt(), mostAirOfDog)) : OptionalInt.empty();
    }
}
