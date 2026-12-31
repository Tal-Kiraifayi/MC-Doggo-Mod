package dev.dogbreeds.core;

import java.util.Optional;

/** Reads a saved profile that can be shown: the codec accepts it, and the catalog has every breed it names. */
final class KnownProfile {
    private KnownProfile() {}

    static Optional<DogProfile> read(String savedProfile) {
        if (savedProfile == null) {
            return Optional.empty();
        }
        try {
            var profile = DogProfileCodec.decode(savedProfile);
            BreedCatalog.standard().breedName(profile);
            DogTraits.names(profile);
            return Optional.of(profile);
        } catch (IllegalArgumentException unreadable) {
            return Optional.empty();
        }
    }
}
