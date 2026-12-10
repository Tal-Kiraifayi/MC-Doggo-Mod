package dev.dogbreeds.core;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The assigned state to persist on a dog. Perk slots store breed IDs even when the perk is undefined.
 */
public record DogProfile(
        String breedId,
        DogRole role,
        String quirkSourceBreedId,
        Map<PerkTier, String> perkSourceBreedIds,
        DogOrigin origin) {

    public static final String ALL_AMERICAN_DOG_ID = "all_american_dog";

    public DogProfile(String breedId, DogRole role, String quirkSourceBreedId,
                      Map<PerkTier, String> perkSourceBreedIds) {
        this(breedId, role, quirkSourceBreedId, perkSourceBreedIds, DogOrigin.UNKNOWN);
    }

    public DogProfile {
        Objects.requireNonNull(breedId, "breedId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(quirkSourceBreedId, "quirkSourceBreedId");
        Objects.requireNonNull(origin, "origin");
        perkSourceBreedIds = Map.copyOf(perkSourceBreedIds);

        if (!perkSourceBreedIds.keySet().equals(Set.copyOf(role.perkTiers()))) {
            throw new IllegalArgumentException("Perk slots must match the dog's role");
        }
        if (ALL_AMERICAN_DOG_ID.equals(quirkSourceBreedId)
                || perkSourceBreedIds.containsValue(ALL_AMERICAN_DOG_ID)) {
            throw new IllegalArgumentException("All American Dog cannot supply a trait");
        }
        if (!ALL_AMERICAN_DOG_ID.equals(breedId)
                && (!breedId.equals(quirkSourceBreedId)
                    || !perkSourceBreedIds.values().stream().allMatch(breedId::equals))) {
            throw new IllegalArgumentException("A normal breed supplies all of its own traits");
        }
    }

    public DogProfile withOrigin(DogOrigin origin) {
        return new DogProfile(breedId, role, quirkSourceBreedId, perkSourceBreedIds, origin);
    }

    public boolean isAllAmericanDog() {
        return ALL_AMERICAN_DOG_ID.equals(breedId);
    }
}
