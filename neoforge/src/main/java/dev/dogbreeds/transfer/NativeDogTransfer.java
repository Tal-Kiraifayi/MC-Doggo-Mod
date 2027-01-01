package dev.dogbreeds.transfer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.dogbreeds.core.DogProfileCodec;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;

/** Minecraft NBT shared by both adapters. This class has no loader-specific dependencies. */
public final class NativeDogTransfer {
    public static final String PAPER_DATA = "BukkitValues";
    public static final String PAPER_PROFILE = "mcdoggomod:profile";
    public static final String PAPER_TRANSFER_ERROR = "mcdoggomod:neo_transfer_error";
    public static final String PAPER_INVENTORY = "mcdoggomod:bring_it";
    /** On a wolf: it wears a dog tag. On an item, on both platforms: it is a dog tag (ADR 0014). */
    public static final String PAPER_DOG_TAG = "mcdoggomod:dog_tag";
    /** When and where the dog was tamed or born, as DogMoment writes it. A save from before has no such key. */
    public static final String PAPER_ORIGIN_MOMENT = "mcdoggomod:origin_moment";
    /** The game time of the dog's last Sonic Bark. */
    public static final String PAPER_SONIC_BARK = "mcdoggomod:sonic_bark_last";
    public static final String NEO_DATA = "neoforge:attachments";
    public static final String NEO_PROFILE = "mc_doggo_mod:profile";
    public static final String NEO_INVENTORY = "mc_doggo_mod:bring_it";
    public static final String NEO_DOG_TAG = "mc_doggo_mod:dog_tag";
    public static final String NEO_ORIGIN_MOMENT = "mc_doggo_mod:origin_moment";
    public static final String NEO_SONIC_BARK = "mc_doggo_mod:sonic_bark_last";
    private static final String PAPER_BACKUP = "mc_doggo_mod:paper_transfer_backup";

    private static final int SECTOR = 4096;
    private static final long NBT_LIMIT = 64L * 1024 * 1024;

    private NativeDogTransfer() {}

    /** Each part but the tag is null if the save has none that can be read. */
    public record SavedDog(String profile, byte[] paperInventory, boolean dogTag, String originMoment, Long sonicBarkLast,
                           String problem) {
        private SavedDog withProblem(String problem) {
            return new SavedDog(profile, paperInventory, dogTag, originMoment, sonicBarkLast, problem);
        }
    }

    public record ChunkImport(Map<UUID, SavedDog> dogs, String problem, ChunkBackup backup) {}

    public record ChunkBackup(Path directory, byte[] embeddedRecord, byte[] embeddedExternal, String problem) {}

    public record PaperBackup(CompoundTag bukkit, String reason) {
        public static final MapCodec<PaperBackup> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                CompoundTag.CODEC.fieldOf("bukkit").forGetter(PaperBackup::bukkit),
                Codec.STRING.optionalFieldOf("reason", "Unreadable saved Paper transfer record")
                        .forGetter(PaperBackup::reason)
        ).apply(instance, PaperBackup::new));

        /** For a dog whose tag was taken off. A move back to Paper reads this record and would put the tag on again. */
        public PaperBackup withoutDogTag() {
            var rest = bukkit.copy();
            rest.remove(PAPER_DOG_TAG);
            return new PaperBackup(rest, reason);
        }
    }

    public static SavedDog fromPaper(CompoundTag paper) {
        if (!paper.contains(PAPER_PROFILE) && !paper.contains(PAPER_INVENTORY)
                && !paper.contains(PAPER_TRANSFER_ERROR)) {
            return null;
        }
        String profile = paper.getString(PAPER_PROFILE).orElse(null);
        byte[] items = paper.getByteArray(PAPER_INVENTORY).orElse(null);
        String problem = paper.getString(PAPER_TRANSFER_ERROR).orElse(null);
        problem = append(problem, profileProblem(profile, "Paper"));
        if (items == null && paper.contains(PAPER_INVENTORY)) {
            problem = append(problem, "Invalid Paper inventory array");
        }
        return new SavedDog(profile, items, paper.getBooleanOr(PAPER_DOG_TAG, false),
                paper.getString(PAPER_ORIGIN_MOMENT).orElse(null), paper.getLong(PAPER_SONIC_BARK).orElse(null), problem);
    }

    public static SavedDog fromNeoForge(CompoundTag entity, int dataVersion) {
        CompoundTag attachments = entity.getCompoundOrEmpty(NEO_DATA);
        CompoundTag paperBackup = attachments.getCompoundOrEmpty(PAPER_BACKUP);
        if (!attachments.contains(NEO_PROFILE) && !attachments.contains(NEO_INVENTORY)) {
            if (!paperBackup.isEmpty()) {
                return fromPaper(paperBackup.getCompoundOrEmpty("bukkit"));
            }
            return null;
        }
        String profile = attachments.getString(NEO_PROFILE)
                .or(() -> attachments.getCompoundOrEmpty(NEO_PROFILE).getString("value")).orElse(null);
        String problem = profileProblem(profile, "NeoForge");
        CompoundTag retained = paperBackup.getCompoundOrEmpty("bukkit");
        byte[] items = retained.getByteArray(PAPER_INVENTORY).orElse(null);
        if (retained.contains(PAPER_TRANSFER_ERROR) || (retained.contains(PAPER_INVENTORY) && items == null)) {
            problem = append(problem, paperBackup.getStringOr("reason", "Unreadable Paper transfer backup"));
        }
        if (attachments.contains(NEO_INVENTORY)) {
            try {
                CompoundTag inventory = attachments.getCompound(NEO_INVENTORY)
                        .orElseThrow(() -> new IOException("Invalid NeoForge inventory attachment"));
                items = encodePaperInventory(inventory, dataVersion);
            } catch (IOException | RuntimeException failure) {
                problem = append(problem, describe(failure));
            }
        }
        boolean dogTag = attachments.getCompoundOrEmpty(NEO_DOG_TAG).getBooleanOr("value", false);
        String originMoment = attachments.getCompoundOrEmpty(NEO_ORIGIN_MOMENT).getString("value").orElse(null);
        Long sonicBarkLast = attachments.getCompoundOrEmpty(NEO_SONIC_BARK).getLong("value").orElse(null);
        return new SavedDog(profile, items, dogTag, originMoment, sonicBarkLast, problem);
    }

    private static String profileProblem(String profile, String platform) {
        if (profile == null) {
            return "Missing " + platform + " profile string";
        }
        try {
            DogProfileCodec.decode(profile);
            return null;
        } catch (IllegalArgumentException failure) {
            return "Undecodable " + platform + " profile: " + describe(failure);
        }
    }

    public static String append(String first, String second) {
        return first == null ? second : second == null ? first : first + ". " + second;
    }

    private static String describe(Exception failure) {
        return failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
    }

    public static byte[] encodePaperInventory(CompoundTag inventory, int dataVersion) throws IOException {
        ListTag items = inventory.getList("items").orElseThrow(() -> new IOException("Missing NeoForge items"));
        if (items.size() != 2 || dataVersion <= 0) {
            throw new IOException("Invalid inventory slot count or missing world data version");
        }
        var bytes = new ByteArrayOutputStream();
        try (var output = new DataOutputStream(bytes)) {
            output.writeByte(1);
            output.writeInt(2);
            for (int slot = 0; slot < items.size(); slot++) {
                CompoundTag item = items.getCompound(slot)
                        .orElseThrow(() -> new IOException("Invalid NeoForge inventory item"));
                if (item.isEmpty()) {
                    output.writeInt(0);
                } else {
                    CompoundTag versioned = item.copy();
                    versioned.putInt("DataVersion", dataVersion);
                    var encoded = new ByteArrayOutputStream();
                    NbtIo.writeCompressed(versioned, encoded);
                    output.writeInt(encoded.size());
                    encoded.writeTo(output);
                }
            }
        }
        return bytes.toByteArray();
    }

    public static CompoundTag decodePaperInventory(byte[] bytes) throws IOException {
        var items = new ListTag();
        try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            if (input.readUnsignedByte() != 1 || input.readInt() != 2) {
                throw new IOException("Unknown Paper two-slot inventory format");
            }
            for (int slot = 0; slot < 2; slot++) {
                int length = input.readInt();
                if (length < 0 || length > input.available() || length > NBT_LIMIT) {
                    throw new IOException("Invalid Paper inventory item length");
                }
                if (length == 0) {
                    items.add(new CompoundTag());
                } else {
                    var item = NbtIo.readCompressed(new ByteArrayInputStream(input.readNBytes(length)),
                            NbtAccounter.create(NBT_LIMIT));
                    if (item.getString("id").isEmpty()) {
                        throw new IOException("Paper inventory item has no ID");
                    }
                    // Slot attachments store current Minecraft item NBT. Keep DataVersion until the target can upgrade it.
                    items.add(item);
                }
            }
            if (input.available() != 0) {
                throw new IOException("Unexpected trailing inventory data");
            }
        }
        var result = new CompoundTag();
        result.put("items", items);
        return result;
    }

    public static ChunkImport readNeoForgeChunk(Path dimension, int chunkX, int chunkZ,
                                                   Consumer<byte[]> validateInventory) {
        Path entities = dimension.resolve("entities");
        Path file = entities.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
        Path external = entities.resolve("c." + chunkX + "." + chunkZ + ".mcc");
        if (Files.notExists(file)) {
            return new ChunkImport(Map.of(), null, null);
        }

        byte[] record = null;
        var dogs = new HashMap<UUID, SavedDog>();
        String problem = null;
        try (var region = new RandomAccessFile(file.toFile(), "r")) {
            region.seek(((chunkX & 31) + (chunkZ & 31) * 32) * 4L);
            int location = region.readInt();
            if (location == 0) {
                return new ChunkImport(Map.of(), null, null);
            }
            long start = (long) (location >>> 8) * SECTOR;
            int sectors = location & 255;
            if (start < 2L * SECTOR || sectors == 0 || start + 5 > region.length()) {
                throw new IOException("Invalid Anvil entity sector");
            }
            region.seek(start);
            int length = region.readInt();
            if (length < 1 || length > sectors * SECTOR - 4 || start + 4 + length > region.length()) {
                throw new EOFException("Truncated Anvil entity record");
            }
            var packet = new byte[length + 4];
            ByteBuffer.wrap(packet).putInt(length);
            region.readFully(packet, 4, length);
            record = packet;

            int compression = Byte.toUnsignedInt(record[4]);
            CompoundTag chunk;
            if ((compression & 128) != 0) {
                if (length != 1) {
                    throw new IOException("Invalid external Anvil stream header");
                }
                chunk = readChunk(compression & 127, Files.newInputStream(external));
            } else {
                chunk = readChunk(compression, new ByteArrayInputStream(record, 5, length - 1));
            }
            int dataVersion = chunk.getIntOr("DataVersion", 0);
            for (var value : chunk.getListOrEmpty("Entities")) {
                if (value instanceof CompoundTag entity) {
                    problem = append(problem, collectWolves(entity, dataVersion, dogs, validateInventory));
                }
            }
        } catch (IOException | RuntimeException failure) {
            problem = describe(failure);
        }

        ChunkBackup backup = null;
        if (problem != null || dogs.values().stream().anyMatch(dog -> dog.problem() != null)) {
            backup = preserveChunk(dimension, chunkX, chunkZ, file, external, record);
        }
        return new ChunkImport(Map.copyOf(dogs), problem, backup);
    }

    private static ChunkBackup preserveChunk(Path dimension, int x, int z, Path file, Path external, byte[] packet) {
        boolean hasExternal = (packet == null || (packet[4] & 128) != 0) && Files.exists(external);
        try {
            Path folder = Files.createDirectories(dimension.resolve("doggo-transfer-backups"));
            Path backup = Files.createTempDirectory(folder, "chunk-" + x + "-" + z + "-");
            if (packet != null) {
                Files.write(backup.resolve("entity-record.bin"), packet);
            } else {
                Files.copy(file, backup.resolve(file.getFileName()));
            }
            if (hasExternal) {
                Files.copy(external, backup.resolve(external.getFileName()));
            }
            return new ChunkBackup(backup, null, null, null);
        } catch (IOException failure) {
            String problem = "Sidecar backup unavailable: " + describe(failure);
            try {
                byte[] source = packet == null ? boundedBackup(file) : packet;
                byte[] overflow = hasExternal ? boundedBackup(external) : null;
                return new ChunkBackup(null, source, overflow, problem);
            } catch (IOException fallback) {
                return new ChunkBackup(null, packet, null, append(problem,
                        "Could not also copy the source at " + file + ": " + describe(fallback)));
            }
        }
    }

    private static byte[] boundedBackup(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            byte[] bytes = input.readNBytes((int) NBT_LIMIT + 1);
            if (bytes.length > NBT_LIMIT) {
                throw new IOException("Entity backup is too large to embed");
            }
            return bytes;
        }
    }

    private static CompoundTag readChunk(int compression, InputStream raw) throws IOException {
        try (raw) {
            var format = RegionFileVersion.fromId(compression);
            if (format == null) {
                throw new IOException("Unsupported entity region compression " + compression);
            }
            try (var input = new DataInputStream(format.wrap(raw))) {
                return NbtIo.read(input, NbtAccounter.create(NBT_LIMIT));
            }
        }
    }

    private static String collectWolves(CompoundTag entity, int dataVersion, Map<UUID, SavedDog> result,
                                       Consumer<byte[]> validateInventory) {
        String problem = null;
        if ("minecraft:wolf".equals(entity.getStringOr("id", ""))) {
            SavedDog saved = fromNeoForge(entity, dataVersion);
            int[] id = entity.getIntArray("UUID").orElse(null);
            if (saved != null) {
                if (id == null || id.length != 4) {
                    problem = "A saved wolf has an unreadable UUID";
                } else {
                    if (saved.paperInventory() != null) {
                        try {
                            validateInventory.accept(saved.paperInventory());
                        } catch (RuntimeException failure) {
                            saved = saved.withProblem(
                                    append(saved.problem(), "Unreadable Paper items: " + describe(failure)));
                        }
                    }
                    result.put(new UUID(((long) id[0] << 32) | Integer.toUnsignedLong(id[1]),
                            ((long) id[2] << 32) | Integer.toUnsignedLong(id[3])), saved);
                }
            }
        }
        for (var value : entity.getListOrEmpty("Passengers")) {
            if (value instanceof CompoundTag passenger) {
                problem = append(problem, collectWolves(passenger, dataVersion, result, validateInventory));
            }
        }
        return problem;
    }
}
