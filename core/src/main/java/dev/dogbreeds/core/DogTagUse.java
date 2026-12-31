package dev.dogbreeds.core;

import java.util.Objects;
import java.util.UUID;

/** What happens when a player uses an item on something. The table is in docs/design/dog-tag-item.md, section 2. */
public enum DogTagUse {
    LEAVE_TO_GAME, NOT_OWNER, NO_BREED, ALREADY_WORN, PUT_ON;

    /** What the rules need to know of a living, tamed dog. The owner and the saved profile can be missing. */
    public record Dog(UUID owner, String savedProfile, boolean wearsTag) {}

    /** @param dog the dog the item is used on, or null when it is anything but a living, tamed dog */
    public static DogTagUse decide(boolean itemIsDogTag, Dog dog, UUID player) {
        Objects.requireNonNull(player, "player");
        if (!itemIsDogTag || dog == null) {
            return LEAVE_TO_GAME;
        }
        if (!player.equals(dog.owner())) {
            return NOT_OWNER;
        }
        if (KnownProfile.read(dog.savedProfile()).isEmpty()) {
            return NO_BREED;
        }
        return dog.wearsTag() ? ALREADY_WORN : PUT_ON;
    }
}
