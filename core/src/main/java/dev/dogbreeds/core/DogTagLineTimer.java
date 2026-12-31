package dev.dogbreeds.core;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Says when the line of a dog tag is due, so that it is sent no more than it has to be and never covers another Doggo
 * message above the hotbar.
 * <p>
 * Not thread-safe. Each platform calls it from its server thread only.
 */
public final class DogTagLineTimer {
    /** The platforms look this often at what each player looks at. */
    public static final int LOOK_INTERVAL_TICKS = 10;
    public static final double LOOK_DISTANCE_BLOCKS = 5;

    /** The game shows a message above the hotbar for 60 ticks and fades it out over the last 20. */
    private static final int MESSAGE_TICKS = 60;
    private static final int LINE_TICKS = 40;

    private final Map<UUID, Shown> lastShown = new HashMap<>();

    /** Call this when the player looks at a dog with a tag. True means that the line is sent now. */
    public boolean isDue(UUID player, UUID dog, long tick) {
        Shown last = lastShown.get(player);
        if (last != null && tick < last.until() && (last.isMessage() || last.dog().equals(dog))) {
            return false;
        }
        lastShown.put(player, new Shown(dog, tick + LINE_TICKS));
        return true;
    }

    /** Call this for every other Doggo message above the player's hotbar. */
    public void messageSent(UUID player, long tick) {
        lastShown.put(player, new Shown(null, tick + MESSAGE_TICKS));
    }

    /** Call this when the player leaves. */
    public void forget(UUID player) {
        lastShown.remove(player);
    }

    /** The line of this dog's tag, or another message, which has no dog. */
    private record Shown(UUID dog, long until) {
        private boolean isMessage() {
            return dog == null;
        }
    }
}
