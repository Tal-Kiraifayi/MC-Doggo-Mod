package dev.dogbreeds.paper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import dev.dogbreeds.core.DogInventoryAccess;
import dev.dogbreeds.core.DogInventoryRecovery;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.world.EntitiesUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

final class PaperDogInventory implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey profileKey;
    private final NamespacedKey storageKey;
    private final NamespacedKey transferErrorKey;
    private final Map<UUID, DogMenu> openMenus = new HashMap<>();
    private final List<Removal> removed = new ArrayList<>();
    private final List<DogInventoryRecovery> recovery = new ArrayList<>();

    PaperDogInventory(JavaPlugin plugin, NamespacedKey profileKey, NamespacedKey storageKey, NamespacedKey transferErrorKey) {
        this.plugin = plugin;
        this.profileKey = profileKey;
        this.storageKey = storageKey;
        this.transferErrorKey = transferErrorKey;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!(event.getRightClicked() instanceof Wolf wolf) || event.getHand() != EquipmentSlot.HAND
                || !player.isSneaking() || !player.getInventory().getItemInMainHand().isEmpty()
                || !DogInventoryAccess.hasBringIt(profile(wolf))) {
            return;
        }

        event.setCancelled(true);
        if (wolf.getPersistentDataContainer().has(transferErrorKey)) {
            read(wolf);
            return;
        }
        if (!canUse(wolf, player) || openMenus.containsKey(wolf.getUniqueId())) {
            return;
        }

        ItemStack[] items = read(wolf);
        if (items == null) {
            return;
        }
        var menu = new DogMenu(wolf, items);
        openMenus.put(wolf.getUniqueId(), menu);
        if (player.openInventory(menu.getInventory()) == null) {
            openMenus.remove(wolf.getUniqueId(), menu);
        }
    }

    /** The saved profile, or null when there is none or it is not text. */
    String profile(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        return data.has(profileKey, PersistentDataType.STRING)
                ? data.get(profileKey, PersistentDataType.STRING) : null;
    }

    private boolean canUse(Wolf wolf, HumanEntity player) {
        return wolf.isValid() && !wolf.isDead() && wolf.isTamed()
                && !wolf.getPersistentDataContainer().has(transferErrorKey)
                && wolf.getWorld().equals(player.getWorld())
                && wolf.getLocation().distanceSquared(player.getLocation()) <= 64
                && DogInventoryAccess.canOpen(wolf.getOwnerUniqueId(), player.getUniqueId(), profile(wolf));
    }

    private boolean canUse(DogMenu menu, HumanEntity player) {
        return openMenus.get(menu.wolf.getUniqueId()) == menu && canUse(menu.wolf, player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (event.getInventory().getHolder() instanceof DogMenu menu && !canUse(menu, event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof DogMenu menu)) {
            return;
        }
        int raw = event.getRawSlot();
        if (!canUse(menu, event.getWhoClicked())
                || DogInventoryAccess.isSpareSlot(raw)
                || (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY && !DogInventoryAccess.isDogSlot(raw))
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        menu.dirty = true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof DogMenu menu)) {
            return;
        }
        if (!canUse(menu, event.getWhoClicked())
                || event.getRawSlots().stream().anyMatch(DogInventoryAccess::isSpareSlot)) {
            event.setCancelled(true);
            return;
        }
        menu.dirty = true;
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof DogMenu menu)) {
            return;
        }
        menu.returnSpares(event.getPlayer());
        if (openMenus.get(menu.wolf.getUniqueId()) == menu) {
            menu.closing = true;
        }
    }

    @EventHandler
    public void onUnload(EntitiesUnloadEvent event) {
        for (var entity : event.getEntities()) {
            if (entity instanceof Wolf wolf) {
                finish(wolf);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf)) {
            return;
        }
        if (event.getCause() == EntityRemoveEvent.Cause.UNLOAD) {
            finish(wolf);
            return;
        }
        var data = wolf.getPersistentDataContainer();
        DogMenu menu = openMenus.remove(wolf.getUniqueId());
        if (menu != null || data.has(storageKey) || data.has(transferErrorKey)) {
            // A removal can happen inside another listener while the current inventory event is in flight.
            // The end-of-tick snapshot includes any transaction Minecraft subsequently applies.
            removed.add(new Removal(wolf, menu));
        }
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        processRemovals();
        for (DogMenu menu : List.copyOf(openMenus.values())) {
            if (!menu.wolf.isValid() || menu.wolf.isDead()) {
                menu.closeViewers();
                continue;
            }
            if (menu.closing || menu.getInventory().getViewers().stream().anyMatch(viewer -> !canUse(menu, viewer))) {
                finish(menu.wolf);
            } else if (menu.dirty) {
                write(menu.wolf, menu.contents());
                menu.dirty = false;
            }
        }
    }

    void closeAll() {
        processRemovals();
        for (DogMenu menu : List.copyOf(openMenus.values())) {
            finish(menu.wolf);
        }
    }

    private void finish(Wolf wolf) {
        DogMenu menu = openMenus.remove(wolf.getUniqueId());
        if (menu != null) {
            write(wolf, menu.contents());
            menu.closeViewers();
        }
    }

    private void processRemovals() {
        var batch = List.copyOf(removed);
        removed.clear();
        for (Removal removal : batch) {
            settle(removal);
        }
        recovery.removeIf(this::archive);
    }

    private void settle(Removal removal) {
        Wolf wolf = removal.wolf();
        DogMenu menu = removal.menu();
        var data = wolf.getPersistentDataContainer();
        if (menu != null) {
            menu.closeViewers();
        }
        ItemStack[] items = read(wolf);
        if (items == null) {
            try {
                recover(wolf, data.serializeToBytes(), "Unreadable Bring It data (Paper persistent data container)");
            } catch (IOException failure) {
                plugin.getLogger().severe("Wolf " + wolf.getUniqueId()
                        + ": could not serialize Bring It recovery data: " + failure.getMessage());
            }
            return;
        }
        if (menu != null) {
            items = menu.contents();
        }
        var rejected = new ItemStack[DogInventoryAccess.SLOTS];
        boolean needsRecovery = false;
        for (int slot = 0; slot < items.length; slot++) {
            ItemStack item = items[slot];
            if (item == null || item.isEmpty()) {
                continue;
            }
            if (!wolf.getWorld().dropItem(wolf.getLocation(), item.clone()).isValid()) {
                rejected[slot] = item.clone();
                needsRecovery = true;
            }
        }
        if (needsRecovery) {
            recover(wolf, ItemStack.serializeItemsAsBytes(rejected), "Item spawn rejected (Paper two-slot bytes)");
        }
        data.remove(storageKey);
    }

    private void recover(Wolf wolf, byte[] bytes, String reason) {
        recovery.add(new DogInventoryRecovery(wolf.getWorld().getWorldPath(), wolf.getUniqueId(), bytes, reason));
    }

    private boolean archive(DogInventoryRecovery record) {
        try {
            var file = record.save();
            plugin.getLogger().warning("Wolf " + record.wolfId() + ": " + record.reason() + ". Recovery data: " + file);
            return true;
        } catch (IOException failure) {
            plugin.getLogger().severe("Wolf " + record.wolfId() + ": cannot write Bring It recovery data under "
                    + record.world() + ": " + failure.getMessage());
            return false;
        }
    }

    private ItemStack[] read(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        if (data.has(transferErrorKey)) {
            String reason = data.has(transferErrorKey, PersistentDataType.STRING)
                    ? data.get(transferErrorKey, PersistentDataType.STRING) : "Unreadable transfer marker";
            warnRead(wolf, reason);
            return null;
        }
        if (!data.has(storageKey)) {
            return new ItemStack[DogInventoryAccess.SLOTS];
        }
        try {
            byte[] saved = data.get(storageKey, PersistentDataType.BYTE_ARRAY);
            if (saved != null) {
                checkSlotLengths(saved);
                return ItemStack.deserializeItemsFromBytes(saved);
            }
        } catch (RuntimeException failure) {
            warnRead(wolf, failure.toString());
            return null;
        }
        warnRead(wolf, "Unsupported Bring It format");
        return null;
    }

    private static void checkSlotLengths(byte[] saved) {
        var input = ByteBuffer.wrap(saved);
        if (input.remaining() < 5 || input.get() != 1 || input.getInt() != DogInventoryAccess.SLOTS) {
            throw new IllegalArgumentException("Unknown Bring It slot format");
        }
        for (int slot = 0; slot < DogInventoryAccess.SLOTS; slot++) {
            int size = input.getInt();
            if (size < 0 || size > input.remaining()) {
                throw new IllegalArgumentException("Invalid Bring It slot length");
            }
            input.position(input.position() + size);
        }
        if (input.hasRemaining()) {
            throw new IllegalArgumentException("Unexpected bytes after Bring It slots");
        }
    }

    private void warnRead(Wolf wolf, String reason) {
        plugin.getLogger().warning("Wolf " + wolf.getUniqueId() + ": Bring It unavailable: " + reason);
    }

    private void write(Wolf wolf, ItemStack[] items) {
        if (wolf.getPersistentDataContainer().has(transferErrorKey)) {
            return;
        }
        wolf.getPersistentDataContainer().set(storageKey, PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(items));
    }

    private record Removal(Wolf wolf, DogMenu menu) {}

    private static final class DogMenu implements InventoryHolder {
        private final Wolf wolf;
        private final Inventory inventory;
        private boolean dirty;
        private boolean closing;

        private DogMenu(Wolf wolf, ItemStack[] items) {
            this.wolf = wolf;
            inventory = Bukkit.createInventory(this, InventoryType.HOPPER,
                    Component.text("Bring It"));
            for (int slot = 0; slot < items.length; slot++) {
                inventory.setItem(slot, items[slot]);
            }
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }

        private ItemStack[] contents() {
            var items = new ItemStack[DogInventoryAccess.SLOTS];
            for (int slot = 0; slot < items.length; slot++) {
                items[slot] = inventory.getItem(slot);
            }
            return items;
        }

        /** Nothing should be in the spare slots. If something is, it goes back to the player who closes the screen. */
        private void returnSpares(HumanEntity player) {
            for (int slot = DogInventoryAccess.SLOTS; slot < inventory.getSize(); slot++) {
                ItemStack item = inventory.getItem(slot);
                if (item == null || item.isEmpty()) {
                    continue;
                }
                // Out of the slot before other plugins hear of it, so that no second close can give it back twice.
                ItemStack returned = item.clone();
                inventory.clear(slot);
                giveBack(player, returned);
            }
        }

        private static void giveBack(HumanEntity player, ItemStack item) {
            // A dying player's drops are already counted, and the server empties the inventory next.
            var leftOver = player.isDead() ? List.of(item) : player.getInventory().addItem(item).values();
            leftOver.forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
        }

        private void closeViewers() {
            for (HumanEntity viewer : List.copyOf(inventory.getViewers())) {
                // While the plugin is being disabled, its listener no longer hears the close event.
                returnSpares(viewer);
                viewer.closeInventory();
            }
        }
    }
}
