package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogInventoryAccess;
import net.minecraft.util.Prediction;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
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
                    ? new SpareSlot(spares, slot - DogInventoryAccess.SLOTS, x, 20) : new Slot(dog, slot, x, 20));
        }
        addStandardInventorySlots(inventory, 8, 51);
    }

    @Override
    public boolean stillValid(Player player) {
        return dog.stillValid(player);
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

    /** Nothing should be in the spare slots. If something is, it goes back the way the game empties a crafting table. */
    @Override
    public void removed(Player player) {
        if (player.isDeadOrDying()) {
            dropAtFeet(player);
        }
        super.removed(player);
        clearContainer(player, spares);
    }

    /**
     * The game would put these items into the dead player's inventory, and respawning throws that away. Each item is out
     * of the menu before the drop runs other mods' code, as in clearContainer, so that no second close can give it twice.
     */
    private void dropAtFeet(Player player) {
        ItemStack carried = getCarried();
        setCarried(ItemStack.EMPTY);
        player.drop(carried, false, Prediction.SERVER_ONLY);
        for (int slot = 0; slot < spares.getContainerSize(); slot++) {
            player.drop(spares.removeItemNoUpdate(slot), false, Prediction.SERVER_ONLY);
        }
    }

    /** Every click, drag and key in AbstractContainerMenu asks mayPlace before it puts an item into a slot. */
    private static final class SpareSlot extends Slot {
        private SpareSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack item) {
            return false;
        }
    }
}
