package dev.dogbreeds.transfer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;

/** Minecraft NBT shared by both adapters. This class has no loader-specific dependencies. */
public final class NativeDogTransfer {
    public static final String PAPER_DATA = "BukkitValues";
    public static final String PAPER_PROFILE = "mcdoggomod:profile";
    public static final String PAPER_INVENTORY = "mcdoggomod:bring_it";
    public static final String NEO_DATA = "neoforge:attachments";
    public static final String NEO_PROFILE = "mc_doggo_mod:profile";
    public static final String NEO_INVENTORY = "mc_doggo_mod:bring_it";
    private static final String PAPER_BACKUP = "mc_doggo_mod:paper_transfer_backup";

    private static final int SECTOR = 4096;
    private static final long NBT_LIMIT = 64L * 1024 * 1024;

    private NativeDogTransfer() {}

    public record SavedDog(String profile, byte[] paperInventory) {}

    public static SavedDog fromPaper(CompoundTag entity) throws IOException {
        CompoundTag paper = entity.getCompoundOrEmpty(PAPER_DATA);
        if (!paper.contains(PAPER_PROFILE) && !paper.contains(PAPER_INVENTORY)) {
            return null;
        }
        String profile = paper.getString(PAPER_PROFILE).orElseThrow(() -> new IOException("Missing Paper profile string"));
        byte[] items = paper.contains(PAPER_INVENTORY)
                ? paper.getByteArray(PAPER_INVENTORY).orElseThrow(() -> new IOException("Invalid Paper inventory array"))
                : null;
        return new SavedDog(profile, items);
    }

    public static SavedDog fromNeoForge(CompoundTag entity, int dataVersion) throws IOException {
        CompoundTag attachments = entity.getCompoundOrEmpty(NEO_DATA);
        CompoundTag paperBackup = attachments.getCompoundOrEmpty(PAPER_BACKUP).getCompoundOrEmpty("bukkit");
        if (!attachments.contains(NEO_PROFILE) && !attachments.contains(NEO_INVENTORY)) {
            if (!paperBackup.isEmpty()) {
                CompoundTag saved = new CompoundTag();
                saved.put(PAPER_DATA, paperBackup);
                return fromPaper(saved);
            }
            return null;
        }
        String profile = attachments.getString(NEO_PROFILE)
                .or(() -> attachments.getCompoundOrEmpty(NEO_PROFILE).getString("value"))
                .orElseThrow(() -> new IOException("Missing NeoForge profile string"));
        byte[] items = paperBackup.getByteArray(PAPER_INVENTORY).orElse(null);
        if (attachments.contains(NEO_INVENTORY)) {
            CompoundTag inventory = attachments.getCompound(NEO_INVENTORY)
                    .orElseThrow(() -> new IOException("Invalid NeoForge inventory attachment"));
            items = encodePaperInventory(inventory, dataVersion);
        }
        return new SavedDog(profile, items);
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

    public static Map<UUID, SavedDog> readNeoForgeChunk(Path dimension, int chunkX, int chunkZ) throws IOException {
        Path entities = dimension.resolve("entities");
        Path file = entities.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
        if (Files.notExists(file)) {
            return Map.of();
        }
        CompoundTag chunk;
        try (var region = new RandomAccessFile(file.toFile(), "r")) {
            region.seek(((chunkX & 31) + (chunkZ & 31) * 32) * 4L);
            int location = region.readInt();
            if (location == 0) {
                return Map.of();
            }
            long start = (long) (location >>> 8) * SECTOR;
            int sectors = location & 255;
            if (start < 2L * SECTOR || sectors == 0 || start + 5 > region.length()) {
                throw new IOException("Invalid Anvil entity sector");
            }
            region.seek(start);
            int length = region.readInt();
            int compression = region.readUnsignedByte();
            if ((compression & 128) != 0) {
                if (length != 1) {
                    throw new IOException("Invalid external Anvil stream header");
                }
                chunk = readChunk(compression & 127, Files.newInputStream(
                        entities.resolve("c." + chunkX + "." + chunkZ + ".mcc")));
            } else {
                if (length < 1 || length > sectors * SECTOR - 4 || start + 4 + length > region.length()) {
                    throw new EOFException("Truncated Anvil entity record");
                }
                var bytes = new byte[length - 1];
                region.readFully(bytes);
                chunk = readChunk(compression, new ByteArrayInputStream(bytes));
            }
        }
        var result = new HashMap<UUID, SavedDog>();
        int dataVersion = chunk.getIntOr("DataVersion", 0);
        for (var value : chunk.getListOrEmpty("Entities")) {
            if (value instanceof CompoundTag entity) {
                collectWolves(entity, dataVersion, result);
            }
        }
        return result;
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

    private static void collectWolves(CompoundTag entity, int dataVersion, Map<UUID, SavedDog> result)
            throws IOException {
        if ("minecraft:wolf".equals(entity.getStringOr("id", ""))) {
            SavedDog saved = fromNeoForge(entity, dataVersion);
            if (saved != null) {
                int[] id = entity.getIntArray("UUID").orElseThrow(() -> new IOException("Missing saved wolf UUID"));
                if (id.length != 4) {
                    throw new IOException("Invalid saved wolf UUID");
                }
                result.put(new UUID(((long) id[0] << 32) | Integer.toUnsignedLong(id[1]),
                        ((long) id[2] << 32) | Integer.toUnsignedLong(id[3])), saved);
            }
        }
        for (var value : entity.getListOrEmpty("Passengers")) {
            if (value instanceof CompoundTag passenger) {
                collectWolves(passenger, dataVersion, result);
            }
        }
    }
}
