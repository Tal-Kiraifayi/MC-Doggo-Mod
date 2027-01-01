package dev.dogbreeds.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The names players see for the quirks and perks of breeds.tsv, as the breed planner and docs/dog-system.md write them. */
final class DogTraits {
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("agility_marathoner", "Agility Marathoner"),
            Map.entry("commander_at_arms", "Commander at Arms"),
            Map.entry("small_prey_hunter", "Small Prey Hunter"),
            Map.entry("snow_floofer", "Snow Floofer"),
            Map.entry("stage_5_clinger", "Stage 5 Clinger"),
            Map.entry("water_dog", "Splash Zone"),
            Map.entry("bring_it", "Bring It"),
            Map.entry("sleeping_guardian", "Sleeping Guardian"),
            Map.entry("ankle_biter", "Ankle Biter"),
            Map.entry("sonic_bark", "Sonic Bark"),
            Map.entry("cuddle_buddy", "Cuddle Buddy"),
            Map.entry("water_breathing", "Water Dog"));

    private DogTraits() {}

    /** From the dog's own breed, or from the breed an All American Dog drew it from. */
    static String quirk(DogProfile dog) {
        return nameOf(BreedCatalog.standard().quirkId(dog));
    }

    /** From the same breeds. Empty when that breed's perk for the tier is not designed yet. */
    static Optional<String> perk(DogProfile dog, PerkTier tier) {
        return BreedCatalog.standard().perkId(dog, tier).map(DogTraits::nameOf);
    }

    /** The quirk, then the perk of each level that the role grants and a breed defines. */
    static List<String> idsOf(DogProfile dog) {
        return idsOf(BreedCatalog.standard(), dog);
    }

    static List<String> idsOf(BreedCatalog catalog, DogProfile dog) {
        var perks = dog.role().perkTiers().stream().flatMap(tier -> catalog.perkId(dog, tier).stream());
        return Stream.concat(Stream.of(catalog.quirkId(dog)), perks).toList();
    }

    /** Whether the dog has this quirk or perk. A missing or unreadable profile has none. */
    static boolean has(String savedProfile, String traitId) {
        return KnownProfile.read(savedProfile).filter(dog -> idsOf(dog).contains(traitId)).isPresent();
    }

    static String nameOf(String traitId) {
        String name = NAMES.get(traitId);
        if (name == null) {
            throw new IllegalArgumentException("No name for trait " + traitId);
        }
        return name;
    }
}
