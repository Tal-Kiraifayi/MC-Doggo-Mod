package dev.dogbreeds.neoforge;

import com.mojang.serialization.MapCodec;
import dev.dogbreeds.core.DogInventoryAccess;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class NeoForgeDogInventory {
    static final MapCodec<List<ItemStack>> STORAGE_CODEC =
            ItemStack.OPTIONAL_CODEC.listOf(DogInventoryAccess.SLOTS, DogInventoryAccess.SLOTS).fieldOf("items");
    private static final int DISPLAY_SLOTS = 5;
    private final Supplier<AttachmentType<List<ItemStack>>> storage;
    private final Function<Wolf, String> profile;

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
            var container = new DogContainer(wolf);
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, owner) -> new HopperMenu(id, inventory, container), Component.literal("Bring It")));
        }
    }

    private boolean canUse(Wolf wolf, Player player) {
        var owner = wolf.getOwnerReference();
        return wolf.isAlive() && wolf.isTame() && player.level() == wolf.level()
                && player.distanceToSqr(wolf) <= 64
                && DogInventoryAccess.canOpen(owner == null ? null : owner.getUUID(), player.getUUID(),
                        profile.apply(wolf));
    }

    void onDeath(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf) || !wolf.hasData(storage)) {
            return;
        }
        List<ItemStack> items = wolf.getData(storage);
        wolf.removeData(storage);
        for (ItemStack item : items) {
            if (!item.isEmpty()) {
                var drop = new ItemEntity(wolf.level(), wolf.getX(), wolf.getY(), wolf.getZ(), item.copy());
                drop.setDefaultPickUpDelay();
                event.getDrops().add(drop);
            }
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
            if (!loading && wolf.isAlive()) {
                wolf.setData(storage, List.of(getItem(0).copy(), getItem(1).copy()));
            }
        }
    }
}
