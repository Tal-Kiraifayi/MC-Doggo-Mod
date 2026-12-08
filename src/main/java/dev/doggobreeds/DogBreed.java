package dev.doggobreeds;

import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;

public enum DogBreed {
    HUSKY("husky", 1.00),
    GOLDEN_RETRIEVER("golden_retriever", 1.05),
    GERMAN_SHEPHERD("german_shepherd", 1.10, EntityAttributes.GENERIC_ARMOR, 3),
    SAMOYED("samoyed", 1.00, EntityAttributes.GENERIC_MOVEMENT_EFFICIENCY, 0.65),
    BERNESE_MOUNTAIN_DOG("bernese_mountain_dog", 1.19, EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.45),
    NEWFOUNDLAND("newfoundland", 1.25, EntityAttributes.GENERIC_WATER_MOVEMENT_EFFICIENCY, 0.75),
    DALMATIAN("dalmatian", 1.00, EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.045),
    MALAMUTE("malamute", 1.14, EntityAttributes.GENERIC_STEP_HEIGHT, 0.45),
    MALINOIS("malinois", 1.02, EntityAttributes.GENERIC_ATTACK_DAMAGE, 2),
    MASTIFF("mastiff", 1.30, EntityAttributes.GENERIC_MAX_HEALTH, 8),
    POMERANIAN("pomeranian", 0.58),
    CHIHUAHUA("chihuahua", 0.50, EntityAttributes.GENERIC_SAFE_FALL_DISTANCE, 2),
    TERRIER("terrier", 0.68, EntityAttributes.GENERIC_ATTACK_KNOCKBACK, 0.75);

    private static final DogBreed[] BREEDS = values();
    private final String id;
    private final double scale;
    private final RegistryEntry<EntityAttribute> attribute;
    private final double bonus;
    private final Identifier texture;

    DogBreed(String id, double scale) {
        this(id, scale, null, 0);
    }

    DogBreed(String id, double scale, RegistryEntry<EntityAttribute> attribute, double bonus) {
        this.id = id;
        this.scale = scale;
        this.attribute = attribute;
        this.bonus = bonus;
        texture = Identifier.of("doggo_breeds", "textures/entity/dog/" + id + ".png");
    }

    public String id() { return id; }
    public double scale() { return scale; }
    public RegistryEntry<EntityAttribute> attribute() { return attribute; }
    public double bonus() { return bonus; }
    public Identifier texture() { return texture; }
    public Text displayName() { return Text.translatable("breed.doggo_breeds." + id); }
    public Text quirkDescription() { return Text.translatable("quirk.doggo_breeds." + id); }

    public static DogBreed fromId(String id) {
        for (DogBreed breed : BREEDS) {
            if (breed.id.equals(id)) {
                return breed;
            }
        }
        return null;
    }

    public static DogBreed random(Random random) {
        return BREEDS[random.nextInt(BREEDS.length)];
    }

    public static DogBreed fromExistingDog(int identityHash) {
        return BREEDS[Math.floorMod(identityHash, BREEDS.length)];
    }

    public static DogBreed inherit(DogBreed first, DogBreed second, Random random) {
        if (first == null || second == null) {
            return first == null ? second : first;
        }
        return random.nextBoolean() ? first : second;
    }
}
