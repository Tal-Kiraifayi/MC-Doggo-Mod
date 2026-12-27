package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.random.RandomGenerator;

import org.junit.jupiter.api.Test;

/**
 * docs/dog-system.md, "Initialize a dog": "Both events use the same rolls" and "New tames and pups have their
 * respective origins".
 */
public final class DogInitializerOriginTest {
    private final DogInitializer initializer = new DogInitializer();

    // Rule: dog-system.md (a tame and a birth use the same rolls; the origin is the one difference).
    // Expected values: AAD roll 1, role roll 91 (Working), then source-list indices 1 to 4, which in breeds.tsv are
    // border_collie, shetland_sheepdog, australian_cattle_dog and australian_shepherd.
    // Catches: the origin changes the draws, or a separate roll path for births.
    @Test
    void tamesAndBirthsUseTheSameRollsAndKeepTheirOwnOrigin() {
        for (DogOrigin origin : List.of(DogOrigin.TAMED, DogOrigin.BORN)) {
            DogProfile dog = initializer.initialize("minecraft:pale", origin, true, false,
                    new Fixed(1, 91, 1, 2, 3, 4)).orElseThrow();
            assertEquals("all_american_dog", dog.breedId());
            assertEquals(DogRole.WORKING, dog.role());
            assertEquals("border_collie", dog.quirkSourceBreedId());
            assertEquals(Map.of(PerkTier.COMPANION, "shetland_sheepdog", PerkTier.SERVICE, "australian_cattle_dog",
                    PerkTier.WORKING, "australian_shepherd"), dog.perkSourceBreedIds());
            assertEquals(origin, dog.origin());
        }
    }

    private static final class Fixed implements RandomGenerator {
        private final Queue<Integer> values = new ArrayDeque<>();

        private Fixed(int... draws) {
            for (int draw : draws) {
                values.add(draw);
            }
        }

        @Override
        public int nextInt(int origin, int bound) {
            return values.remove();
        }

        @Override
        public long nextLong() {
            throw new AssertionError("Expected a bounded draw");
        }
    }
}
