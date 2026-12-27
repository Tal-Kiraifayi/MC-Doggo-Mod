package doggofixture;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Drives DoggoPlugin's own failed-import code (issue #46): the private importOnLoad, which calls
 * recordTransferProblem, with an entity record the shared reader cannot read.
 *
 * <p>Two boots. Boot 1 seeds a tamed wolf without a profile and imports. Boot 2 reloads it from disk.
 * Expected values come from the contract in DoggoPlugin and the issue: an unreadable record leaves the
 * dog without a new profile, keeps the original bytes, and marks the wolf so every load warns.
 *
 * <p>To see this fail on purpose, delete this line in DoggoPlugin.recordTransferProblem, then restore it:
 * {@code data.set(transferErrorKey, PersistentDataType.STRING, diagnostic);}
 * The run script also fails if the "Doggo transfer" warning is missing from either boot's log.
 */
public final class ImportRecoveryPaperFixture extends JavaPlugin {
    private static final NamespacedKey ERROR = new NamespacedKey("mcdoggomod", "neo_transfer_error");
    private static final NamespacedKey PROFILE = new NamespacedKey("mcdoggomod", "profile");
    /** A made-up owner. A tame state is saved only through its owner, so a tame wolf needs one to stay tame. */
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-00000000d058");
    private static final Path PHASE = Path.of("import-fixture-phase");
    private static final Path DIMENSION = Path.of("import-dimension").toAbsolutePath();
    private static final int WOLF_X = 416;
    private static final int CHUNK_X = WOLF_X >> 4;
    // The source chunk the fixture imports from. Unrelated to the world: only the file layout matters.
    private static final int SOURCE_CHUNK_X = -1;
    private static final int SOURCE_CHUNK_Z = 2;
    private static final int UNSUPPORTED_COMPRESSION = 126;
    private static final byte[] PAYLOAD = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};
    private final ArrayList<String> failed = new ArrayList<>();
    private World world;
    private String phase;
    private UUID wolfId;

    @Override
    public void onEnable() {
        getServer().getScheduler().runTask(this, () -> {
            try {
                world = getServer().getWorlds().getFirst();
                // The runner decides the phase, so a lost phase file cannot turn a reload boot into a second seed.
                phase = String.valueOf(System.getenv("IMPORT_FIXTURE_PHASE"));
                if (phase.equals("reload") && Files.exists(PHASE)) {
                    verifyRestart();
                } else if (phase.equals("seed") && !Files.exists(PHASE)) {
                    importAndVerify();
                } else {
                    fail("fixture", "phase " + phase + " does not match the phase file state");
                    stop();
                }
            } catch (Exception failure) {
                fail("fixture", failure.toString());
                stop();
            }
        });
    }

    private void importAndVerify() throws Exception {
        writeUnreadableRegion();
        var wolf = spawn();
        var doggo = getServer().getPluginManager().getPlugin("MCDoggoMod");
        Method importOnLoad = doggo.getClass().getDeclaredMethod("importOnLoad",
                Path.class, int.class, int.class, List.class);
        importOnLoad.setAccessible(true);
        importOnLoad.invoke(doggo, DIMENSION, SOURCE_CHUNK_X, SOURCE_CHUNK_Z, List.of(wolf));
        wolfId = wolf.getUniqueId();
        Files.writeString(PHASE, wolfId.toString());
        world.setChunkForceLoaded(CHUNK_X, 0, true);
        later(10, () -> {
            // Precondition: a wild wolf would pass the "no new profile" checks without proving anything.
            check(wolf.isTamed(), "Paper fixture wolf is tame");
            check(marked(wolf), "Paper failed import marks the wolf with the recovery location");
            check(markerNamesBackup(wolf), "Paper marker names the backup folder that holds the original record");
        });
        // Late, so a re-roll queued for the next tick would already have happened.
        later(40, () -> {
            check(!wolf.getPersistentDataContainer().has(PROFILE), "Paper failed import leaves no new profile");
            check(originalRecordKept(), "Paper failed import keeps the original record byte for byte");
            stop();
        });
    }

    private void verifyRestart() throws Exception {
        UUID id = UUID.fromString(Files.readString(PHASE));
        wolfId = id;
        world.setChunkForceLoaded(CHUNK_X, 0, true);
        later(35, () -> {
            var wolf = (Wolf) Bukkit.getEntity(id);
            check(wolf != null, "Paper wolf reloaded after restart");
            if (wolf != null) {
                check(wolf.isTamed(), "Paper fixture wolf is tame");
                check(marked(wolf), "Paper marker survives save and reload");
                check(markerNamesBackup(wolf), "Paper marker still names the backup folder that holds the original record");
                check(!wolf.getPersistentDataContainer().has(PROFILE), "Paper reload gives the dog no new profile");
            }
            check(originalRecordKept(), "Paper original record still kept after restart");
            stop();
        });
    }

    private static boolean marked(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        String diagnostic = data.get(ERROR, PersistentDataType.STRING);
        return diagnostic != null && diagnostic.contains("Recovery data");
    }

    /** The marker's recovery location must be the folder that holds the backup, not just any text containing the words. */
    private static boolean markerNamesBackup(Wolf wolf) {
        String diagnostic = wolf.getPersistentDataContainer().get(ERROR, PersistentDataType.STRING);
        try (var files = Files.walk(DIMENSION.resolve("doggo-transfer-backups"))) {
            var backup = files.filter(path -> path.getFileName().toString().equals("entity-record.bin")).findFirst();
            return diagnostic != null && backup.isPresent()
                    && diagnostic.contains("Recovery data: " + DIMENSION.relativize(backup.orElseThrow().getParent()));
        } catch (IOException failure) {
            return false;
        }
    }

    private static boolean originalRecordKept() {
        try (var files = Files.walk(DIMENSION.resolve("doggo-transfer-backups"))) {
            var backup = files.filter(path -> path.getFileName().toString().equals("entity-record.bin")).findFirst();
            return backup.isPresent() && Arrays.equals(sourcePacket(), Files.readAllBytes(backup.orElseThrow()));
        } catch (IOException failure) {
            return false;
        }
    }

    // One Anvil record: length, compression id, payload. An unsupported compression id makes the whole chunk unreadable.
    private static byte[] sourcePacket() {
        var packet = ByteBuffer.allocate(4 + 1 + PAYLOAD.length);
        packet.putInt(1 + PAYLOAD.length).put((byte) UNSUPPORTED_COMPRESSION).put(PAYLOAD);
        return packet.array();
    }

    private void writeUnreadableRegion() throws IOException {
        var entities = Files.createDirectories(DIMENSION.resolve("entities"));
        var file = entities.resolve("r." + (SOURCE_CHUNK_X >> 5) + "." + (SOURCE_CHUNK_Z >> 5) + ".mca");
        try (var region = new RandomAccessFile(file.toFile(), "rw")) {
            region.setLength(3 * 4096L);
            region.seek(((SOURCE_CHUNK_X & 31) + (SOURCE_CHUNK_Z & 31) * 32) * 4L);
            region.writeInt((2 << 8) | 1);
            region.seek(2L * 4096);
            region.write(sourcePacket());
        }
    }

    private Wolf spawn() {
        var location = new Location(world, WOLF_X + 0.5, 100, 0.5);
        world.getChunkAt(location).load();
        world.setChunkForceLoaded(CHUNK_X, 0, true);
        return world.spawn(location, Wolf.class, wolf -> {
            wolf.setAI(false);
            wolf.setGravity(false);
            wolf.setTamed(true);
            wolf.setOwner(Bukkit.getOfflinePlayer(OWNER));
            wolf.setPersistent(true);
        });
    }

    private void later(int delay, Runnable test) {
        getServer().getScheduler().runTaskLater(this, () -> {
            try {
                test.run();
            } catch (RuntimeException failure) {
                fail("fixture", failure.toString());
            }
        }, delay);
    }

    private void check(boolean passed, String property) {
        if (passed) {
            getLogger().info("FIXTURE PASS " + property);
        } else {
            fail(property, "unexpected contents or lifecycle");
        }
    }

    private void fail(String property, String reason) {
        failed.add(property);
        getLogger().severe("FIXTURE FAIL " + property + " (" + reason + ")");
    }

    private void stop() {
        if (failed.isEmpty() && wolfId != null) {
            getLogger().info("FIXTURE PASS " + phase + " " + wolfId);
        }
        getLogger().info("FIXTURE END " + failed.size());
        Bukkit.shutdown();
    }
}
