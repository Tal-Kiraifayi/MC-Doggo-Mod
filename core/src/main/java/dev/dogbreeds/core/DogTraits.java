package dev.dogbreeds.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The names players see for the quirks and perks of breeds.tsv, as the breed planner and docs/dog-system.md write them. */
final class DogTraits {
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("agility_marathoner", "Agility Marathoner"),
            Map.entry("commander_at_arms", "Commander at Arms"),
            Map.entry("small_prey_hunter", "Small Prey Hunter"),
            Map.entry("snow_floofer", "Snow Floofer"),
            Map.entry("stage_5_clinger", "Stage 5 Clinger"),
            Map.entry("water_dog", "Water Dog"),
            Map.entry("bring_it", "Bring It"),
            Map.entry("sleeping_guardian", "Sleeping Guardian"),
            Map.entry("ankle_biter", "Ankle Biter"),
            Map.entry("sonic_bark", "Sonic Bark"),
            Map.entry("cuddle_buddy", "Cuddle Buddy"),
            Map.entry("water_breathing", "Water Dog"));

    private DogTraits() {}

    /** The quirk, then each perk that is defined, every name once. */
    static List<String> names(DogProfile dog) {
        var catalog = BreedCatalog.standard();
        var names = new ArrayList<String>();
        names.add(nameOf(catalog.quirkId(dog)));
        for (PerkTier tier : dog.role().perkTiers()) {
            catalog.perkId(dog, tier).map(DogTraits::nameOf).ifPresent(names::add);
        }
        return names.stream().distinct().toList();
    }

    static String nameOf(String traitId) {
        String name = NAMES.get(traitId);
        if (name == null) {
            throw new IllegalArgumentException("No name for trait " + traitId);
        }
        return name;
    }
}
