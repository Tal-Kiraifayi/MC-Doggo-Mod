package doggofixture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Wolf;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * First start: saves one tamed wolf with an unusable profile and one with a usable profile, then stops.
 * Second start: finds both wolves again and checks that their stored values are unchanged. The log check
 * (check-unusable-log.sh) counts the warnings. A wolf that cannot be found fails; it never passes silently.
 */
public final class UnusableProfilePaperFixture extends JavaPlugin {
    private static final NamespacedKey PROFILE = new NamespacedKey("mcdoggomod", "profile");
    private static final String BAD = "9|a|COMPANION|a|a";
    private static final int NON_TEXT = 7;
    private static final String GOOD = "1|border_collie|COMPANION|border_collie|border_collie";
    /** A made-up owner. A tame state is saved only through its owner, so a tame wolf needs one to stay tame. */
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-00000000d061");
    private static final Path IDS = Path.of("unusable-ids.txt");
    private final List<String> failed = new ArrayList<>();
    private World world;

    @Override
    public void onEnable() {
        getServer().getScheduler().runTask(this, () -> {
            try {
                world = getServer().getWorlds().getFirst();
                world.setChunkForceLoaded(0, 0, true);
                if (Files.exists(IDS)) {
                    later(40, this::verifySecondStart);
                } else {
                    seed();
                    later(40, this::finishFirstStart);
                }
            } catch (Exception failure) {
                fail("fixture", failure.toString());
                stop();
            }
        });
    }

    private void seed() throws Exception {
        Wolf bad = spawn(0.5, BAD);
        Wolf good = spawn(2.5, GOOD);
        Wolf nonText = spawn(4.5, null);
        nonText.getPersistentDataContainer().set(PROFILE, PersistentDataType.INTEGER, NON_TEXT);
        Files.writeString(IDS, "bad " + bad.getUniqueId() + "\ngood " + good.getUniqueId() + "\nnontext " + nonText.getUniqueId() + "\n");
    }

    private Wolf spawn(double x, String profile) {
        return world.spawn(new Location(world, x, 100, 0.5), Wolf.class, wolf -> {
            wolf.setAI(false);
            wolf.setGravity(false);
            wolf.setTamed(true);
            wolf.setOwner(Bukkit.getOfflinePlayer(OWNER));
            wolf.setPersistent(true);
            if (profile != null) {
                wolf.getPersistentDataContainer().set(PROFILE, PersistentDataType.STRING, profile);
            }
        });
    }

    private void finishFirstStart() {
        check(stored("bad", BAD) && stored("good", GOOD) && storedNonText(), "seeded one unusable and one usable profile");
        stop();
    }

    private void verifySecondStart() {
        checkTame("bad");
        checkTame("good");
        checkTame("nontext");
        check(storedNonText(), "nontext wolf found with its stored value unchanged");
        check(stored("bad", BAD), "bad wolf found with its stored value unchanged");
        check(stored("good", GOOD), "good wolf found with its stored value unchanged");
        stop();
    }

    /** True only when the wolf is found and its stored profile equals the expected text. */
    private boolean stored(String name, String expected) {
        var wolf = find(name);
        return wolf != null
                && expected.equals(wolf.getPersistentDataContainer().get(PROFILE, PersistentDataType.STRING));
    }

    /** True only when the wolf is found and the value under the profile key is still the integer written. */
    private boolean storedNonText() {
        var wolf = find("nontext");
        return wolf != null && Integer.valueOf(NON_TEXT)
                .equals(wolf.getPersistentDataContainer().get(PROFILE, PersistentDataType.INTEGER));
    }

    /** Doggo looks only at tame wolves, so a wolf that loads wild would hide a missing warning. */
    private void checkTame(String name) {
        var wolf = find(name);
        if (wolf != null && wolf.isTamed()) {
            getLogger().info("FIXTURE PASS " + name + " wolf still tame");
        } else {
            fail(name + " wolf still tame", wolf == null ? "wolf not found" : "the wolf loaded wild; no owner was saved");
        }
    }

    private Wolf find(String name) {
        try {
            for (String line : Files.readAllLines(IDS)) {
                if (line.startsWith(name + " ")) {
                    return Bukkit.getEntity(UUID.fromString(line.substring(name.length() + 1))) instanceof Wolf found
                            ? found : null;
                }
            }
        } catch (Exception failure) {
            return null;
        }
        return null;
    }

    private void later(int delay, Runnable step) {
        getServer().getScheduler().runTaskLater(this, step, delay);
    }

    private void check(boolean passed, String property) {
        if (passed) {
            getLogger().info("FIXTURE PASS " + property);
        } else {
            fail(property, "wolf missing or stored value changed");
        }
    }

    private void fail(String property, String reason) {
        failed.add(property);
        getLogger().severe("FIXTURE FAIL " + property + " (" + reason + ")");
    }

    private void stop() {
        getLogger().info("FIXTURE END " + failed.size());
        Bukkit.shutdown();
    }
}
