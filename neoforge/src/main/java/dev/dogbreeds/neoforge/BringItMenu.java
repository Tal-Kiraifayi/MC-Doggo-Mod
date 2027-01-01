package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogInventoryAccess;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The vanilla hopper screen over a dog's two slots. The client opens its own hopper menu, so only the server knows
 * that the other three slots are spare: it refuses the click, and the game corrects what the client drew.
 */
final class BringItMenu extends AbstractContainerMenu {
    private static final int SLOT_WIDTH = 18;

    private final Container dog;
    private final SimpleContainer spares =
            new SimpleContainer(DogInventoryAccess.SCREEN_SLOTS - DogInventoryAccess.SLOTS);

    BringItMenu(int id, Inventory inventory, Container dog) {
        super(MenuType.HOPPER, id);
        this.dog = dog;
        for (int slot = 0; slot < DogInventoryAccess.SCREEN_SLOTS; slot++) {
            int x = 44 + slot * SLOT_WIDTH;
            addSlot(DogInventoryAccess.isSpareSlot(slot)
                    ? new SpareSlot(spares, slot - DogInventoryAccess.SLOTS, x, 20)
                    : new Slot(dog, slot, x, 20, Slot.Section.CONTAINER));
        }
        addStandardInventorySlots(inventory, 8, 51);
    }

    @Override
    public boolean stillValid(Player player) {
        return dog.stillValid(player);
    }

    /**
     * The client has already swapped its off hand into a spare slot when the server refuses. The menu's resync covers
     * its own slots only, and the off hand is none of them, so the client would keep drawing it empty. The game's
     * own way to send one player slot is Inventory.createInventoryUpdatePacket, as placeItemBackInInventory does.
     */
    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        super.clicked(slotIndex, button, input, player);
        if (input == ContainerInput.SWAP && button == Inventory.SLOT_OFFHAND && DogInventoryAccess.isSpareSlot(slotIndex)
                && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.send(player.getInventory().createInventoryUpdatePacket(Inventory.SLOT_OFFHAND));
        }
    }

    /** A shift click takes an item out of the screen. It never puts one in. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= DogInventoryAccess.SCREEN_SLOTS) {
            return ItemStack.EMPTY;
        }
        Slot slot = getSlot(index);
        ItemStack stack = slot.getItem();
        ItemStack clicked = stack.copy();
        if (stack.isEmpty() || !moveItemStackTo(stack, DogInventoryAccess.SCREEN_SLOTS, slots.size(), true)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return clicked;
    }

    /**
     * Gives back the cursor's item, and whatever is in the spare slots, where nothing should be. A drop runs other mods'
     * code, which can close the screen again: each item leaves the menu first, so that it can't be given twice. The game
     * itself empties the cursor only after the drop.
     */
    @Override
    public void removed(Player player) {
        var cursor = new SimpleContainer(getCarried());
        setCarried(ItemStack.EMPTY);
        giveBack(player, cursor);
        giveBack(player, spares);
        super.removed(player);
    }

    private void giveBack(Player player, Container items) {
        if (!player.isDeadOrDying()) {
            clearContainer(player, items);
            return;
        }
        // The game would put them into the dead player's inventory, and respawning throws that away.
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            player.drop(items.removeItemNoUpdate(slot), false, Prediction.SERVER_ONLY);
        }
    }

    /** Every click, drag and key in AbstractContainerMenu asks mayPlace before it puts an item into a slot. */
    private static final class SpareSlot extends Slot {
        private SpareSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y, Section.CONTAINER);
        }

        @Override
        public boolean mayPlace(ItemStack item) {
            return false;
        }
    }
}
