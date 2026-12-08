package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogProfileCodec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;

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
        System.out.println("NeoForge v0.2.0 attachment migration checks passed.");
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
