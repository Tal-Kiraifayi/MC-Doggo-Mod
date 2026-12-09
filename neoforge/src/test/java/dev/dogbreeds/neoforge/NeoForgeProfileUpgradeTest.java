package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogProfileCodec;
import java.util.ArrayList;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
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
        malformedLegacyProfileIsReported();
        System.out.println("NeoForge v0.2.0 attachment migration checks passed.");
    }

    private static void malformedLegacyProfileIsReported() {
        var wolfId = UUID.fromString("42eb7466-7f5b-47f4-9fbe-5a3fd2078d1c");
        var warnings = new ArrayList<String>();
        var entity = new CompoundTag();
        var attachments = new CompoundTag();
        String brokenProfile = "9|husky|COMPANION|husky|husky";
        attachments.putString(DogProfileAttachment.KEY, brokenProfile);
        entity.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        var input = TagValueInput.create(ProblemReporter.DISCARDING, HolderLookup.Provider.create(Stream.empty()), entity);

        var upgraded = DogProfileAttachment.upgradeLegacyInput(
                input, AttachmentHolder.ATTACHMENTS_NBT_KEY, wolfId, warnings::add).orElseThrow();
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

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
