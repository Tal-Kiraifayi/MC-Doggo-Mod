package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.random.RandomGenerator;
import java.util.zip.DeflaterOutputStream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;

public final class PortableDogProfileTest {
    private static final String PAPER_V1 = "1|husky|COMPANION|husky|husky";
    private static final String NEOFORGE_V2 =
            "2|all_american_dog|SERVICE|poodle|husky|border_collie|TAMED_BEFORE_DOGGO";
    private static final int DATA_VERSION = 5000;

    public static void main(String[] args) throws IOException {
        var inventory = inventoryWithComponents();
        carriesNeverTaggedPaperRecord(inventory);
        carriesNeverTaggedNeoForgeRecord(inventory);
        var failures = new java.util.ArrayList<String>();
        checkFailure(failures, PortableDogProfileTest::unreadableNeoForgeRecordSurvivesPaperSaveAndReload);
        checkFailure(failures, PortableDogProfileTest::oneBadWolfDoesNotBlockNeighbors);
        if (!failures.isEmpty()) {
            throw new AssertionError(String.join("\n", failures));
        }
        System.out.println("Untagged Paper and NeoForge profiles and both component-bearing slots survive transfer.");
    }

    private static void carriesNeverTaggedPaperRecord(CompoundTag inventory) throws IOException {
        var saved = new CompoundTag();
        var paper = new CompoundTag();
        paper.putString(NativeDogTransfer.PAPER_PROFILE, PAPER_V1);
        paper.putByteArray(NativeDogTransfer.PAPER_INVENTORY,
                NativeDogTransfer.encodePaperInventory(inventory, DATA_VERSION));
        saved.put(NativeDogTransfer.PAPER_DATA, paper);

        var target = NativeDogTransfer.fromPaper(saved);
        checkSavedAssignment(target, PAPER_V1);
        compareItems(inventory, NativeDogTransfer.decodePaperInventory(target.paperInventory()));
    }

    private static void carriesNeverTaggedNeoForgeRecord(CompoundTag inventory) throws IOException {
        var attachments = new CompoundTag();
        var profile = new CompoundTag();
        profile.putString("value", NEOFORGE_V2);
        attachments.put(NativeDogTransfer.NEO_PROFILE, profile);
        attachments.put(NativeDogTransfer.NEO_INVENTORY, inventory);
        var wolf = new CompoundTag();
        var wolfId = UUID.fromString("4eef7a22-177f-4d56-a60a-f85809442b7c");
        wolf.putString("id", "minecraft:wolf");
        wolf.putIntArray("UUID", new int[] {(int) (wolfId.getMostSignificantBits() >>> 32),
                (int) wolfId.getMostSignificantBits(), (int) (wolfId.getLeastSignificantBits() >>> 32),
                (int) wolfId.getLeastSignificantBits()});
        wolf.put(NativeDogTransfer.NEO_DATA, attachments);
        var chunk = new CompoundTag();
        chunk.putInt("DataVersion", DATA_VERSION);
        var entities = new ListTag();
        entities.add(wolf);
        chunk.put("Entities", entities);

        Path world = Files.createTempDirectory("doggo-transfer");
        Path folder = Files.createDirectory(world.resolve("entities"));
        Path file = folder.resolve("r.-1.0.mca");
        try {
            writeRegionFixture(file, chunk, -1, 2);
            var target = NativeDogTransfer.readNeoForgeChunk(world, -1, 2).get(wolfId);
            checkSavedAssignment(target, NEOFORGE_V2);
            compareItems(inventory, NativeDogTransfer.decodePaperInventory(target.paperInventory()));
        } finally {
            Files.deleteIfExists(file);
            Files.delete(folder);
            Files.delete(world);
        }
    }

    private static void unreadableNeoForgeRecordSurvivesPaperSaveAndReload() throws IOException {
        UUID id = UUID.fromString("00000001-0000-0002-0000-00030000000b");
        withChunk(new CompoundTag[] {wolf(id, true)}, (dimension, file) -> {
            var paper = new CompoundTag();
            try {
                var imported = NativeDogTransfer.readNeoForgeChunk(dimension, -1, 2).get(id);
                if (imported != null && imported.profile() != null) {
                    paper.putString(NativeDogTransfer.PAPER_PROFILE, imported.profile());
                }
            } catch (IOException failure) {
                // Paper logs the error and leaves the wolf with no persisted Doggo data.
            }
            // Paper's next save keeps its own data and discards the foreign NeoForge attachment.
            var reloaded = new CompoundTag();
            reloaded.put(NativeDogTransfer.PAPER_DATA, paper.copy());
            boolean hasSavedProfile = reloaded.getCompoundOrEmpty(NativeDogTransfer.PAPER_DATA)
                    .contains(NativeDogTransfer.PAPER_PROFILE);
            if (new DogInitializer().initialize("minecraft:pale", DogOrigin.TAMED_BEFORE_DOGGO,
                    true, hasSavedProfile, RandomGenerator.getDefault()).isPresent()) {
                throw new AssertionError("Unreadable dog re-rolls after Paper saves and reloads it");
            }
        });
    }

    private static void oneBadWolfDoesNotBlockNeighbors() throws IOException {
        UUID bad = UUID.fromString("00000001-0000-0002-0000-00030000000b");
        UUID good = UUID.fromString("00000001-0000-0002-0000-00030000000c");
        withChunk(new CompoundTag[] {wolf(bad, true), wolf(good, false)}, (dimension, file) -> {
            try {
                checkSavedAssignment(NativeDogTransfer.readNeoForgeChunk(dimension, -1, 2).get(good), NEOFORGE_V2);
            } catch (IOException failure) {
                throw new AssertionError("One unreadable wolf blocks a good neighbor: " + failure.getMessage());
            }
        });
    }

    private static CompoundTag wolf(UUID id, boolean badProfile) {
        var entity = new CompoundTag();
        entity.putString("id", "minecraft:wolf");
        entity.putIntArray("UUID", new int[] {(int) (id.getMostSignificantBits() >>> 32),
                (int) id.getMostSignificantBits(), (int) (id.getLeastSignificantBits() >>> 32),
                (int) id.getLeastSignificantBits()});
        var attachments = new CompoundTag();
        if (badProfile) {
            attachments.putInt(NativeDogTransfer.NEO_PROFILE, 42);
        } else {
            attachments.putString(NativeDogTransfer.NEO_PROFILE, NEOFORGE_V2);
        }
        entity.put(NativeDogTransfer.NEO_DATA, attachments);
        return entity;
    }

    private static void withChunk(CompoundTag[] wolves, ChunkTest test) throws IOException {
        var entities = new ListTag();
        for (var wolf : wolves) {
            entities.add(wolf);
        }
        var chunk = new CompoundTag();
        chunk.put("Entities", entities);
        chunk.putInt("DataVersion", DATA_VERSION);
        Path dimension = Files.createTempDirectory("doggo-transfer");
        Path file = Files.createDirectory(dimension.resolve("entities")).resolve("r.-1.0.mca");
        try {
            writeRegionFixture(file, chunk, -1, 2);
            test.run(dimension, file);
        } finally {
            try (var paths = Files.walk(dimension)) {
                for (var entry : paths.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(entry);
                }
            }
        }
    }

    private static void checkFailure(java.util.List<String> failures, Test test) throws IOException {
        try {
            test.run();
        } catch (AssertionError failure) {
            failures.add(failure.getMessage());
        }
    }

    @FunctionalInterface
    private interface Test {
        void run() throws IOException;
    }

    @FunctionalInterface
    private interface ChunkTest {
        void run(Path dimension, Path file) throws IOException;
    }

    private static void writeRegionFixture(Path file, CompoundTag chunk, int x, int z) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var compressed = new DataOutputStream(new DeflaterOutputStream(bytes))) {
            NbtIo.write(chunk, compressed);
        }
        if (bytes.size() + 5 > 4096) {
            throw new AssertionError("Test chunk is bigger than one sector");
        }
        try (var region = new RandomAccessFile(file.toFile(), "rw")) {
            region.setLength(3 * 4096L);
            region.seek(((x & 31) + (z & 31) * 32) * 4L);
            region.writeInt((2 << 8) | 1);
            region.seek(2L * 4096);
            region.writeInt(bytes.size() + 1);
            region.writeByte(2);
            region.write(bytes.toByteArray());
        }
    }

    private static CompoundTag inventoryWithComponents() {
        var items = new ListTag();
        var pickaxe = new CompoundTag();
        pickaxe.putString("id", "minecraft:diamond_pickaxe");
        pickaxe.putInt("count", 1);
        var toolComponents = new CompoundTag();
        toolComponents.putString("minecraft:custom_name", "Doggo test pickaxe");
        toolComponents.putInt("minecraft:damage", 42);
        pickaxe.put("components", toolComponents);
        items.add(pickaxe);
        var diamonds = new CompoundTag();
        diamonds.putString("id", "minecraft:diamond");
        diamonds.putInt("count", 3);
        var custom = new CompoundTag();
        custom.putIntArray("numbers", new int[] {1, 42, 8});
        var diamondComponents = new CompoundTag();
        diamondComponents.put("minecraft:custom_data", custom);
        diamonds.put("components", diamondComponents);
        items.add(diamonds);
        var inventory = new CompoundTag();
        inventory.put("items", items);
        return inventory;
    }

    private static void compareItems(CompoundTag expected, CompoundTag restored) {
        var items = restored.getListOrEmpty("items");
        if (items.size() != 2) {
            throw new AssertionError("Missing one of the two slots");
        }
        for (int slot = 0; slot < 2; slot++) {
            CompoundTag item = items.getCompoundOrEmpty(slot).copy();
            if (item.getIntOr("DataVersion", 0) != DATA_VERSION) {
                throw new AssertionError("Lost the data version for slot " + slot);
            }
            item.remove("DataVersion");
            if (!item.equals(expected.getListOrEmpty("items").getCompoundOrEmpty(slot))) {
                throw new AssertionError("Lost item count, components or slot order for slot " + slot);
            }
        }
    }

    private static void checkSavedAssignment(NativeDogTransfer.SavedDog target, String profile) {
        if (target == null || !profile.equals(target.profile())) {
            throw new AssertionError("Never-tagged dog would silently reroll after transfer");
        }
        if (new DogInitializer().initialize("minecraft:pale", DogOrigin.TAMED_BEFORE_DOGGO,
                true, target.profile() != null, RandomGenerator.getDefault()).isPresent()) {
            throw new AssertionError("Recovered profile must prevent rerolling");
        }
    }
}
