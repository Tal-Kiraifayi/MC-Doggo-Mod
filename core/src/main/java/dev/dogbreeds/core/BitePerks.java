package dev.dogbreeds.core;

import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** The perks that make a dog's own bite stronger: docs/design/companion-perks.md, section 3. */
public final class BitePerks {
    private static final double AS_IN_THE_GAME = 1;

    private static final double ANKLE_BITER_FACTOR = 3;
    private static final double ANKLE_BITER_MAX_HEIGHT = 1;

    private static final double GUARDIAN_FACTOR = 2;
    private static final double GUARDIAN_BED_DISTANCE = 2;

    private static final PerkHandlers<ToDoubleFunction<Bite>> HANDLERS = new PerkHandlers<>(Map.of(
            "ankle_biter", BitePerks::ankleBiter,
            "sleeping_guardian", BitePerks::sleepingGuardian));

    private BitePerks() {}

    /** @param savedProfile may be missing or unreadable: then the dog bites as in the game */
    public static double damageFactor(String savedProfile, Bite bite) {
        if (!bite.targetIsHostile()) {
            return AS_IN_THE_GAME;
        }
        return KnownProfile.read(savedProfile).map(DogTraits::idsOf).map(traits -> factorOf(traits, bite))
                .orElse(AS_IN_THE_GAME);
    }

    /** Of two perks on one bite the larger factor counts. They don't multiply each other. */
    static double factorOf(List<String> traitIds, Bite bite) {
        return HANDLERS.of(traitIds).stream().mapToDouble(perk -> perk.applyAsDouble(bite)).max().orElse(AS_IN_THE_GAME);
    }

    private static double ankleBiter(Bite bite) {
        return bite.targetHeight() <= ANKLE_BITER_MAX_HEIGHT ? ANKLE_BITER_FACTOR : AS_IN_THE_GAME;
    }

    private static double sleepingGuardian(Bite bite) {
        boolean nearTheBed = bite.bedOfSleepingOwner().stream()
                .anyMatch(block -> block.distanceTo(bite.target()) <= GUARDIAN_BED_DISTANCE);
        return nearTheBed ? GUARDIAN_FACTOR : AS_IN_THE_GAME;
    }
}
