package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;

public final class DogProfileAttachment {
    static final String PATH = "profile";
    static final String KEY = DoggoMod.MOD_ID + ":" + PATH;
    private static final String VALUE_FIELD = "value";
    static final MapCodec<String> CODEC = Codec.STRING.fieldOf(VALUE_FIELD);

    private DogProfileAttachment() {}

    public static Optional<ValueInput> upgradeLegacyInput(
            ValueInput input, String attachmentsKey, UUID wolfId, Consumer<String> warn) {
        return input.read(attachmentsKey, CompoundTag.CODEC)
                .flatMap(DogProfileAttachment::upgradeLegacy)
                .map(migrated -> TagValueInput.create(ProblemReporter.DISCARDING, input.lookup(), migrated));
    }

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
