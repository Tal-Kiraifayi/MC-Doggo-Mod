package dev.dogbreeds.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/** Every sentence of the dog tag that a player sees. The NeoForge recipe file repeats the item's name and hint. */
public final class DogTagText {
    public static final String ITEM_NAME = "Dog Tag";
    public static final String ITEM_HINT = "Use it on your own dog";
    public static final String MEMORIAL_NAME = "Dog Tag Memorial";

    private static final String SEPARATOR = " \u00b7 ";
    private static final String UNKNOWN = "unknown";
    private static final String NO_NAME = "none";
    private static final String NOT_DESIGNED_YET = "Not discovered yet";

    /** Both platforms open the window this wide, in the game's own pixels. */
    public static final int WINDOW_WIDTH = 300;
    /** No glyph of the game takes more than 10 pixels, so “Owner: ” and this name stay on one line of the window. */
    private static final int NAME_LENGTH = 24;
    /**
     * What a name could use to look like another part of the text, in this order: every blank, control and format
     * character, letters and signs that look blank, the sign of the old colour codes, the colon and its look-alikes, and
     * the separator and its look-alikes.
     */
    private static final Pattern NOT_IN_NAMES = Pattern.compile("[\\p{Z}\\p{Cc}\\p{Cf}"
            + "\\u115f\\u1160\\u2800\\u3164\\uffa0"
            + "\\u00a7"
            + ":\\u02d0\\u02d1\\u02f8\\u0589\\u05c3\\u0703\\u0704\\u0903\\u0a83\\u1361\\u1365\\u16ec\\u1803\\u1809\\u205a"
            + "\\u2236\\u2237\\u2982\\ua4fd\\ua789\\ufe13\\ufe30\\ufe55\\uff1a"
            + "\\u00b7\\u0387\\u0701\\u0702\\u1427\\u16eb\\u2022\\u2024\\u2027\\u2219\\u22c5\\u25cf\\u25e6\\u26ab\\u2e31\\u2e33"
            + "\\u30fb\\u318d\\ua78f\\uff65\\x{10101}]+");

    private DogTagText() {}

    public static String refusal(DogTagUse use) {
        return switch (use) {
            case NOT_OWNER -> "Only this dog's owner can put a dog tag on it.";
            case NO_BREED -> "Doggo knows no breed for this dog, so it can't wear a dog tag.";
            case ALREADY_WORN -> "This dog already wears a dog tag.";
            case LEAVE_TO_GAME, PUT_ON, TAKE_OFF -> throw new IllegalArgumentException(use + " is no refusal");
        };
    }

    /** The one line above the hotbar. */
    public static String shortLine(DogTagFacts facts) {
        String name = cleaned(facts.dogName());
        String breed = KnownProfile.read(facts.savedProfile()).map(DogTagText::breed).orElse("Breed: " + UNKNOWN);
        String owner = "Owner: " + orElse(cleaned(facts.ownerName()), UNKNOWN);
        return String.join(SEPARATOR, name.isEmpty() ? List.of(breed, owner) : List.of(name, breed, owner));
    }

    /** The fields of the tag, one line each. */
    public static List<String> fields(DogTagFacts facts) {
        Optional<DogProfile> profile = KnownProfile.read(facts.savedProfile());
        var lines = new ArrayList<String>();
        lines.add("Name: " + orElse(cleaned(facts.dogName()), NO_NAME));
        lines.add("Owner: " + orElse(cleaned(facts.ownerName()), UNKNOWN));
        lines.add("Breed: " + profile.map(DogTagText::breed).orElse(UNKNOWN));
        lines.add("Role: " + profile.map(dog -> dog.role().displayName()).orElse(UNKNOWN));
        lines.add("Quirk: " + profile.map(DogTraits::quirk).orElse(UNKNOWN));
        lines.addAll(profile.map(DogTagText::perks).orElse(List.of("Perk: " + UNKNOWN)));
        lines.add(origin(profile, DogMoment.read(facts.savedOriginMoment())));
        return List.copyOf(lines);
    }

    /** The text of the memorial: the fields as they are now, and the death. */
    public static List<String> memorial(DogTagFacts facts, DogMoment death) {
        var lines = new ArrayList<>(fields(facts));
        lines.add("Died: " + death.text());
        return List.copyOf(lines);
    }

    private static String breed(DogProfile dog) {
        return BreedCatalog.standard().breedName(dog);
    }

    /** One line for each slot the role grants. */
    private static List<String> perks(DogProfile dog) {
        var lines = new ArrayList<String>();
        for (PerkTier tier : dog.role().perkTiers()) {
            lines.add("Perk Lv " + (lines.size() + 1) + ": " + DogTraits.perk(dog, tier).orElse(NOT_DESIGNED_YET));
        }
        return lines;
    }

    /**
     * “Tamed” is a place to find wolves. “Born” is where the parents were, perhaps somebody's home. So the word comes
     * from the saved origin only.
     */
    private static String origin(Optional<DogProfile> profile, Optional<DogMoment> moment) {
        String word = switch (profile.map(DogProfile::origin).orElse(DogOrigin.UNKNOWN)) {
            case BORN -> "Born: ";
            case TAMED -> "Tamed: ";
            case TAMED_BEFORE_DOGGO, UNKNOWN -> null;
        };
        return word == null || moment.isEmpty() ? "Born or tamed: " + UNKNOWN : word + moment.get().text();
    }

    private static String cleaned(String name) {
        if (name == null) {
            return "";
        }
        String plain = NOT_IN_NAMES.matcher(name).replaceAll(" ").strip();
        return plain.codePointCount(0, plain.length()) <= NAME_LENGTH ? plain
                : plain.substring(0, plain.offsetByCodePoints(0, NAME_LENGTH - 1)).strip() + "\u2026";
    }

    private static String orElse(String text, String other) {
        return text.isEmpty() ? other : text;
    }
}
