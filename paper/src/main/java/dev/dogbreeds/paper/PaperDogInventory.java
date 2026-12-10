package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogInventoryAccess;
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
import org.bukkit.event.entity.EntityDeathEvent;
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
    private final Map<UUID, DogMenu> openMenus = new HashMap<>();

    PaperDogInventory(JavaPlugin plugin, NamespacedKey profileKey, NamespacedKey storageKey) {
        this.plugin = plugin;
        this.profileKey = profileKey;
        this.storageKey = storageKey;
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

    private String profile(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        return data.has(profileKey, PersistentDataType.STRING)
                ? data.get(profileKey, PersistentDataType.STRING) : null;
    }

    private boolean canUse(Wolf wolf, HumanEntity player) {
        return wolf.isValid() && !wolf.isDead() && wolf.isTamed() && wolf.getWorld().equals(player.getWorld())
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
                || (raw >= 0 && raw < menu.getInventory().getSize() && !DogInventoryAccess.isDogSlot(raw))
                || event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        persistNextTick(menu);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof DogMenu menu)) {
            return;
        }
        if (!canUse(menu, event.getWhoClicked()) || event.getRawSlots().stream()
                .anyMatch(slot -> slot < menu.getInventory().getSize() && !DogInventoryAccess.isDogSlot(slot))) {
            event.setCancelled(true);
            return;
        }
        persistNextTick(menu);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof DogMenu menu
                && openMenus.remove(menu.wolf.getUniqueId(), menu)) {
            write(menu.wolf, menu.contents());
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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf)) {
            return;
        }
        DogMenu menu = openMenus.remove(wolf.getUniqueId());
        ItemStack[] items = menu == null ? read(wolf) : menu.contents();
        if (items != null) {
            wolf.getPersistentDataContainer().remove(storageKey);
            for (ItemStack item : items) {
                if (item != null && !item.isEmpty()) {
                    event.getDrops().add(item.clone());
                }
            }
        }
        if (menu != null) {
            menu.closeViewers();
        }
    }

    void closeAll() {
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

    private void persistNextTick(DogMenu menu) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (openMenus.get(menu.wolf.getUniqueId()) == menu) {
                write(menu.wolf, menu.contents());
            }
        });
    }

    private ItemStack[] read(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        if (!data.has(storageKey)) {
            return new ItemStack[DogInventoryAccess.SLOTS];
        }
        try {
            byte[] saved = data.get(storageKey, PersistentDataType.BYTE_ARRAY);
            if (saved != null) {
                ItemStack[] items = ItemStack.deserializeItemsFromBytes(saved);
                if (items.length == DogInventoryAccess.SLOTS) {
                    return items;
                }
            }
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Wolf " + wolf.getUniqueId() + ": " + exception.getMessage());
            return null;
        }
        plugin.getLogger().warning("Wolf " + wolf.getUniqueId() + ": unsupported Bring It storage format");
        return null;
    }

    private void write(Wolf wolf, ItemStack[] items) {
        wolf.getPersistentDataContainer().set(storageKey, PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(items));
    }

    private static final class DogMenu implements InventoryHolder {
        private final Wolf wolf;
        private final Inventory inventory;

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

        private void closeViewers() {
            List.copyOf(inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }
    }
}
