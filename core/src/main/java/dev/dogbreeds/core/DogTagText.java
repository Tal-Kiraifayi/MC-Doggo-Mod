package dev.dogbreeds.core;

/** Every sentence of the dog tag that a player sees. The NeoForge recipe file repeats the item's name and hint. */
public final class DogTagText {
    public static final String ITEM_NAME = "Dog Tag";
    public static final String ITEM_HINT = "Use it on your own dog";

    private static final String SEPARATOR = " \u00b7 ";
    private static final String UNKNOWN = "unknown";

    private DogTagText() {}

    public static String refusal(DogTagUse use) {
        return switch (use) {
            case NOT_OWNER -> "Only this dog's owner can put a dog tag on it.";
            case NO_BREED -> "Doggo knows no breed for this dog, so it can't wear a dog tag.";
            case ALREADY_WORN -> "This dog already wears a dog tag.";
            case LEAVE_TO_GAME, PUT_ON -> throw new IllegalArgumentException(use + " is no refusal");
        };
    }

    /** The dog's name, the owner's name and the saved profile can each be missing. */
    public static String line(DogTagLine line, String dogName, String ownerName, String savedProfile) {
        return switch (line) {
            case NAME_AND_OWNER -> nameAndOwner(dogName, ownerName);
            case BREED_AND_TRAITS -> KnownProfile.read(savedProfile).map(DogTagText::breedAndTraits)
                    .orElse("Breed: " + UNKNOWN);
        };
    }

    private static String nameAndOwner(String dogName, String ownerName) {
        String owner = "Owner: " + (isMissing(ownerName) ? UNKNOWN : ownerName);
        return isMissing(dogName) ? owner : dogName + SEPARATOR + owner;
    }

    private static String breedAndTraits(DogProfile dog) {
        return "%s (%s)".formatted(BreedCatalog.standard().breedName(dog), dog.role().displayName())
                + SEPARATOR + String.join(", ", DogTraits.names(dog));
    }

    private static boolean isMissing(String name) {
        return name == null || name.isBlank();
    }
}
