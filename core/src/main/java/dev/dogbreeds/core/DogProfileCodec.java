package dev.dogbreeds.core;

import java.util.EnumMap;
import java.util.StringJoiner;

/**
 * Shared saved representation for the three platforms. Trait slots follow the order of the role's tiers.
 */
public final class DogProfileCodec {
    private static final String VERSION = "1";

    private DogProfileCodec() {}

    public static String encode(DogProfile profile) {
        var fields = new StringJoiner("|")
                .add(VERSION)
                .add(profile.breedId())
                .add(profile.role().name())
                .add(profile.quirkSourceBreedId());
        for (PerkTier tier : profile.role().perkTiers()) {
            fields.add(profile.perkSourceBreedIds().get(tier));
        }
        return fields.toString();
    }

    public static DogProfile decode(String encoded) {
        String[] fields = encoded.split("\\|", -1);
        if (fields.length < 4 || !VERSION.equals(fields[0])) {
            throw new IllegalArgumentException("Unknown dog profile format");
        }
        DogRole role = DogRole.valueOf(fields[2]);
        if (fields.length != 4 + role.perkTiers().size()) {
            throw new IllegalArgumentException("Dog profile slots do not match its role");
        }

        var perkSources = new EnumMap<PerkTier, String>(PerkTier.class);
        int index = 4;
        for (PerkTier tier : role.perkTiers()) {
            perkSources.put(tier, fields[index++]);
        }
        return new DogProfile(fields[1], role, fields[3], perkSources);
    }
}
