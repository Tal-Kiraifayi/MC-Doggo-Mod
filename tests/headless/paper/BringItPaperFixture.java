package doggofixture;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.CommonListenerCookie;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Item;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class BringItPaperFixture extends JavaPlugin implements Listener {
    private static final NamespacedKey STORAGE = new NamespacedKey("mcdoggomod", "bring_it");
    private static final NamespacedKey ERROR = new NamespacedKey("mcdoggomod", "neo_transfer_error");
    private static final NamespacedKey RECORD = new NamespacedKey("mcdoggomod", "neo_transfer_record");
    private static final NamespacedKey PROFILE = new NamespacedKey("mcdoggomod", "profile");
    private static final NamespacedKey LAST_BARK = new NamespacedKey("mcdoggomod", "sonic_bark_last");
    private static final byte[] BAD = {1, 0, 0, 0, 2, 42};
    private static final String BRING_IT = "1|border_collie|COMPANION|border_collie|border_collie";
    private final ArrayList<String> failed = new ArrayList<>();
    private final WaitingSteps steps = new WaitingSteps();
    private BringItScreenChecks screen;
    private DogTagChecks dogTag;
    private PerkChecks perks;
    private PerkStage stage;
    private LookPerkChecks lookPerks;
    private Object inventoryListener;
    private Map<UUID, Object> menus;
    private Constructor<?> menuConstructor;
    private Method read;
    private World world;
    private UUID cancelDeath;
    private UUID eraseDrops;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().runTask(this, () -> {
            try {
                setup();
                if (Files.exists(Path.of("fixture-phase"))) {
                    verifyRestart();
                    steps.then(() -> true, this::stop);
                } else {
                    lifecycleThenTestCases();
                }
            } catch (Exception failure) {
                fail("fixture", failure.toString());
                stop();
            }
        });
        getServer().getScheduler().runTaskTimer(this, task -> {
            try {
                steps.tick();
            } catch (Exception failure) {
                task.cancel();
                fail("fixture", failure.toString());
                stop();
            }
        }, 2, 1);
    }

    @SuppressWarnings("unchecked")
    private void setup() throws ReflectiveOperationException {
        var doggo = getServer().getPluginManager().getPlugin("MCDoggoMod");
        var inventory = doggo.getClass().getDeclaredField("inventory");
        inventory.setAccessible(true);
        inventoryListener = inventory.get(doggo);
        var inventoryType = inventoryListener.getClass();
        var open = inventoryType.getDeclaredField("openMenus");
        open.setAccessible(true);
        menus = (Map<UUID, Object>) open.get(inventoryListener);
        var type = Class.forName(inventoryType.getName() + "$DogMenu", true, inventoryType.getClassLoader());
        menuConstructor = type.getDeclaredConstructor(Wolf.class, ItemStack[].class);
        menuConstructor.setAccessible(true);
        read = inventoryType.getDeclaredMethod("read", Wolf.class);
        read.setAccessible(true);
        world = getServer().getWorlds().getFirst();
        world.setGameRule(GameRules.MOB_DROPS, false);
        screen = new ScreenChecks(((CraftWorld) world).getHandle());
        dogTag = new DogTagChecks(((CraftWorld) world).getHandle(), "Paper", screen);
        perks = new PerkChecks(((CraftWorld) world).getHandle(), "Paper", screen);
        stage = new PerkStage(((CraftWorld) world).getHandle(), "Paper", screen);
        lookPerks = new LookPerkChecks(stage);
    }

    /** First, because disabling the plugin closes the menus that the test cases leave open. */
    private void lifecycleThenTestCases() {
        var level = ((CraftWorld) world).getHandle();
        new ChunkReloadChecks(level, "Paper", screen).addTo(steps);
        steps.then(() -> true, () -> {
            testCases();
            steps.then(() -> true, this::stop);
        });
    }

    private void testCases() throws Exception {
        Wolf openDeath = spawn(160, item("open death", 3));
        active(openDeath).setItem(0, item("last click open death", 5));
        openDeath.setHealth(0);

        Wolf closeDeath = spawn(176, item("close death", 2));
        var closedInventory = active(closeDeath);
        closedInventory.setItem(0, item("same tick close", 6));
        var view = (InventoryView) Proxy.newProxyInstance(getClassLoader(), new Class<?>[]{InventoryView.class},
                (proxy, method, args) -> method.getName().equals("getTopInventory") ? closedInventory : null);
        getServer().getPluginManager().callEvent(new InventoryCloseEvent(view));
        closeDeath.setHealth(0);

        Wolf removed = spawn(192, item("removal before", 2));
        active(removed).setItem(0, item("last tick remove", 7));
        removed.remove();

        Wolf intercepted = spawn(208, item("independent death drop", 8));
        eraseDrops = intercepted.getUniqueId();
        active(intercepted);
        intercepted.setHealth(0);

        Wolf cancelled = spawn(224, item("cancelled death", 9));
        cancelDeath = cancelled.getUniqueId();
        active(cancelled);
        cancelled.setHealth(0);

        Wolf broken = spawn(240, null);
        broken.getPersistentDataContainer().set(STORAGE, PersistentDataType.BYTE_ARRAY, BAD);
        rejects("broken Paper bytes", broken);
        broken.setHealth(0);

        Wolf transferred = spawn(256, null);
        transferred.getPersistentDataContainer().set(ERROR, PersistentDataType.STRING, "fixture unreadable transfer");
        transferred.getPersistentDataContainer().set(RECORD, PersistentDataType.BYTE_ARRAY, BAD);
        rejects("Paper transfer backup", transferred);
        transferred.setHealth(0);

        Wolf unload = spawn(1024, item("unload before", 2));
        active(unload).setItem(0, item("unload after", 10));
        UUID unloadedId = unload.getUniqueId();
        int cx = unload.getLocation().getBlockX() >> 4;
        int cz = unload.getLocation().getBlockZ() >> 4;
        // Trigger a real chunk unload. Later read the entity from its reloaded chunk.
        world.unloadChunkRequest(cx, cz);
        steps.then(() -> Bukkit.getEntity(unloadedId) == null, () -> {
            check(Bukkit.getEntity(unloadedId) == null, "Paper chunk unloaded");
            world.setChunkForceLoaded(cx, cz, true);
        });
        steps.then(() -> Bukkit.getEntity(unloadedId) != null, () -> {
            var reloaded = (Wolf) Bukkit.getEntity(unloadedId);
            check(reloaded != null && stored(reloaded, item("unload after", 10)), "Paper chunk unload with menu open");
        });

        Wolf restart = spawn(288, item("restart before", 4));
        active(restart).setItem(0, item("restart after", 11));
        world.setChunkForceLoaded(18, 0, true);
        Files.writeString(Path.of("fixture-phase"), restart.getUniqueId().toString());
        var dead = List.of(openDeath, closeDeath, removed, intercepted, broken, transferred);
        steps.then(() -> dead.stream().allMatch(wolf -> Bukkit.getEntity(wolf.getUniqueId()) == null), () -> {
            drops(openDeath, item("last click open death", 5), "Paper death with menu open and mob drops off");
            drops(closeDeath, item("same tick close", 6), "Paper close and death in one tick");
            drops(removed, item("last tick remove", 7), "Paper removal with final menu mutation");
            drops(intercepted, item("independent death drop", 8), "Paper later listener clears drop list");
            check(cancelled.isValid() && !cancelled.isDead() && stored(cancelled, item("cancelled death", 9))
                            && dropsNear(cancelled).isEmpty(),
                    "Paper cancelled death keeps items");
            check(diskBackup(broken, STORAGE), "Paper unreadable native bytes survive death");
            check(diskBackup(transferred, RECORD), "Paper transfer backup survives death");
        });
        screen.addTo(steps);
        dogTag.addTo(steps);
        perks.addTo(steps);
        new BedGuardChecks(stage).addTo(steps);
        lookPerks.addTo(steps);
        new WaterDogChecks(stage).addTo(steps);
        new DogSizeChecks(stage).addTo(steps);
        new QuirkChecks(stage, screen).addTo(steps);
        steps.then(() -> true, screen::lastBeforeTheStop);
    }

    private boolean diskBackup(Wolf wolf, NamespacedKey key) {
        try (var files = Files.walk(world.getWorldPath())) {
            var archive = files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().contains(wolf.getUniqueId().toString())).findFirst();
            if (archive.isEmpty()) {
                return false;
            }
            var data = wolf.getPersistentDataContainer().getAdapterContext().newPersistentDataContainer();
            data.readFromBytes(Files.readAllBytes(archive.orElseThrow()));
            return java.util.Arrays.equals(BAD, data.get(key, PersistentDataType.BYTE_ARRAY));
        } catch (Exception failure) {
            return false;
        }
    }

    private void verifyRestart() throws Exception {
        UUID id = UUID.fromString(Files.readString(Path.of("fixture-phase")));
        world.setChunkForceLoaded(18, 0, true);
        steps.then(() -> Bukkit.getEntity(id) != null, () -> {
            Wolf wolf = (Wolf) Bukkit.getEntity(id);
            check(wolf != null && stored(wolf, item("restart after", 11)), "Paper restart with menu open at stop");
        });
        screen.addAfterRestartTo(steps);
        dogTag.addAfterRestartTo(steps);
        lookPerks.addAfterRestartTo(steps);
        // Last, because the plugin's class loader may be closed by the disable: no check may run on it afterwards.
        new PluginReenableChecks(((CraftWorld) world).getHandle(), screen).addTo(steps);
    }

    @EventHandler
    public void protectDog(PlayerInteractEntityEvent event) {
        if (dogTag != null && dogTag.isProtected(event.getRightClicked().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void cancelDamageEarly(EntityDamageEvent event) {
        if (perks != null && perks.isProtectedEarly(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    /** At the normal order, as most plugins listen. */
    @EventHandler
    public void changeDamage(EntityDamageEvent event) {
        UUID hurt = event.getEntity().getUniqueId();
        if (perks != null && perks.isProtected(hurt)) {
            event.setCancelled(true);
        } else if (perks != null && perks.isHurtMore(hurt)) {
            event.setDamage(event.getDamage() + PerkChecks.ADDED_BY_ANOTHER);
        }
    }

    @EventHandler
    public void refuseTarget(EntityTargetEvent event) {
        if (stage != null && event.getTarget() != null && stage.isLeftAlone(event.getTarget().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void cancelPush(EntityKnockbackEvent event) {
        if (stage != null && stage.isLeftAlone(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void closeAgain(ItemSpawnEvent event) {
        if (screen != null) {
            var at = event.getLocation();
            screen.itemDropped(new BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void changeDrops(EntityDeathEvent event) {
        if (event.getEntity().getUniqueId().equals(eraseDrops)) {
            event.getDrops().clear();
        }
        UUID dying = event.getEntity().getUniqueId();
        if (dying.equals(cancelDeath) || dogTag != null && dogTag.isSaved(dying)) {
            event.setReviveHealth(4);
            event.setCancelled(true);
        }
    }

    private void rejects(String label, Wolf wolf) {
        try {
            check(read.invoke(inventoryListener, wolf) == null, label + " never opens as empty");
        } catch (Exception failure) {
            fail(label, "decoder escaped the guard");
        }
    }

    private Wolf spawn(int x, ItemStack stack) {
        var location = new Location(world, x + 0.5, BringItScreenChecks.HEIGHT, 0.5);
        world.getChunkAt(location).load();
        if (x != 1024) {
            world.setChunkForceLoaded(x >> 4, 0, true);
            // The drops stay where the checks look for them.
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    world.getBlockAt(x + dx, BringItScreenChecks.HEIGHT - 1, dz).setType(Material.STONE);
                }
            }
        }
        return world.spawn(location, Wolf.class, wolf -> {
            wolf.setAI(false);
            wolf.setGravity(false);
            wolf.setTamed(true);
            wolf.setPersistent(true);
            wolf.getPersistentDataContainer().set(PROFILE, PersistentDataType.STRING, BRING_IT);
            if (stack != null) {
                wolf.getPersistentDataContainer().set(STORAGE, PersistentDataType.BYTE_ARRAY,
                        ItemStack.serializeItemsAsBytes(new ItemStack[]{stack, secondSlot()}));
            }
        });
    }

    private Inventory active(Wolf wolf) throws Exception {
        byte[] bytes = wolf.getPersistentDataContainer().get(STORAGE, PersistentDataType.BYTE_ARRAY);
        Object menu = menuConstructor.newInstance(wolf, ItemStack.deserializeItemsFromBytes(bytes));
        menus.put(wolf.getUniqueId(), menu);
        return ((org.bukkit.inventory.InventoryHolder) menu).getInventory();
    }

    private static ItemStack item(String name, int count) {
        var item = new ItemStack(Material.DIAMOND, count);
        var meta = item.getItemMeta();
        meta.customName(Component.text(name));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack secondSlot() {
        var item = new ItemStack(Material.EMERALD, 13);
        var meta = item.getItemMeta();
        meta.customName(Component.text("second slot"));
        item.setItemMeta(meta);
        return item;
    }

    private void drops(Wolf wolf, ItemStack expected, String label) {
        var found = dropsNear(wolf);
        check(found.size() == 2 && found.stream().anyMatch(item -> exact(item, expected))
                && found.stream().anyMatch(item -> exact(item, secondSlot())), label);
    }

    private java.util.List<ItemStack> dropsNear(Wolf wolf) {
        return world.getNearbyEntities(wolf.getLocation(), 6, 50, 6).stream().filter(Item.class::isInstance)
                .map(Item.class::cast).map(Item::getItemStack).toList();
    }

    private static boolean stored(Wolf wolf, ItemStack expected) {
        byte[] bytes = wolf.getPersistentDataContainer().get(STORAGE, PersistentDataType.BYTE_ARRAY);
        if (bytes == null) {
            return false;
        }
        var items = ItemStack.deserializeItemsFromBytes(bytes);
        return exact(items[0], expected) && exact(items[1], secondSlot());
    }

    private static boolean exact(ItemStack actual, ItemStack expected) {
        return actual.getAmount() == expected.getAmount() && actual.isSimilar(expected);
    }

    private final class ScreenChecks extends BringItScreenChecks {
        private ScreenChecks(ServerLevel world) {
            super(world, "Paper");
        }

        @Override
        void giveProfile(net.minecraft.world.entity.animal.wolf.Wolf dog, String profile) {
            dog.getBukkitEntity().getPersistentDataContainer().set(PROFILE, PersistentDataType.STRING, profile);
        }

        @Override
        void giveLastBark(net.minecraft.world.entity.animal.wolf.Wolf dog, long gameTime) {
            dog.getBukkitEntity().getPersistentDataContainer().set(LAST_BARK, PersistentDataType.LONG, gameTime);
        }

        @Override
        void importTaggedDog(net.minecraft.world.entity.animal.wolf.Wolf dog, String profile, String originMoment,
                             long lastBark) throws Exception {
            var attachments = new CompoundTag();
            if (profile == null) {
                attachments.putInt("mc_doggo_mod:profile", 42);
            } else {
                attachments.put("mc_doggo_mod:profile", valueTag(profile));
            }
            attachments.put("mc_doggo_mod:origin_moment", valueTag(originMoment));
            var tag = new CompoundTag();
            tag.putBoolean("value", true);
            attachments.put("mc_doggo_mod:dog_tag", tag);
            var bark = new CompoundTag();
            bark.putLong("value", lastBark);
            attachments.put("mc_doggo_mod:sonic_bark_last", bark);
            var wolf = new CompoundTag();
            wolf.putString("id", "minecraft:wolf");
            wolf.putIntArray("UUID", UUIDUtil.uuidToIntArray(dog.getUUID()));
            wolf.put("neoforge:attachments", attachments);

            Path dimension = Path.of("dog-tag-import").toAbsolutePath();
            writeChunk(dimension, wolf);
            var doggo = getServer().getPluginManager().getPlugin("MCDoggoMod");
            var importOnLoad = doggo.getClass().getDeclaredMethod("importOnLoad", Path.class, int.class, int.class, List.class);
            importOnLoad.setAccessible(true);
            importOnLoad.invoke(doggo, dimension, 0, 0, List.of(dog.getBukkitEntity()));
        }

        private static CompoundTag valueTag(String value) {
            var tag = new CompoundTag();
            tag.putString("value", value);
            return tag;
        }

        /** Entity chunk 0, 0 with this one entity, in the game's region format: a table, then the record without compression. */
        private static void writeChunk(Path dimension, CompoundTag entity) throws IOException {
            var entities = new ListTag();
            entities.add(entity);
            var chunk = new CompoundTag();
            chunk.put("Entities", entities);
            chunk.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
            var bytes = new ByteArrayOutputStream();
            NbtIo.write(chunk, new DataOutputStream(bytes));

            var file = Files.createDirectories(dimension.resolve("entities")).resolve("r.0.0.mca");
            try (var region = new RandomAccessFile(file.toFile(), "rw")) {
                region.setLength(3 * 4096L);
                region.writeInt((2 << 8) | 1);
                region.seek(2 * 4096L);
                region.writeInt(bytes.size() + 1);
                region.writeByte(3);
                region.write(bytes.toByteArray());
            }
        }

        @Override
        int stored(net.minecraft.world.entity.animal.wolf.Wolf dog, net.minecraft.world.item.Item item) {
            byte[] bytes = dog.getBukkitEntity().getPersistentDataContainer().get(STORAGE, PersistentDataType.BYTE_ARRAY);
            return bytes == null ? 0 : Arrays.stream(ItemStack.deserializeItemsFromBytes(bytes)).map(CraftItemStack::asNMSCopy)
                    .filter(stack -> stack.is(item)).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum();
        }

        @Override
        void configure(Connection connection, CommonListenerCookie cookie) {}

        @Override
        boolean checksOffHandResend() {
            return false;
        }

        @Override
        void check(boolean passed, String property) {
            BringItPaperFixture.this.check(passed, property);
        }
    }

    private void check(boolean passed, String property) {
        if (passed) {
            getLogger().info("FIXTURE PASS " + property);
        } else {
            fail(property, "unexpected contents or lifecycle");
        }
    }

    private void fail(String property, String reason) {
        failed.add(property);
        getLogger().severe("FIXTURE FAIL " + property + " (" + reason + ")");
    }

    private void stop() {
        getLogger().info("FIXTURE END " + failed.size());
        Bukkit.shutdown();
    }
}
