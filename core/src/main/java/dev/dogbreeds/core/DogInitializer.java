package dev.dogbreeds.core;

import java.util.EnumMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * Shared assignment logic for tamed wolves, including pups and wolves first seen on load.
 */
public final class DogInitializer {
    private final BreedCatalog catalog = BreedCatalog.standard();

    /** Maps platform registry keys. Custom wolf variants have no breed pool. */
    public Optional<DogProfile> rollVanillaCoat(String registryId, RandomGenerator random) {
        for (WolfCoat coat : WolfCoat.values()) {
            if (coat.vanillaId().equals(registryId)) {
                return Optional.of(roll(coat, random));
            }
        }
        return Optional.empty();
    }

    public Optional<DogProfile> initialize(String registryId, DogOrigin origin, boolean tamed,
                                           boolean hasSavedProfile, RandomGenerator random) {
        if (!tamed || hasSavedProfile) {
            return Optional.empty();
        }
        return rollVanillaCoat(registryId, random).map(profile -> profile.withOrigin(origin));
    }

    public String assignmentMessage(DogProfile profile) {
        String breed = profile.isAllAmericanDog() ? "All American Dog" : catalog.breed(profile.breedId()).name();
        String message = "Dog breed %s (%s)".formatted(breed, profile.role().displayName());
        if (profile.origin() == DogOrigin.TAMED_BEFORE_DOGGO) {
            return message + " · Origin: " + profile.origin().displayName();
        }
        return message;
    }

    /**
     * Call with the wolf's current coat after the platform event succeeds. The caller is responsible
     * for checking for an existing saved profile and persisting the result once.
     */
    public DogProfile roll(WolfCoat coat, RandomGenerator random) {
        Objects.requireNonNull(coat, "coat");
        Objects.requireNonNull(random, "random");

        boolean allAmericanDog = RollThresholds.isAllAmericanDog(drawPercentile(random));
        DogRole role = DogRole.fromRoll(drawPercentile(random));
        List<BreedCatalog.Breed> candidates = allAmericanDog ? catalog.sourceBreeds() : catalog.poolFor(coat);

        String quirkSource = pickBreedId(candidates, random);
        String assignedBreed = allAmericanDog ? DogProfile.ALL_AMERICAN_DOG_ID : quirkSource;
        var perkSources = new EnumMap<PerkTier, String>(PerkTier.class);
        for (PerkTier tier : role.perkTiers()) {
            perkSources.put(tier, allAmericanDog ? pickBreedId(candidates, random) : assignedBreed);
        }
        return new DogProfile(assignedBreed, role, quirkSource, perkSources);
    }

    private static int drawPercentile(RandomGenerator random) {
        return random.nextInt(RollThresholds.MIN_ROLL, RollThresholds.rollBound());
    }

    private static String pickBreedId(List<BreedCatalog.Breed> candidates, RandomGenerator random) {
        int index = random.nextInt(1, candidates.size() + 1);
        return candidates.get(index - 1).id();
    }
}
