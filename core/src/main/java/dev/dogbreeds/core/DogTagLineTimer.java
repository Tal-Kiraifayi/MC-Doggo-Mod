package dev.dogbreeds.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Says which line of a dog tag a player gets next, so that a line is sent no more than it has to be and never covers
 * another Doggo message above the hotbar.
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

    /** Call this when the player looks at a dog with a tag. A line that is returned counts as sent. */
    public Optional<DogTagLine> next(UUID player, UUID dog, long tick) {
        Shown last = lastShown.get(player);
        if (last != null && tick < last.until() && (last.isMessage() || last.isOf(dog))) {
            return Optional.empty();
        }
        boolean stillLooking = last != null && last.isOf(dog) && tick <= last.until() + LOOK_INTERVAL_TICKS;
        DogTagLine line = stillLooking ? last.line().other() : DogTagLine.NAME_AND_OWNER;
        lastShown.put(player, new Shown(dog, line, tick + LINE_TICKS));
        return Optional.of(line);
    }

    /** Call this for every other Doggo message above the player's hotbar. */
    public void messageSent(UUID player, long tick) {
        lastShown.put(player, new Shown(null, null, tick + MESSAGE_TICKS));
    }

    /** Call this when the player joins: the next world of a single-player game counts its ticks from the start. */
    public void forget(UUID player) {
        lastShown.remove(player);
    }

    /** A line of this dog's tag, or another message, which has neither dog nor line. */
    private record Shown(UUID dog, DogTagLine line, long until) {
        private boolean isMessage() {
            return dog == null;
        }

        private boolean isOf(UUID other) {
            return other.equals(dog);
        }
    }
}
