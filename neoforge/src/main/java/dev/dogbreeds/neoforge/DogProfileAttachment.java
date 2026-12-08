package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;

public final class DogProfileAttachment {
    static final String PATH = "profile";
    static final String KEY = DoggoMod.MOD_ID + ":" + PATH;
    private static final String VALUE_FIELD = "value";
    static final MapCodec<String> CODEC = Codec.STRING.fieldOf(VALUE_FIELD);

    private DogProfileAttachment() {}

    /** NeoForge 21.1 saved the profile as a scalar. NeoForge 26.3 reads a compound at the same key. */
    public static Optional<CompoundTag> upgradeLegacy(CompoundTag attachments) {
        if (!(attachments.get(KEY) instanceof StringTag legacy)) {
            return Optional.empty();
        }
        var profile = new CompoundTag();
        profile.putString(VALUE_FIELD, legacy.value());
        var migrated = attachments.copy();
        migrated.put(KEY, profile);
        return Optional.of(migrated);
    }
}
