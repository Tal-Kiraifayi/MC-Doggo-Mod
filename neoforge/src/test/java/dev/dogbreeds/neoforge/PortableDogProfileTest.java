package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.core.PortableDogProfile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

public final class PortableDogProfileTest {
    private static final String PAPER_V1 = "1|husky|COMPANION|husky|husky";
    private static final String NEOFORGE_V2 =
            "2|all_american_dog|SERVICE|poodle|husky|border_collie|TAMED_BEFORE_DOGGO";

    public static void main(String[] args) throws IOException {
        carriesNeverTaggedForeignRecord();
        transferThroughVanillaNbt("Paper to NeoForge", PAPER_V1);
        transferThroughVanillaNbt("NeoForge to Paper", NEOFORGE_V2);
        preservesConflictingAndInvalidProfiles();
        System.out.println("Portable dog profile checks passed in both directions.");
    }

    private static void carriesNeverTaggedForeignRecord() {
        var saved = new CompoundTag();
        var paper = new CompoundTag();
        paper.putString("mcdoggomod:profile", PAPER_V1);
        saved.put("BukkitValues", paper);
        var tags = new HashSet<>(saved.read("Tags", Codec.STRING.listOf()).orElseGet(java.util.List::of));
        var imported = new AtomicReference<String>();
        boolean found = PortableDogProfile.reconcile(tags, false, null, tags::add, imported::set, message -> {});
        check(found && PAPER_V1.equals(imported.get()), "Never-tagged Paper dog would silently reroll on NeoForge");
    }

    private static void transferThroughVanillaNbt(String direction, String source) throws IOException {
        var tags = new HashSet<>(Set.of("another_mod:tag"));
        var local = new AtomicReference<>(source);
        var warnings = new ArrayList<String>();
        check(PortableDogProfile.reconcile(tags, true, local.get(), tags::add, local::set, warnings::add),
                direction + ": expected an exported profile");

        var saved = new CompoundTag();
        saved.store("Tags", Codec.STRING.listOf(), tags.stream().toList());
        var bytes = new ByteArrayOutputStream();
        NbtIo.writeCompressed(saved, bytes);
        CompoundTag moved = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
        var destinationTags = new HashSet<>(moved.read("Tags", Codec.STRING.listOf()).orElseThrow());

        var imported = new AtomicReference<String>();
        check(PortableDogProfile.reconcile(destinationTags, false, null, destinationTags::add,
                imported::set, warnings::add), direction + ": expected an imported profile");
        check(source.equals(imported.get()), direction + ": expected byte-for-byte preservation");
        check(DogProfileCodec.decode(source).equals(DogProfileCodec.decode(imported.get())),
                direction + ": expected the same breed, role, trait sources and origin");
        check(destinationTags.equals(tags) && warnings.isEmpty(), direction + ": changed tags or reported failure");
    }

    private static void preservesConflictingAndInvalidProfiles() {
        var warnings = new ArrayList<String>();
        var local = new AtomicReference<>(PAPER_V1);
        var conflictingTags = new HashSet<>(Set.of("mc_doggo_mod:profile=" + NEOFORGE_V2));
        check(PortableDogProfile.reconcile(conflictingTags, true, local.get(), conflictingTags::add,
                local::set, warnings::add), "A conflict must suppress new assignment");
        check(PAPER_V1.equals(local.get()) && conflictingTags.size() == 1 && warnings.size() == 1,
                "Conflicts must be reported without replacing either value");

        local.set(null);
        var invalidTags = new HashSet<>(Set.of("mc_doggo_mod:profile=invalid"));
        check(PortableDogProfile.reconcile(invalidTags, false, null, invalidTags::add,
                local::set, warnings::add), "An invalid portable profile must suppress new assignment");
        check(local.get() == null && invalidTags.contains("mc_doggo_mod:profile=invalid") && warnings.size() == 2,
                "Invalid profiles must stay available for diagnosis");

        check(PortableDogProfile.reconcile(Set.of(), true, PAPER_V1, ignored -> false,
                local::set, warnings::add), "A full tag set must preserve the native profile");
        check(local.get() == null && warnings.size() == 3, "A failed export must be reported");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
