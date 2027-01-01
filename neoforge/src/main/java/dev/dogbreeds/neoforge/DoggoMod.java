package dev.dogbreeds.neoforge;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogMoment;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.core.UnusableProfileReporter;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@Mod(DoggoMod.MOD_ID)
public final class DoggoMod {
    public static final String MOD_ID = "mc_doggo_mod";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);
    private static final Supplier<AttachmentType<String>> PROFILE = ATTACHMENTS.register(
            DogProfileAttachment.PATH, () -> AttachmentType.builder(() -> "")
                    .serialize(DogProfileAttachment.CODEC).build());

    private static final int SLOT_COUNT = 2;
    static final Supplier<AttachmentType<List<ItemStack>>> DOG_INVENTORY = ATTACHMENTS.register(
            "bring_it", () -> AttachmentType.builder(() -> List.of(ItemStack.EMPTY, ItemStack.EMPTY))
                    .serialize(ItemStack.OPTIONAL_CODEC.listOf(SLOT_COUNT, SLOT_COUNT).fieldOf("items")).build());
    private static final Supplier<AttachmentType<NativeDogTransfer.PaperBackup>> UNREADABLE_PAPER_DATA = ATTACHMENTS.register(
            "paper_transfer_backup", () -> AttachmentType.builder(
                            () -> new NativeDogTransfer.PaperBackup(new CompoundTag(), "Unreadable Paper transfer data"))
                    .serialize(NativeDogTransfer.PaperBackup.CODEC).build());

    private static final Supplier<AttachmentType<Boolean>> DOG_TAG = ATTACHMENTS.register(
            "dog_tag", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("value")).build());
    private static final Supplier<AttachmentType<String>> ORIGIN_MOMENT = ATTACHMENTS.register(
            "origin_moment", () -> AttachmentType.builder(() -> "").serialize(Codec.STRING.fieldOf("value")).build());

    private static final Supplier<AttachmentType<Long>> SONIC_BARK_LAST = ATTACHMENTS.register(
            "sonic_bark_last", () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("value")).build());

    private final DogInitializer initializer = new DogInitializer();
    private final UnusableProfileReporter unusableProfiles = new UnusableProfileReporter();
    private final Queue<Assignment> pending = new ArrayDeque<>();
    private final NeoForgeDogTag dogTag = new NeoForgeDogTag(DOG_TAG, DoggoMod::savedProfile,
            DoggoMod::savedOriginMoment);
    private final NeoForgeDogLooks looks = new NeoForgeDogLooks(DoggoMod::savedProfile, SONIC_BARK_LAST);
    private final NeoForgeDogSize size = new NeoForgeDogSize(DoggoMod::savedProfile);
    private final NeoForgeDogQuirks quirks = new NeoForgeDogQuirks(DoggoMod::savedProfile);

    public DoggoMod(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        var inventory = new NeoForgeDogInventory(DOG_INVENTORY, DoggoMod::savedProfile);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, inventory::onInteract);
        NeoForge.EVENT_BUS.addListener(inventory::onLeave);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> inventory.flush(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> inventory.flush(event.getServer()));
        // Early, so that a mod that caps, changes or cancels damage at the normal order has the last word.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, new NeoForgeDogBite(DoggoMod::savedProfile)::onBite);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, new NeoForgeDogBreath(DoggoMod::savedProfile)::onBreathe);
        // Last, so that a dog that a mod keeps out of the world is not on the list.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, looks::onJoin);
        NeoForge.EVENT_BUS.addListener(looks::afterTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, size::onJoin);
        NeoForge.EVENT_BUS.addListener(size::afterTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, quirks::onJoin);
        NeoForge.EVENT_BUS.addListener(quirks::afterTick);
        NeoForge.EVENT_BUS.addListener(quirks::onStopped);
        NeoForge.EVENT_BUS.addListener(new NeoForgeBedGuard(DoggoMod::savedProfile)::afterTick);
        // Last, so that a mod that protects dogs has cancelled the interaction before a tag is used up.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, dogTag::onInteract);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, dogTag::onSwapHands);
        // Late, as on Paper, so that a mod that clears the drops of a dog does not take the memorial along.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, dogTag::onDrops);
        NeoForge.EVENT_BUS.addListener(dogTag::onLogin);
        NeoForge.EVENT_BUS.addListener(dogTag::onLogout);
        NeoForge.EVENT_BUS.addListener(dogTag::afterTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onLoad);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onTame);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBirth);
        NeoForge.EVENT_BUS.addListener(this::afterTick);
    }

    private static String savedProfile(Wolf wolf) {
        return wolf.hasData(PROFILE) ? wolf.getData(PROFILE) : null;
    }

    private static String savedOriginMoment(Wolf wolf) {
        return wolf.hasData(ORIGIN_MOMENT) ? wolf.getData(ORIGIN_MOMENT) : null;
    }

    /** The Overworld's clock everywhere: the Nether has none, and the End has one of its own. */
    static DogMoment momentOf(Wolf wolf) {
        var place = wolf.blockPosition();
        return new DogMoment(wolf.level().getOverworldClockTime(), place.getX(), place.getY(), place.getZ(),
                wolf.level().dimension().identifier().toString());
    }

    private void onLoad(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel() instanceof ServerLevel
                && event.getEntity() instanceof Wolf wolf && wolf.isTame()) {
            pending.add(new Assignment(() -> event.isCanceled() ? null : wolf, DogOrigin.TAMED_BEFORE_DOGGO));
        }
    }

    private void onTame(AnimalTameEvent event) {
        if (event.getAnimal() instanceof Wolf wolf && wolf.level() instanceof ServerLevel) {
            pending.add(new Assignment(() -> event.isCanceled() ? null : wolf, DogOrigin.TAMED));
        }
    }

    private void onBirth(BabyEntitySpawnEvent event) {
        if (event.getParentA() instanceof Wolf parent && parent.level() instanceof ServerLevel) {
            pending.add(new Assignment(() -> event.isCanceled() ? null : event.getChild(), DogOrigin.BORN));
        }
    }

    private void afterTick(ServerTickEvent.Post event) {
        for (Assignment candidate; (candidate = pending.poll()) != null; ) {
            if (candidate.entity().get() instanceof Wolf wolf && wolf.level() instanceof ServerLevel level
                    && level.getServer() == event.getServer() && level.getEntity(wolf.getUUID()) == wolf
                    && wolf.isAlive()) {
                assign(wolf, candidate.origin());
            }
        }
    }

    static NativeDogTransfer.PaperBackup paperTransferBackup(Wolf wolf) {
        return wolf.hasData(UNREADABLE_PAPER_DATA) ? wolf.getData(UNREADABLE_PAPER_DATA) : null;
    }

    static void removeDogTagFromBackup(Wolf wolf) {
        if (wolf.hasData(UNREADABLE_PAPER_DATA)) {
            wolf.setData(UNREADABLE_PAPER_DATA, wolf.getData(UNREADABLE_PAPER_DATA).withoutDogTag());
        }
    }

    public static void recoverPaperData(Wolf wolf, CompoundTag paperData) {
        if (wolf.hasData(UNREADABLE_PAPER_DATA)) {
            reportPaperTransferFailure(wolf, wolf.getData(UNREADABLE_PAPER_DATA));
            return;
        }
        if (wolf.hasData(PROFILE) || paperData == null) {
            return;
        }
        var saved = NativeDogTransfer.fromPaper(paperData);
        if (saved == null) {
            return;
        }

        String problem = saved.problem();
        if (saved.profile() != null) {
            wolf.setData(PROFILE, saved.profile());
        }
        if (saved.paperInventory() != null && !wolf.hasData(DOG_INVENTORY)) {
            try {
                wolf.setData(DOG_INVENTORY, readPaperItems(wolf, saved.paperInventory()));
            } catch (IOException | RuntimeException failure) {
                String reason = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
                problem = NativeDogTransfer.append(problem, "Unreadable Paper items: " + reason);
            }
        }
        if (saved.dogTag()) {
            wolf.setData(DOG_TAG, true);
        }
        if (saved.originMoment() != null) {
            wolf.setData(ORIGIN_MOMENT, saved.originMoment());
        }
        if (saved.sonicBarkLast() != null) {
            wolf.setData(SONIC_BARK_LAST, saved.sonicBarkLast());
        }
        if (problem != null) {
            var backup = new NativeDogTransfer.PaperBackup(paperData.copy(), problem);
            wolf.setData(UNREADABLE_PAPER_DATA, backup);
            reportPaperTransferFailure(wolf, backup);
        }
    }

    private static List<ItemStack> readPaperItems(Wolf wolf, byte[] bytes) throws IOException {
        var tags = NativeDogTransfer.decodePaperInventory(bytes).getListOrEmpty("items");
        var ops = wolf.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var items = new ArrayList<ItemStack>(SLOT_COUNT);
        int current = SharedConstants.getCurrentVersion().dataVersion().version();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            var item = tags.getCompoundOrEmpty(slot);
            if (item.isEmpty()) {
                items.add(ItemStack.EMPTY);
                continue;
            }
            int version = item.getIntOr("DataVersion", 0);
            if (version <= 0 || version > current) {
                throw new IOException("Unsupported Paper item data version " + version);
            }
            var fixed = DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, item), version, current);
            items.add(ItemStack.CODEC.parse(ops, fixed.getValue()).getOrThrow());
        }
        return List.copyOf(items);
    }

    private static void reportPaperTransferFailure(Wolf wolf, NativeDogTransfer.PaperBackup backup) {
        LOGGER.warn("Wolf {}: Doggo transfer: {}. Recovery data: mc_doggo_mod:paper_transfer_backup attachment",
                wolf.getUUID(), backup.reason());
    }

    private void assign(Wolf wolf, DogOrigin origin) {
        boolean hasSavedProfile = wolf.hasData(PROFILE) || wolf.hasData(UNREADABLE_PAPER_DATA);
        if (wolf.hasData(PROFILE)) {
            unusableProfiles.checkSavedProfile(wolf.getUUID(), wolf.getData(PROFILE), LOGGER::warn);
        }
        Optional.ofNullable(wolf.get(DataComponents.WOLF_VARIANT)).flatMap(Holder::unwrapKey).flatMap(key ->
                initializer.initialize(key.identifier().toString(), origin, wolf.isTame(), hasSavedProfile,
                        ThreadLocalRandom.current()))
                .ifPresent(profile -> {
                    wolf.setData(PROFILE, DogProfileCodec.encode(profile));
                    if (origin.hasMoment()) {
                        wolf.setData(ORIGIN_MOMENT, momentOf(wolf).encode());
                    }
                    looks.add(wolf);
                    size.add(wolf);
                    quirks.add(wolf);
                    if (wolf.getOwner() instanceof ServerPlayer owner) {
                        dogTag.sendMessage(owner, initializer.assignmentMessage(profile));
                    }
                });
    }

    private record Assignment(Supplier<? extends Entity> entity, DogOrigin origin) {}
}
