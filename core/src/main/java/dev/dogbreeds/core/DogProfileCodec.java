package dev.dogbreeds.core;

import java.util.EnumMap;
import java.util.StringJoiner;

/**
 * Shared saved representation for Paper and NeoForge. Trait slots follow the order of the role's tiers.
 */
public final class DogProfileCodec {
    private static final String LEGACY_VERSION = "1";
    private static final String ORIGIN_VERSION = "2";

    private DogProfileCodec() {}

    public static String encode(DogProfile profile) {
        boolean hasOrigin = profile.origin() != DogOrigin.UNKNOWN;
        var fields = new StringJoiner("|")
                .add(hasOrigin ? ORIGIN_VERSION : LEGACY_VERSION)
                .add(profile.breedId())
                .add(profile.role().name())
                .add(profile.quirkSourceBreedId());
        for (PerkTier tier : profile.role().perkTiers()) {
            fields.add(profile.perkSourceBreedIds().get(tier));
        }
        if (hasOrigin) {
            fields.add(profile.origin().name());
        }
        return fields.toString();
    }

    public static DogProfile decode(String encoded) {
        String[] fields = encoded.split("\\|", -1);
        boolean hasOrigin = ORIGIN_VERSION.equals(fields[0]);
        if (fields.length < 4 || (!hasOrigin && !LEGACY_VERSION.equals(fields[0]))) {
            throw new IllegalArgumentException("Unknown dog profile format");
        }
        DogRole role = DogRole.valueOf(fields[2]);
        if (fields.length != 4 + role.perkTiers().size() + (hasOrigin ? 1 : 0)) {
            throw new IllegalArgumentException("Dog profile slots do not match its role");
        }

        var perkSources = new EnumMap<PerkTier, String>(PerkTier.class);
        int index = 4;
        for (PerkTier tier : role.perkTiers()) {
            perkSources.put(tier, fields[index++]);
        }
        DogOrigin origin = hasOrigin ? DogOrigin.valueOf(fields[index]) : DogOrigin.UNKNOWN;
        return new DogProfile(fields[1], role, fields[3], perkSources, origin);
    }
}
