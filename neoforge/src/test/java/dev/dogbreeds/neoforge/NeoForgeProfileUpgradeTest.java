package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import dev.dogbreeds.core.DogProfileCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.attachment.AttachmentHolder;

public final class NeoForgeProfileUpgradeTest {
    public static void main(String[] args) {
        String key = "mc_doggo_mod:profile";
        String profile = "1|all_american_dog|WORKING|border_collie|poodle|husky|bernese_mountain_dog";
        var legacy = new CompoundTag();
        legacy.putString(key, profile);
        legacy.putString("other_mod:attachment", "keep me");

        var migrated = DogProfileAttachment.upgradeLegacy(legacy).orElseThrow();
        String loaded = DogProfileAttachment.CODEC.codec().parse(NbtOps.INSTANCE, migrated.get(key)).getOrThrow();

        equal(key, DogProfileAttachment.KEY);
        equal(profile, loaded);
        equal(profile, DogProfileCodec.encode(DogProfileCodec.decode(loaded)));
        equal(legacy.get("other_mod:attachment"), migrated.get("other_mod:attachment"));
        equal(profile, legacy.getString(key).orElseThrow());
        equal(true, DogProfileAttachment.upgradeLegacy(migrated).isEmpty());
        equal(true, DogProfileAttachment.upgradeLegacy(new CompoundTag()).isEmpty());
        migratedInputReportsReadFailures(profile);
        malformedLegacyProfileIsReported();
        System.out.println("NeoForge v0.2.0 attachment migration checks passed.");
    }

    private static void migratedInputReportsReadFailures(String profile) {
        var wolfId = UUID.fromString("5c68039d-cf7b-4a24-97cc-f2b021d1bb2b");
        var warnings = new ArrayList<String>();
        var upgraded = upgradeLegacyInput(wolfId, profile, warnings);
        var dogData = upgraded.rawChildOrEmpty(DogProfileAttachment.KEY);
        equal(profile, dogData.read(DogProfileAttachment.CODEC).orElseThrow());
        equal(true, warnings.isEmpty());

        // Exercise ValueInput's failure reporter by reading the stored string with an incompatible codec.
        equal(true, dogData.read("value", Codec.INT).isEmpty());
        equal(1, warnings.size());
        String warning = warnings.getFirst();
        if (!warning.contains(wolfId.toString()) || !warning.contains(DogProfileAttachment.KEY)
                || !warning.contains("value") || !warning.contains("Not a number")) {
            throw new AssertionError("Missing read failure context: " + warning);
        }
    }

    private static void malformedLegacyProfileIsReported() {
        var wolfId = UUID.fromString("42eb7466-7f5b-47f4-9fbe-5a3fd2078d1c");
        var warnings = new ArrayList<String>();
        String brokenProfile = "9|husky|COMPANION|husky|husky";
        var upgraded = upgradeLegacyInput(wolfId, brokenProfile, warnings);
        String loaded = upgraded.rawChildOrEmpty(DogProfileAttachment.KEY)
                .read(DogProfileAttachment.CODEC).orElseThrow();
        equal(brokenProfile, loaded);

        try {
            DogProfileCodec.decode(loaded);
            throw new AssertionError("The malformed legacy profile unexpectedly decoded");
        } catch (IllegalArgumentException exception) {
            if (warnings.stream().noneMatch(warning -> warning.contains(wolfId.toString())
                    && warning.contains(DogProfileAttachment.KEY)
                    && warning.contains(exception.getMessage()))) {
                throw new AssertionError("Legacy Doggo profile was unusable without a warning for wolf "
                        + wolfId + ": " + exception.getMessage(), exception);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private static ValueInput upgradeLegacyInput(UUID wolfId, String profile, List<String> warnings) {
        var entity = new CompoundTag();
        var attachments = new CompoundTag();
        attachments.putString(DogProfileAttachment.KEY, profile);
        entity.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        var input = TagValueInput.create(
                ProblemReporter.DISCARDING, HolderLookup.Provider.create(Stream.empty()), entity);
        return DogProfileAttachment.upgradeLegacyInput(input, AttachmentHolder.ATTACHMENTS_NBT_KEY,
                wolfId, warnings::add).orElseThrow();
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
