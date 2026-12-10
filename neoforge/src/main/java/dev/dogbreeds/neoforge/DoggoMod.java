package dev.dogbreeds.neoforge;

import com.mojang.logging.LogUtils;
import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.core.PortableDogProfile;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

    private static final Supplier<AttachmentType<List<ItemStack>>> DOG_INVENTORY = ATTACHMENTS.register(
            "bring_it", () -> AttachmentType.builder(() -> List.of(ItemStack.EMPTY, ItemStack.EMPTY))
                    .serialize(NeoForgeDogInventory.STORAGE_CODEC).build());

    private final DogInitializer initializer = new DogInitializer();
    private final Queue<Assignment> pending = new ArrayDeque<>();

    public DoggoMod(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        var inventory = new NeoForgeDogInventory(DOG_INVENTORY, wolf -> wolf.hasData(PROFILE) ? wolf.getData(PROFILE) : null);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, inventory::onInteract);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, inventory::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onLoad);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onTame);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBirth);
        NeoForge.EVENT_BUS.addListener(this::afterTick);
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

    private void assign(Wolf wolf, DogOrigin origin) {
        if (!wolf.isTame()) {
            return;
        }
        boolean hasProfile = wolf.hasData(PROFILE);
        boolean hasSavedProfile = reconcileProfile(wolf, hasProfile, hasProfile ? wolf.getData(PROFILE) : null);
        Optional.ofNullable(wolf.get(DataComponents.WOLF_VARIANT)).flatMap(Holder::unwrapKey).flatMap(key ->
                initializer.initialize(key.identifier().toString(), origin, true, hasSavedProfile,
                        ThreadLocalRandom.current()))
                .ifPresent(profile -> {
                    String encoded = DogProfileCodec.encode(profile);
                    wolf.setData(PROFILE, encoded);
                    reconcileProfile(wolf, true, encoded);
                    if (wolf.getOwner() instanceof ServerPlayer owner) {
                        owner.sendOverlayMessage(Component.literal(initializer.assignmentMessage(profile)));
                    }
                });
    }

    private boolean reconcileProfile(Wolf wolf, boolean hasProfile, String local) {
        return PortableDogProfile.reconcile(wolf.entityTags(), hasProfile, local, wolf::addTag,
                profile -> wolf.setData(PROFILE, profile),
                problem -> LOGGER.warn("Wolf {}: {}", wolf.getUUID(), problem));
    }

    private record Assignment(Supplier<? extends Entity> entity, DogOrigin origin) {}
}
