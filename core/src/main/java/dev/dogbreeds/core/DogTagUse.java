package dev.dogbreeds.core;

import java.util.Objects;
import java.util.UUID;

/** What happens when a player uses an item on something. The table is in docs/design/dog-tag-item.md, section 2. */
public enum DogTagUse {
    LEAVE_TO_GAME, NOT_OWNER, NO_BREED, ALREADY_WORN, PUT_ON, TAKE_OFF;

    public enum Held { DOG_TAG, SHEARS, OTHER }

    /**
     * What the rules need to know of a living, tamed dog. The owner and the saved profile can be missing.
     *
     * @param hasLeadOrArmor the game's own use of shears on this dog comes first
     */
    public record Dog(UUID owner, String savedProfile, boolean wearsTag, boolean hasLeadOrArmor) {}

    /** @param dog the dog the item is used on, or null when it is anything but a living, tamed dog */
    public static DogTagUse decide(Held held, boolean sneaking, Dog dog, UUID player) {
        Objects.requireNonNull(player, "player");
        if (dog == null) {
            return LEAVE_TO_GAME;
        }
        boolean isOwner = player.equals(dog.owner());
        return switch (held) {
            case OTHER -> LEAVE_TO_GAME;
            case SHEARS -> isOwner && dog.wearsTag() && !sneaking && !dog.hasLeadOrArmor() ? TAKE_OFF : LEAVE_TO_GAME;
            case DOG_TAG -> putOn(isOwner, dog);
        };
    }

    private static DogTagUse putOn(boolean isOwner, Dog dog) {
        if (!isOwner) {
            return NOT_OWNER;
        }
        if (KnownProfile.read(dog.savedProfile()).isEmpty()) {
            return NO_BREED;
        }
        return dog.wearsTag() ? ALREADY_WORN : PUT_ON;
    }

    /**
     * Whether the key that swaps the hands opens the window of the tagged dog a player looks at. With both hands empty
     * that key does nothing in the game.
     */
    public static boolean swapOpensWindow(boolean sneaking, boolean bothHandsEmpty) {
        return sneaking && bothHandsEmpty;
    }
}
