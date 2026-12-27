package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * docs/dog-system.md, "Initialize a dog": "Both events use the same rolls" and "New tames and pups have their
 * respective origins". Same seed for both runs, so any difference comes from the origin alone.
 */
public final class DogInitializerOriginTest {
    private final DogInitializer initializer = new DogInitializer();

    // Rule: dog-system.md (a tame and a birth use the same rolls; the origin is the one difference).
    // Catches: the origin changes the draws, or a platform-specific roll path for births.
    @Test
    void tamesAndBirthsUseTheSameRollsAndKeepTheirOwnOrigin() {
        for (WolfCoat coat : WolfCoat.values()) {
            for (long seed = 0; seed < 200; seed++) {
                DogProfile tamed = initializer.initialize(coat.vanillaId(), DogOrigin.TAMED, true, false, new Random(seed))
                        .orElseThrow();
                DogProfile born = initializer.initialize(coat.vanillaId(), DogOrigin.BORN, true, false, new Random(seed))
                        .orElseThrow();
                assertEquals(DogOrigin.TAMED, tamed.origin());
                assertEquals(DogOrigin.BORN, born.origin());
                assertEquals(tamed.withOrigin(DogOrigin.BORN), born);
            }
        }
    }
}
