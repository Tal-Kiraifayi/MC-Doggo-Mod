package dev.dogbreeds.neoforge;

import com.mojang.logging.LogUtils;
import dev.dogbreeds.core.DogInventoryAccess;
import dev.dogbreeds.core.DogInventoryRecovery;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.slf4j.Logger;

final class NeoForgeDogInventory {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int DISPLAY_SLOTS = 5;
    private final Supplier<AttachmentType<List<ItemStack>>> storage;
    private final Function<Wolf, String> profile;
    private final Map<UUID, Wolf> removed = new HashMap<>();
    private final List<DogInventoryRecovery> recovery = new ArrayList<>();

    NeoForgeDogInventory(Supplier<AttachmentType<List<ItemStack>>> storage, Function<Wolf, String> profile) {
        this.storage = storage;
        this.profile = profile;
    }

    void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Wolf wolf) || !(event.getEntity() instanceof ServerPlayer player)
                || event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()
                || !event.getItemStack().isEmpty() || !DogInventoryAccess.hasBringIt(profile.apply(wolf))) {
            return;
        }

        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        event.setCanceled(true);
        if (canUse(wolf, player)) {
            var container = prepareMenu(wolf);
            if (container != null) {
                player.openMenu(new SimpleMenuProvider(
                        (id, inventory, owner) -> new HopperMenu(id, inventory, container) {
                            @Override
                            public ItemStack quickMoveStack(Player player, int slot) {
                                return DogInventoryAccess.isDogSlot(slot)
                                        ? super.quickMoveStack(player, slot) : ItemStack.EMPTY;
                            }
                        }, Component.literal("Bring It")));
            }
        }
    }

    private boolean canUse(Wolf wolf, Player player) {
        var owner = wolf.getOwnerReference();
        return wolf.isAlive() && wolf.isTame() && player.level() == wolf.level()
                && player.distanceToSqr(wolf) <= 64
                && DogInventoryAccess.canOpen(owner == null ? null : owner.getUUID(), player.getUUID(),
                        profile.apply(wolf));
    }

    private DogContainer prepareMenu(Wolf wolf) {
        var backup = DoggoMod.paperTransferBackup(wolf);
        if (backup != null) {
            LOGGER.warn("Wolf {}: Bring It unavailable: {}. Recovery data: mc_doggo_mod:paper_transfer_backup",
                    wolf.getUUID(), backup.reason());
            return null;
        }
        return new DogContainer(wolf);
    }

    void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Wolf wolf
                && (wolf.getRemovalReason() == Entity.RemovalReason.KILLED
                    || wolf.getRemovalReason() == Entity.RemovalReason.DISCARDED)
                && (wolf.hasData(storage) || DoggoMod.paperTransferBackup(wolf) != null)) {
            removed.putIfAbsent(wolf.getUUID(), wolf);
        }
    }

    void flush(MinecraftServer server) {
        for (Wolf wolf : List.copyOf(removed.values())) {
            if (wolf.level() instanceof ServerLevel level && level.getServer() == server) {
                removed.remove(wolf.getUUID(), wolf);
                settle(wolf, level);
            }
        }
        recovery.removeIf(this::archive);
    }

    private void settle(Wolf wolf, ServerLevel level) {
        var backup = DoggoMod.paperTransferBackup(wolf);
        if (backup != null) {
            var raw = new CompoundTag();
            raw.put(NativeDogTransfer.PAPER_DATA, backup.bukkit().copy());
            raw.putString("reason", backup.reason());
            if (wolf.hasData(storage)) {
                saveItems(raw, wolf.getData(storage), level);
            }
            recover(wolf, level, raw, "Unreadable Bring It data (NeoForge transfer backup)");
            return;
        }
        if (!wolf.hasData(storage)) {
            return;
        }
        List<ItemStack> items = wolf.getData(storage);
        var rejected = new ArrayList<ItemStack>(DogInventoryAccess.SLOTS);
        for (ItemStack item : items) {
            if (item.isEmpty()) {
                rejected.add(ItemStack.EMPTY);
                continue;
            }
            var drop = new ItemEntity(level, wolf.getX(), wolf.getY(), wolf.getZ(), item.copy());
            drop.setDefaultPickUpDelay();
            rejected.add(level.addFreshEntity(drop) ? ItemStack.EMPTY : item.copy());
        }
        if (rejected.stream().anyMatch(item -> !item.isEmpty())) {
            var raw = new CompoundTag();
            saveItems(raw, rejected, level);
            recover(wolf, level, raw, "Item spawn rejected (NeoForge two-slot NBT)");
        }
        wolf.removeData(storage);
    }

    private static void saveItems(CompoundTag raw, List<ItemStack> items, ServerLevel level) {
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        raw.store("items", ItemStack.OPTIONAL_CODEC.listOf(), ops, items);
    }

    private void recover(Wolf wolf, ServerLevel level, CompoundTag raw, String reason) {
        try {
            var bytes = new ByteArrayOutputStream();
            NbtIo.writeCompressed(raw, bytes);
            recovery.add(new DogInventoryRecovery(level.getServer().getWorldPath(LevelResource.ROOT),
                    wolf.getUUID(), bytes.toByteArray(), reason));
        } catch (IOException failure) {
            LOGGER.error("Wolf {}: could not encode Bring It recovery data", wolf.getUUID(), failure);
        }
    }

    private boolean archive(DogInventoryRecovery record) {
        try {
            LOGGER.warn("Wolf {}: {}. Recovery data: {}", record.wolfId(), record.reason(), record.save());
            return true;
        } catch (IOException failure) {
            LOGGER.error("Wolf {}: cannot write Bring It recovery data under {}",
                    record.wolfId(), record.world(), failure);
            return false;
        }
    }

    private final class DogContainer extends SimpleContainer {
        private final Wolf wolf;
        private boolean loading = true;

        private DogContainer(Wolf wolf) {
            super(DISPLAY_SLOTS);
            this.wolf = wolf;
            if (wolf.hasData(storage)) {
                List<ItemStack> items = wolf.getData(storage);
                for (int slot = 0; slot < DogInventoryAccess.SLOTS; slot++) {
                    setItem(slot, items.get(slot).copy());
                }
            }
            loading = false;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack item) {
            return DogInventoryAccess.isDogSlot(slot);
        }

        @Override
        public boolean stillValid(Player player) {
            return canUse(wolf, player);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading && (!wolf.isRemoved() || removed.get(wolf.getUUID()) == wolf)) {
                wolf.setData(storage, List.of(getItem(0).copy(), getItem(1).copy()));
            }
        }
    }
}
