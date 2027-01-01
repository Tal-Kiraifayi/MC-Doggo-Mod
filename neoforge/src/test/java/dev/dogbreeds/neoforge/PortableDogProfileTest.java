package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.Arrays;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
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
    private static final Long LAST_BARK = 5_000_000_000L;
    private static final String MOMENT = "1|290500|104|64|-230|minecraft:overworld";

    public static void main(String[] args) throws IOException {
        var inventory = inventoryWithComponents();
        carriesNeverTaggedPaperRecord(inventory);
        carriesNeverTaggedNeoForgeRecord(inventory);
        carriesTheDogTagFromPaper();
        carriesTheDogTagFromNeoForge();
        carriesTheDogTagBackFromAnUnreadablePaperRecord();
        carriesTheLastBarkFromPaper();
        carriesTheLastBarkFromNeoForge();
        unreadableNeoForgeRecordSurvivesPaperSaveAndReload();
        oneBadWolfDoesNotBlockNeighbors();
        entireUnreadableChunkIsPreserved();
        backupFallsBackToEntityData();
        unreadablePaperRecordSurvivesNeoForgeSaveAndReload(true);
        unreadablePaperRecordSurvivesNeoForgeSaveAndReload(false);
        System.out.println("Paper and NeoForge profiles, both component-bearing slots, the dog tag, the moment and the last bark survive transfer.");
    }

    private static void carriesNeverTaggedPaperRecord(CompoundTag inventory) throws IOException {
        var saved = new CompoundTag();
        var paper = new CompoundTag();
        paper.putString(NativeDogTransfer.PAPER_PROFILE, PAPER_V1);
        paper.putByteArray(NativeDogTransfer.PAPER_INVENTORY,
                NativeDogTransfer.encodePaperInventory(inventory, DATA_VERSION));
        saved.put(NativeDogTransfer.PAPER_DATA, paper);

        var target = NativeDogTransfer.fromPaper(saved.getCompoundOrEmpty(NativeDogTransfer.PAPER_DATA));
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
            var target = readFixture(world).dogs().get(wolfId);
            checkSavedAssignment(target, NEOFORGE_V2);
            compareItems(inventory, NativeDogTransfer.decodePaperInventory(target.paperInventory()));
        } finally {
            Files.deleteIfExists(file);
            Files.delete(folder);
            Files.delete(world);
        }
    }

    /** ADR 0014: a save from before the dog tag has no key for it or for the moment. Its dog wears none and has none. */
    private static void carriesTheDogTagFromPaper() {
        var paper = new CompoundTag();
        paper.putString(NativeDogTransfer.PAPER_PROFILE, PAPER_V1);
        checkDogTag(false, null, NativeDogTransfer.fromPaper(paper));
        paper.putBoolean(NativeDogTransfer.PAPER_DOG_TAG, true);
        paper.putString(NativeDogTransfer.PAPER_ORIGIN_MOMENT, MOMENT);
        checkDogTag(true, MOMENT, NativeDogTransfer.fromPaper(paper));
    }

    private static void carriesTheDogTagFromNeoForge() {
        var wolf = wolf(UUID.fromString("00000001-0000-0002-0000-00030000000b"), false);
        checkDogTag(false, null, NativeDogTransfer.fromNeoForge(wolf, DATA_VERSION));
        var dogTag = new CompoundTag();
        dogTag.putBoolean("value", true);
        var moment = new CompoundTag();
        moment.putString("value", MOMENT);
        var attachments = wolf.getCompoundOrEmpty(NativeDogTransfer.NEO_DATA);
        attachments.put(NativeDogTransfer.NEO_DOG_TAG, dogTag);
        attachments.put(NativeDogTransfer.NEO_ORIGIN_MOMENT, moment);
        checkDogTag(true, MOMENT, NativeDogTransfer.fromNeoForge(wolf, DATA_VERSION));
    }

    private static void carriesTheDogTagBackFromAnUnreadablePaperRecord() {
        var paper = new CompoundTag();
        paper.putInt(NativeDogTransfer.PAPER_PROFILE, 42);
        paper.putBoolean(NativeDogTransfer.PAPER_DOG_TAG, true);
        paper.putString(NativeDogTransfer.PAPER_ORIGIN_MOMENT, MOMENT);
        var backup = new NativeDogTransfer.PaperBackup(paper, "test");
        checkDogTag(true, MOMENT, NativeDogTransfer.fromNeoForge(wolfWith(backup), DATA_VERSION));

        // Taken off on NeoForge: the tag stays off, and the rest of the record is still there.
        checkDogTag(false, MOMENT, NativeDogTransfer.fromNeoForge(wolfWith(backup.withoutDogTag()), DATA_VERSION));
        if (!backup.withoutDogTag().bukkit().contains(NativeDogTransfer.PAPER_PROFILE)) {
            throw new AssertionError("The unreadable profile is gone from the backup");
        }
    }

    /** A save from before Sonic Bark has no such key, and one of another type says nothing. Its dog can bark at once. */
    private static void carriesTheLastBarkFromPaper() {
        var paper = new CompoundTag();
        paper.putString(NativeDogTransfer.PAPER_PROFILE, PAPER_V1);
        checkLastBark(null, NativeDogTransfer.fromPaper(paper));
        paper.putString(NativeDogTransfer.PAPER_SONIC_BARK, "yesterday");
        checkLastBark(null, NativeDogTransfer.fromPaper(paper));
        paper.putLong(NativeDogTransfer.PAPER_SONIC_BARK, LAST_BARK);
        checkLastBark(LAST_BARK, NativeDogTransfer.fromPaper(paper));
    }

    private static void carriesTheLastBarkFromNeoForge() {
        var wolf = wolf(UUID.fromString("00000001-0000-0002-0000-00030000000b"), false);
        checkLastBark(null, NativeDogTransfer.fromNeoForge(wolf, DATA_VERSION));
        var bark = new CompoundTag();
        wolf.getCompoundOrEmpty(NativeDogTransfer.NEO_DATA).put(NativeDogTransfer.NEO_SONIC_BARK, bark);
        bark.putString("value", "yesterday");
        checkLastBark(null, NativeDogTransfer.fromNeoForge(wolf, DATA_VERSION));
        bark.putLong("value", LAST_BARK);
        checkLastBark(LAST_BARK, NativeDogTransfer.fromNeoForge(wolf, DATA_VERSION));
    }

    private static void checkLastBark(Long expected, NativeDogTransfer.SavedDog dog) {
        if (!Objects.equals(expected, dog.sonicBarkLast())) {
            throw new AssertionError("Expected the last bark at " + expected + " after the transfer, not " + dog.sonicBarkLast());
        }
        if (dog.problem() != null) {
            throw new AssertionError("The last bark is no reason to report the dog: " + dog.problem());
        }
    }

    private static CompoundTag wolfWith(NativeDogTransfer.PaperBackup backup) {
        var attachments = new CompoundTag();
        attachments.put("mc_doggo_mod:paper_transfer_backup", NativeDogTransfer.PaperBackup.CODEC.codec()
                .encodeStart(NbtOps.INSTANCE, backup).getOrThrow());
        var wolf = new CompoundTag();
        wolf.put(NativeDogTransfer.NEO_DATA, attachments);
        return wolf;
    }

    private static void checkDogTag(boolean expected, String moment, NativeDogTransfer.SavedDog dog) {
        if (dog.dogTag() != expected || !Objects.equals(dog.originMoment(), moment)) {
            throw new AssertionError("Expected dog tag " + expected + " and moment " + moment + " after the transfer");
        }
    }

    private static void unreadableNeoForgeRecordSurvivesPaperSaveAndReload() throws IOException {
        UUID id = UUID.fromString("00000001-0000-0002-0000-00030000000b");
        withChunk(new CompoundTag[] {wolf(id, true)}, (dimension, file) -> {
            byte[] original = readPacket(file);
            var imported = readFixture(dimension);
            var dog = imported.dogs().get(id);
            if (dog == null || dog.profile() != null || !dog.problem().contains("Missing NeoForge profile")) {
                throw new AssertionError("Unreadable wolf was not returned separately from successful imports");
            }
            assertOriginalPacket(original, imported.backup());
            var paper = new CompoundTag();
            paper.putString(NativeDogTransfer.PAPER_TRANSFER_ERROR,
                    dog.problem() + ". Recovery data: " + imported.backup().directory());
            // Paper's next save keeps its own data and discards the foreign NeoForge attachment.
            var entity = new CompoundTag();
            entity.put(NativeDogTransfer.PAPER_DATA, paper);
            var reloaded = saveAndReload(entity);
            var record = NativeDogTransfer.fromPaper(reloaded.getCompoundOrEmpty(NativeDogTransfer.PAPER_DATA));
            if (record == null || !record.problem().contains("Recovery data")) {
                throw new AssertionError("Paper lost the transfer marker when reloading");
            }
            assertNoReroll(record != null);
            assertOriginalPacket(original, imported.backup());
        });
    }

    private static void oneBadWolfDoesNotBlockNeighbors() throws IOException {
        UUID bad = UUID.fromString("00000001-0000-0002-0000-00030000000b");
        UUID good = UUID.fromString("00000001-0000-0002-0000-00030000000c");
        UUID badSlots = UUID.fromString("00000001-0000-0002-0000-00030000000d");
        UUID badString = UUID.fromString("00000001-0000-0002-0000-00030000000e");
        var slots = wolf(badSlots, false);
        slots.getCompoundOrEmpty(NativeDogTransfer.NEO_DATA).putString(NativeDogTransfer.NEO_INVENTORY, "bad");
        var string = wolf(badString, false);
        string.getCompoundOrEmpty(NativeDogTransfer.NEO_DATA).putString(NativeDogTransfer.NEO_PROFILE, "bad-format");
        withChunk(new CompoundTag[] {wolf(bad, true), wolf(good, false), slots, string}, (dimension, file) -> {
            var imported = readFixture(dimension);
            checkSavedAssignment(imported.dogs().get(good), NEOFORGE_V2);
            var independent = imported.dogs().get(badSlots);
            checkSavedAssignment(independent, NEOFORGE_V2);
            if (independent.paperInventory() != null || !independent.problem().contains("inventory attachment")) {
                throw new AssertionError("Malformed slots should be reported without losing a readable profile");
            }
            var undecodable = imported.dogs().get(badString);
            if (!"bad-format".equals(undecodable.profile())
                    || !undecodable.problem().contains("Undecodable NeoForge profile")) {
                throw new AssertionError("Undecodable profile string must be kept and reported");
            }
            if (imported.dogs().get(good).problem() != null || imported.dogs().get(bad).problem() == null) {
                throw new AssertionError("Per-wolf failures were not isolated");
            }
            assertOriginalPacket(readPacket(file), imported.backup());
        });
    }

    private static void entireUnreadableChunkIsPreserved() throws IOException {
        withChunk(new CompoundTag[0], (dimension, file) -> {
            try (var region = new RandomAccessFile(file.toFile(), "rw")) {
                region.seek(2L * 4096 + 4);
                region.writeByte(126);
            }
            var imported = readFixture(dimension);
            if (imported.problem() == null || !imported.dogs().isEmpty()) {
                throw new AssertionError("Expected a chunk-wide failure and no guessed wolf records");
            }
            assertOriginalPacket(readPacket(file), imported.backup());
            assertNoReroll(imported.backup() != null);
        });
    }

    private static void backupFallsBackToEntityData() throws IOException {
        UUID id = UUID.fromString("00000001-0000-0002-0000-00030000000b");
        withChunk(new CompoundTag[] {wolf(id, true)}, (dimension, file) -> {
            Files.createFile(dimension.resolve("doggo-transfer-backups"));
            var imported = readFixture(dimension);
            if (imported.backup().directory() != null
                    || !Arrays.equals(readPacket(file), imported.backup().embeddedRecord())) {
                throw new AssertionError("A failed sidecar write must retain the exact source packet for the wolf");
            }
        });
    }

    private static void unreadablePaperRecordSurvivesNeoForgeSaveAndReload(boolean storedAsString) throws IOException {
        var paper = new CompoundTag();
        byte[] unreadable = {1, 0, 0, 0, 2, 42};
        if (storedAsString) {
            paper.putString(NativeDogTransfer.PAPER_PROFILE, "bad-format");
        } else {
            paper.putInt(NativeDogTransfer.PAPER_PROFILE, 42);
        }
        paper.putByteArray(NativeDogTransfer.PAPER_INVENTORY, unreadable);
        var source = NativeDogTransfer.fromPaper(paper);
        String expectedReason = storedAsString ? "Undecodable Paper profile" : "Missing Paper profile string";
        if (!source.problem().contains(expectedReason)) {
            throw new AssertionError("NeoForge must flag an undecodable Paper profile");
        }
        String problem;
        try {
            NativeDogTransfer.decodePaperInventory(source.paperInventory());
            throw new AssertionError("Expected invalid inventory bytes");
        } catch (IOException failure) {
            problem = NativeDogTransfer.append(source.problem(), "Unreadable Paper items");
        }
        var backup = new NativeDogTransfer.PaperBackup(paper.copy(), problem);
        var codec = NativeDogTransfer.PaperBackup.CODEC.codec();
        var attachments = new CompoundTag();
        attachments.put("mc_doggo_mod:paper_transfer_backup",
                codec.encodeStart(NbtOps.INSTANCE, backup).getOrThrow());
        var wolf = new CompoundTag();
        wolf.put(NativeDogTransfer.NEO_DATA, attachments);

        var reloaded = saveAndReload(wolf).getCompoundOrEmpty(NativeDogTransfer.NEO_DATA);
        var saved = codec.parse(NbtOps.INSTANCE, reloaded.get("mc_doggo_mod:paper_transfer_backup")).getOrThrow();
        if (!paper.equals(saved.bukkit()) || !problem.equals(saved.reason())
                || !Arrays.equals(unreadable, saved.bukkit().getByteArray(NativeDogTransfer.PAPER_INVENTORY).orElseThrow())) {
            throw new AssertionError("NeoForge lost source bytes or the diagnostic after saving the backup");
        }
        assertNoReroll(reloaded.contains("mc_doggo_mod:paper_transfer_backup"));
    }

    private static NativeDogTransfer.ChunkImport readFixture(Path dimension) {
        return NativeDogTransfer.readNeoForgeChunk(dimension, -1, 2, items -> {});
    }

    private static CompoundTag saveAndReload(CompoundTag entity) throws IOException {
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(entity, bytes);
        return NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }

    private static byte[] readPacket(Path regionFile) throws IOException {
        try (var region = new RandomAccessFile(regionFile.toFile(), "r")) {
            region.seek(2L * 4096);
            byte[] packet = new byte[region.readInt() + 4];
            region.seek(2L * 4096);
            region.readFully(packet);
            return packet;
        }
    }

    private static void assertOriginalPacket(byte[] expected, NativeDogTransfer.ChunkBackup backup) throws IOException {
        if (backup == null || !Arrays.equals(expected, Files.readAllBytes(backup.directory().resolve("entity-record.bin")))) {
            throw new AssertionError("The original record must be retained byte for byte");
        }
    }

    private static void assertNoReroll(boolean protectedRecord) {
        if (new DogInitializer().initialize("minecraft:pale", DogOrigin.TAMED_BEFORE_DOGGO,
                true, protectedRecord, RandomGenerator.getDefault()).isPresent()) {
            throw new AssertionError("A retained backup must prevent re-rolling");
        }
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
