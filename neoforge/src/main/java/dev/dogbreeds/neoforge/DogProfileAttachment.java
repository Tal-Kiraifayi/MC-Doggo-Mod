package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.dogbreeds.core.DogProfileCodec;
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

    @SuppressWarnings("deprecation")
    public static Optional<ValueInput> upgradeLegacyInput(
            ValueInput input, String attachmentsKey, UUID wolfId, Consumer<String> warn) {
        return input.read(attachmentsKey, CompoundTag.CODEC).flatMap(attachments ->
                upgradeLegacy(attachments).map(migrated -> {
                    var reporter = new MigrationReporter("Wolf " + wolfId + " legacy " + attachmentsKey, warn);
                    checkLegacyProfile(attachments.getString(KEY).orElseThrow(), reporter);
                    return TagValueInput.create(reporter, input.lookup(), migrated);
                }));
    }

    private static void checkLegacyProfile(String profile, ProblemReporter reporter) {
        try {
            DogProfileCodec.decode(profile);
        } catch (IllegalArgumentException exception) {
            reporter.forChild(new ProblemReporter.FieldPathElement(KEY)).report(
                    new MigrationWarning("Unusable Doggo profile (stored value retained): " + exception.getMessage()));
        }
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

    private record MigrationWarning(String description) implements ProblemReporter.Problem {
        @Override
        public boolean isError() {
            return false;
        }
    }

    private record MigrationReporter(String path, Consumer<String> warn) implements ProblemReporter {
        @Override
        public ProblemReporter forChild(PathElement child) {
            return new MigrationReporter(path + child.get(), warn);
        }

        @Override
        public void report(Problem problem) {
            warn.accept(path + ": " + problem.description());
        }
    }
}
