package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogTagLineTimer;
import dev.dogbreeds.core.DogTagText;
import dev.dogbreeds.core.DogTagUse;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** The dog tag on Paper: docs/design/dog-tag-item.md. The rules and the texts are in the core. */
final class PaperDogTag implements Listener {
    private final JavaPlugin plugin;
    private final Function<Wolf, String> savedProfile;
    /** On an item: it is a dog tag. On a wolf: it wears one. It names the recipe as well. */
    private final NamespacedKey tagKey;
    private final DogTagLineTimer lines = new DogTagLineTimer();

    PaperDogTag(JavaPlugin plugin, Function<Wolf, String> savedProfile, NamespacedKey tagKey) {
        this.plugin = plugin;
        this.savedProfile = savedProfile;
        this.tagKey = tagKey;
    }

    void enable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        addRecipe();
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::showLines,
                DogTagLineTimer.LOOK_INTERVAL_TICKS, DogTagLineTimer.LOOK_INTERVAL_TICKS);
    }

    /** A reload of the server's data packs drops the recipes of plugins. */
    @EventHandler
    public void onReload(ServerResourcesReloadedEvent event) {
        addRecipe();
    }

    private void addRecipe() {
        if (plugin.getServer().getRecipe(tagKey) != null) {
            return;
        }
        var recipe = new ShapelessRecipe(tagKey, newDogTag());
        recipe.addIngredient(Material.NAME_TAG);
        recipe.addIngredient(Material.INK_SAC);
        recipe.setCategory(CraftingBookCategory.EQUIPMENT);
        plugin.getServer().addRecipe(recipe);
    }

    /** A recovery compass does nothing when used, and no recipe takes it. NeoForgeDogTag makes the same item. */
    private ItemStack newDogTag() {
        var tag = new ItemStack(Material.RECOVERY_COMPASS);
        tag.editMeta(meta -> {
            meta.itemName(Component.text(DogTagText.ITEM_NAME));
            meta.lore(List.of(Component.text(DogTagText.ITEM_HINT)));
            meta.setItemModel(NamespacedKey.minecraft("name_tag"));
            meta.getPersistentDataContainer().set(tagKey, PersistentDataType.BOOLEAN, true);
        });
        return tag;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        lines.forget(player.getUniqueId());
        player.discoverRecipe(tagKey);
    }

    /** Late, so that a plugin that protects dogs has cancelled the interaction before a tag is used up. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!(event.getRightClicked() instanceof Wolf wolf) || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack held = player.getInventory().getItem(event.getHand());
        DogTagUse use = DogTagUse.decide(held.getPersistentDataContainer().has(tagKey), rulesView(wolf),
                player.getUniqueId());
        if (use == DogTagUse.LEAVE_TO_GAME) {
            return;
        }

        event.setCancelled(true);
        if (use != DogTagUse.PUT_ON) {
            sendMessage(player, DogTagText.refusal(use));
            return;
        }
        wolf.getPersistentDataContainer().set(tagKey, PersistentDataType.BOOLEAN, true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            held.subtract();
            player.getInventory().setItem(event.getHand(), held);
        }
        showLine(player, wolf);
    }

    private DogTagUse.Dog rulesView(Wolf wolf) {
        return wolf.isValid() && !wolf.isDead() && wolf.isTamed()
                ? new DogTagUse.Dog(wolf.getOwnerUniqueId(), savedProfile.apply(wolf), wearsTag(wolf)) : null;
    }

    private boolean wearsTag(Wolf wolf) {
        return wolf.getPersistentDataContainer().has(tagKey);
    }

    /** The game drops this list only when the death is not cancelled, with mob loot on or off. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Wolf wolf && wearsTag(wolf)) {
            event.getDrops().add(newDogTag());
        }
    }

    /** Sends a Doggo message above the hotbar, and keeps the line of a dog tag from covering it. */
    void sendMessage(Player player, String message) {
        player.sendActionBar(Component.text(message));
        lines.messageSent(player.getUniqueId(), Bukkit.getCurrentTick());
    }

    private void showLines() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (wolfInView(player) instanceof Wolf wolf && wearsTag(wolf)) {
                showLine(player, wolf);
            }
        }
    }

    private static Entity wolfInView(Player player) {
        Location eyes = player.getEyeLocation();
        var hit = player.getWorld().rayTrace(eyes, eyes.getDirection(), DogTagLineTimer.LOOK_DISTANCE_BLOCKS,
                FluidCollisionMode.NEVER, true, 0, Wolf.class::isInstance);
        return hit == null ? null : hit.getHitEntity();
    }

    private void showLine(Player player, Wolf wolf) {
        lines.next(player.getUniqueId(), wolf.getUniqueId(), Bukkit.getCurrentTick())
                .map(line -> DogTagText.line(line, nameOf(wolf), ownerNameOf(wolf), savedProfile.apply(wolf)))
                .ifPresent(text -> player.sendActionBar(Component.text(text)));
    }

    private static String nameOf(Wolf wolf) {
        Component name = wolf.customName();
        return name == null ? null : PlainTextComponentSerializer.plainText().serialize(name);
    }

    /** From memory only: the name of an offline player could otherwise mean reading a file on the server thread. */
    private static String ownerNameOf(Wolf wolf) {
        UUID owner = wolf.getOwnerUniqueId();
        if (owner == null) {
            return null;
        }
        Player online = Bukkit.getPlayer(owner);
        if (online != null) {
            return online.getName();
        }
        var cached = Bukkit.createProfile(owner);
        cached.completeFromCache();
        return cached.getName();
    }
}
