package dev.dogbreeds.core;

import java.util.Locale;
import java.util.Optional;

/**
 * When and where a dog was born or tamed, or died.
 *
 * @param clock the ticks of the Overworld's clock, which a command can set and a night slept through moves on
 * @param dimension the dimension's id, such as minecraft:overworld
 */
public record DogMoment(long clock, int x, int y, int z, String dimension) {
    private static final String VERSION = "1";
    private static final int FIELDS = 6;

    private static final int TICKS_PER_DAY = 24_000;
    private static final int TICKS_PER_HOUR = 1_000;
    /** The clock's zero is the morning of day 0. */
    private static final int FIRST_HOUR = 6;

    /** The text to save beside the profile. */
    public String encode() {
        return String.join("|", VERSION, Long.toString(clock), Integer.toString(x), Integer.toString(y),
                Integer.toString(z), dimension);
    }

    static Optional<DogMoment> read(String saved) {
        String[] fields = saved == null ? new String[0] : saved.split("\\|", -1);
        if (fields.length != FIELDS || !VERSION.equals(fields[0]) || fields[FIELDS - 1].isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(new DogMoment(Long.parseLong(fields[1]), Integer.parseInt(fields[2]),
                    Integer.parseInt(fields[3]), Integer.parseInt(fields[4]), fields[5]));
        } catch (NumberFormatException unreadable) {
            return Optional.empty();
        }
    }

    /** For players, with the day as the game's debug screen counts it. */
    String text() {
        int tickOfDay = Math.floorMod(clock, TICKS_PER_DAY);
        int hour = (tickOfDay / TICKS_PER_HOUR + FIRST_HOUR) % 24;
        int minute = tickOfDay % TICKS_PER_HOUR * 60 / TICKS_PER_HOUR;
        return String.format(Locale.ROOT, "Day %d, %02d:%02d, at %d, %d, %d%s",
                Math.floorDiv(clock, TICKS_PER_DAY), hour, minute, x, y, z, inDimension());
    }

    private String inDimension() {
        return switch (dimension) {
            case "minecraft:overworld" -> "";
            case "minecraft:the_nether" -> " in the Nether";
            case "minecraft:the_end" -> " in the End";
            default -> " in " + dimension;
        };
    }
}
