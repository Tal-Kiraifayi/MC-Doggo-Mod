package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogTagFacts;
import dev.dogbreeds.core.DogTagLineTimer;
import dev.dogbreeds.core.DogTagText;
import dev.dogbreeds.core.DogTagUse;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.entity.Leashable;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameEvent;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.recipe.CraftingBookCategory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** The dog tag on Paper: docs/design/dog-tag-item.md. The rules and the texts are in the core. */
final class PaperDogTag implements Listener {
    /** How far from a dog the game looks for what is on a lead tied to it. */
    private static final double LEAD_SEARCH_BLOCKS = 16;

    private final JavaPlugin plugin;
    private final Function<Wolf, String> savedProfile;
    private final Function<Wolf, String> savedOriginMoment;
    /** On an item: it is a dog tag. On a wolf: it wears one. It names the recipe as well. */
    private final NamespacedKey tagKey;
    private final DogTagLineTimer lines = new DogTagLineTimer();

    PaperDogTag(JavaPlugin plugin, Function<Wolf, String> savedProfile,
                Function<Wolf, String> savedOriginMoment, NamespacedKey tagKey) {
        this.plugin = plugin;
        this.savedProfile = savedProfile;
        this.savedOriginMoment = savedOriginMoment;
        this.tagKey = tagKey;
    }

    private static int enables;

    void enable() {
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        if (++enables == 1) { addRecipe(); }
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

    /** The text of the dog as it was, in gray. It has no marker, so it is no dog tag to put on. */
    private static ItemStack newMemorial(List<String> text) {
        var memorial = new ItemStack(Material.RECOVERY_COMPASS);
        memorial.editMeta(meta -> {
            meta.itemName(gray(DogTagText.MEMORIAL_NAME));
            meta.lore(text.stream().map(PaperDogTag::gray).toList());
            meta.setItemModel(NamespacedKey.minecraft("iron_nugget"));
        });
        // The game's anvil renames only what has this component.
        memorial.unsetData(DataComponentTypes.ENCHANTMENTS);
        return memorial;
    }

    private static Component gray(String text) {
        return Component.text(text, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false);
    }

    private DogTagUse.Held kindOf(ItemStack item) {
        if (item.getPersistentDataContainer().has(tagKey)) {
            return DogTagUse.Held.DOG_TAG;
        }
        return item.getType() == Material.SHEARS ? DogTagUse.Held.SHEARS : DogTagUse.Held.OTHER;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().discoverRecipe(tagKey);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lines.forget(event.getPlayer().getUniqueId());
    }

    /** Late, so that a plugin that protects dogs has cancelled the interaction before a tag is used up. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (!(event.getRightClicked() instanceof Wolf wolf) || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        ItemStack held = player.getInventory().getItem(event.getHand());
        DogTagUse use = DogTagUse.decide(kindOf(held), player.isSneaking(), rulesView(wolf), player.getUniqueId());
        if (use == DogTagUse.LEAVE_TO_GAME) {
            return;
        }

        event.setCancelled(true);
        switch (use) {
            case PUT_ON -> putOn(player, wolf, held, event.getHand());
            case TAKE_OFF -> takeOff(player, wolf, event.getHand());
            default -> sendMessage(player, DogTagText.refusal(use));
        }
    }

    private void putOn(Player player, Wolf wolf, ItemStack dogTag, EquipmentSlot hand) {
        wolf.getPersistentDataContainer().set(tagKey, PersistentDataType.BOOLEAN, true);
        if (player.getGameMode() != GameMode.CREATIVE) {
            dogTag.subtract();
            player.getInventory().setItem(hand, dogTag);
        }
        showLine(player, wolf);
    }

    /** As the game's own shears do with a saddle. The dog keeps its tag when the world refuses the drop. */
    private void takeOff(Player player, Wolf wolf, EquipmentSlot hand) {
        if (!wolf.getWorld().dropItem(wolf.getLocation(), newDogTag()).isValid()) {
            return;
        }
        wolf.getPersistentDataContainer().remove(tagKey);
        player.damageItemStack(hand, 1);
        wolf.getWorld().sendGameEvent(player, GameEvent.SHEAR, wolf.getLocation().toVector());
        wolf.getWorld().playSound(wolf, Sound.ITEM_SHEARS_SNIP, 1, 1);
    }

    /** The client sends this key with empty hands as well, where the game has nothing to swap. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        boolean handsAreEmpty = event.getMainHandItem().isEmpty() && event.getOffHandItem().isEmpty();
        if (DogTagUse.swapOpensWindow(player.isSneaking(), handsAreEmpty)) {
            taggedDogInView(player).ifPresent(wolf -> player.showDialog(window(wolf)));
        }
    }

    private Dialog window(Wolf wolf) {
        var body = DogTagText.fields(factsOf(wolf)).stream()
                .<DialogBody>map(line -> DialogBody.plainMessage(Component.text(line), DogTagText.WINDOW_WIDTH)).toList();
        return Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text(DogTagText.ITEM_NAME)).body(body).build())
                .type(DialogType.notice()));
    }

    private DogTagUse.Dog rulesView(Wolf wolf) {
        return wolf.isValid() && !wolf.isDead() && wolf.isTamed()
                ? new DogTagUse.Dog(wolf.getOwnerUniqueId(), savedProfile.apply(wolf), wearsTag(wolf),
                        hasLeadOrArmor(wolf)) : null;
    }

    private static boolean hasLeadOrArmor(Wolf wolf) {
        return wolf.isLeashed() || !wolf.getEquipment().getItem(EquipmentSlot.BODY).isEmpty()
                || wolf.getNearbyEntities(LEAD_SEARCH_BLOCKS, LEAD_SEARCH_BLOCKS, LEAD_SEARCH_BLOCKS).stream()
                        .anyMatch(near -> near instanceof Leashable other && other.isLeashed()
                                && wolf.equals(other.getLeashHolder()));
    }

    private boolean wearsTag(Wolf wolf) {
        return wolf.getPersistentDataContainer().has(tagKey);
    }

    /** The game drops this list only when the death is not cancelled, with mob loot on or off. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (event.getEntity() instanceof Wolf wolf && wearsTag(wolf)) {
            event.getDrops().add(newMemorial(DogTagText.memorial(factsOf(wolf), DoggoPlugin.momentOf(wolf))));
        }
    }

    /** Sends a Doggo message above the hotbar, and keeps the line of a dog tag from covering it. */
    void sendMessage(Player player, String message) {
        player.sendActionBar(Component.text(message));
        lines.messageSent(player.getUniqueId(), Bukkit.getCurrentTick());
    }

    private void showLines() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            taggedDogInView(player).ifPresent(wolf -> showLine(player, wolf));
        }
    }

    /** Paper's ray stops at a chunk that isn't loaded and doesn't load it. */
    private Optional<Wolf> taggedDogInView(Player player) {
        Location eyes = player.getEyeLocation();
        var hit = player.getWorld().rayTrace(eyes, eyes.getDirection(), DogTagLineTimer.LOOK_DISTANCE_BLOCKS,
                FluidCollisionMode.NEVER, true, 0, Wolf.class::isInstance);
        return hit != null && hit.getHitEntity() instanceof Wolf wolf && wearsTag(wolf)
                ? Optional.of(wolf) : Optional.empty();
    }

    private void showLine(Player player, Wolf wolf) {
        if (lines.isDue(player.getUniqueId(), wolf.getUniqueId(), Bukkit.getCurrentTick())) {
            player.sendActionBar(Component.text(DogTagText.shortLine(factsOf(wolf))));
        }
    }

    private DogTagFacts factsOf(Wolf wolf) {
        return new DogTagFacts(nameOf(wolf), ownerNameOf(wolf), savedProfile.apply(wolf), savedOriginMoment.apply(wolf));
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
