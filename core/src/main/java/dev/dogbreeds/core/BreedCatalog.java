package dev.dogbreeds.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class BreedCatalog {
    private static final String HEADER =
            "breed_id\tname\tcoats\tquirk_id\tcompanion_perk_id\tservice_perk_id\tworking_perk_id";
    private static final BreedCatalog STANDARD = loadStandard();

    private final Map<String, Breed> byId;
    private final List<Breed> sourceBreeds;
    private final Map<WolfCoat, List<Breed>> coatPools;

    private BreedCatalog(Map<String, Breed> breeds) {
        byId = Map.copyOf(breeds);
        sourceBreeds = List.copyOf(breeds.values());
        var pools = new EnumMap<WolfCoat, List<Breed>>(WolfCoat.class);
        for (WolfCoat coat : WolfCoat.values()) {
            List<Breed> pool = sourceBreeds.stream().filter(breed -> breed.coats().contains(coat)).toList();
            if (pool.isEmpty()) {
                throw new IllegalStateException("Missing breed pool for " + coat.vanillaId());
            }
            pools.put(coat, pool);
        }
        coatPools = Map.copyOf(pools);
    }

    public static BreedCatalog standard() {
        return STANDARD;
    }

    /** All eligible AAD trait sources, once per breed, in catalog order. */
    public List<Breed> sourceBreeds() {
        return sourceBreeds;
    }

    /** Normal breed choices for this coat, in catalog order. */
    public List<Breed> poolFor(WolfCoat coat) {
        return coatPools.get(Objects.requireNonNull(coat, "coat"));
    }

    public Breed breed(String id) {
        Breed breed = byId.get(id);
        if (breed == null) {
            throw new IllegalArgumentException("Unknown source breed: " + id);
        }
        return breed;
    }

    /** The breed as players read it. */
    public String breedName(DogProfile dog) {
        return dog.isAllAmericanDog() ? "All American Dog" : breed(dog.breedId()).name();
    }

    public String quirkId(DogProfile dog) {
        return breed(dog.quirkSourceBreedId()).quirkId();
    }

    /** Empty when the tier is absent from the role or the assigned source has no perk defined. */
    public Optional<String> perkId(DogProfile dog, PerkTier tier) {
        String sourceId = dog.perkSourceBreedIds().get(Objects.requireNonNull(tier, "tier"));
        return sourceId == null ? Optional.empty() : Optional.ofNullable(breed(sourceId).perkIds().get(tier));
    }

    private static BreedCatalog loadStandard() {
        InputStream resource = BreedCatalog.class.getResourceAsStream("breeds.tsv");
        if (resource == null) {
            throw new IllegalStateException("Missing built-in breeds.tsv");
        }
        return load(new InputStreamReader(resource, StandardCharsets.UTF_8));
    }

    /** Reads a catalog from tab-separated text. Package-private so tests can feed it a malformed file. */
    static BreedCatalog load(Reader source) {
        var breeds = new LinkedHashMap<String, Breed>();
        try (var reader = new BufferedReader(source)) {
            if (!HEADER.equals(reader.readLine())) {
                throw new IllegalStateException("Unexpected header in breeds.tsv");
            }
            int lineNumber = 1;
            for (String line; (line = reader.readLine()) != null; ) {
                lineNumber++;
                Breed breed = parseBreed(line, lineNumber);
                if (DogProfile.ALL_AMERICAN_DOG_ID.equals(breed.id()) || breeds.putIfAbsent(breed.id(), breed) != null) {
                    throw new IllegalStateException("Reserved or duplicate breed ID on line " + lineNumber);
                }
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read breeds.tsv", exception);
        }
        return new BreedCatalog(breeds);
    }

    private static Breed parseBreed(String line, int lineNumber) {
        String[] fields = line.split("\t", -1);
        if (fields.length != 7 || fields[0].isBlank() || fields[1].isBlank() || fields[3].isBlank()) {
            throw new IllegalStateException("Invalid breed entry on line " + lineNumber);
        }
        Set<WolfCoat> coats = Arrays.stream(fields[2].split(",", -1))
                .map(WolfCoat::fromVanillaId)
                .collect(Collectors.toUnmodifiableSet());
        var perks = new EnumMap<PerkTier, String>(PerkTier.class);
        PerkTier[] tiers = PerkTier.values();
        for (int index = 0; index < tiers.length; index++) {
            String perkId = fields[4 + index];
            if (!perkId.isBlank() && !perkId.equals("-")) {
                perks.put(tiers[index], perkId);
            }
        }
        return new Breed(fields[0], fields[1], coats, fields[3], perks);
    }

    public record Breed(String id, String name, Set<WolfCoat> coats, String quirkId, Map<PerkTier, String> perkIds) {
        public Breed {
            coats = Set.copyOf(coats);
            perkIds = Map.copyOf(perkIds);
        }
    }
}
