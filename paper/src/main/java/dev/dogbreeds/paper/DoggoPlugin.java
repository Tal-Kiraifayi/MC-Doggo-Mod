package dev.dogbreeds.paper;

import dev.dogbreeds.core.BedGuard;
import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogMoment;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.core.UnusableProfileReporter;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DoggoPlugin extends JavaPlugin implements Listener {
    private final DogInitializer initializer = new DogInitializer();
    private final UnusableProfileReporter unusableProfiles = new UnusableProfileReporter();
    private final NamespacedKey profileKey = new NamespacedKey(this, "profile");
    private final NamespacedKey inventoryKey = new NamespacedKey(this, "bring_it");
    private final NamespacedKey dogTagKey = new NamespacedKey(this, "dog_tag");
    private final NamespacedKey originMomentKey = new NamespacedKey(this, "origin_moment");
    private final NamespacedKey sonicBarkKey = new NamespacedKey(this, "sonic_bark_last");
    private final NamespacedKey transferErrorKey = new NamespacedKey(this, "neo_transfer_error");
    private final NamespacedKey transferRecordKey = new NamespacedKey(this, "neo_transfer_record");
    private final NamespacedKey transferExternalKey = new NamespacedKey(this, "neo_transfer_external");

    private final PaperDogInventory inventory = new PaperDogInventory(this, profileKey, inventoryKey, transferErrorKey);
    private final PaperDogTag dogTag = new PaperDogTag(this, inventory::profile, this::savedOriginMoment, dogTagKey);
    private final PaperDogLooks looks = new PaperDogLooks(inventory::profile, sonicBarkKey);
    private final PaperDogSize size = new PaperDogSize(inventory::profile, new NamespacedKey(this, "ankle_biter_size"),
            getLogger());
    private final PaperSittingPose pose = new PaperSittingPose(getLogger());
    private final PaperDogQuirks quirks = new PaperDogQuirks(inventory::profile, new NamespacedKey(this, "quirk"), pose);

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(inventory, this);
        getServer().getPluginManager().registerEvents(new PaperDogBite(inventory::profile), this);
        getServer().getPluginManager().registerEvents(new PaperDogBreath(inventory::profile), this);
        getServer().getPluginManager().registerEvents(looks, this);
        getServer().getScheduler().runTaskTimer(this, looks::tick, 1, 1);
        getServer().getPluginManager().registerEvents(size, this);
        getServer().getScheduler().runTaskTimer(this, size::tick, 1, 1);
        getServer().getPluginManager().registerEvents(quirks, this);
        getServer().getScheduler().runTaskTimer(this, quirks::tick, 1, 1);
        var bedGuard = new PaperBedGuard(inventory::profile, pose::isToldToSit);
        getServer().getScheduler().runTaskTimer(this, bedGuard::look, BedGuard.LOOK_INTERVAL_TICKS,
                BedGuard.LOOK_INTERVAL_TICKS);
        dogTag.enable();
        for (var world : getServer().getWorlds()) {
            var chunks = new HashMap<ChunkPosition, List<Wolf>>();
            for (Wolf wolf : world.getEntitiesByClass(Wolf.class)) {
                reportUnusableProfile(wolf);
                looks.add(wolf);
                size.add(wolf);
                quirks.add(wolf);
                if (needsImport(wolf)) {
                    var location = wolf.getLocation();
                    var chunk = new ChunkPosition(location.getBlockX() >> 4, location.getBlockZ() >> 4);
                    chunks.computeIfAbsent(chunk, unused -> new ArrayList<>()).add(wolf);
                }
            }
            chunks.forEach((chunk, wolves) -> importOnLoad(world.getWorldPath(), chunk.x(), chunk.z(), wolves));
        }
    }

    @Override
    public void onDisable() {
        inventory.closeAll();
        quirks.stop();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        var wolves = event.getEntities().stream().filter(Wolf.class::isInstance).map(Wolf.class::cast).toList();
        wolves.forEach(this::reportUnusableProfile);
        var candidates = wolves.stream().filter(this::needsImport).toList();
        if (!candidates.isEmpty()) {
            var chunk = event.getChunk();
            importOnLoad(event.getWorld().getWorldPath(), chunk.getX(), chunk.getZ(), candidates);
        }
    }

    private void importOnLoad(Path dimension, int chunkX, int chunkZ, List<Wolf> candidates) {
        var imported = NativeDogTransfer.readNeoForgeChunk(dimension, chunkX, chunkZ,
                ItemStack::deserializeItemsFromBytes);
        for (Wolf wolf : candidates) {
            var saved = imported.dogs().get(wolf.getUniqueId());
            String reason = saved == null ? imported.problem() : saved.problem();
            if (reason != null) {
                recordTransferProblem(wolf, reason, dimension, imported.backup());
            }
            if (saved != null) {
                var data = wolf.getPersistentDataContainer();
                if (saved.profile() != null) {
                    data.set(profileKey, PersistentDataType.STRING, saved.profile());
                }
                if (saved.paperInventory() != null && !data.has(inventoryKey)) {
                    data.set(inventoryKey, PersistentDataType.BYTE_ARRAY, saved.paperInventory());
                }
                if (saved.dogTag()) {
                    data.set(dogTagKey, PersistentDataType.BOOLEAN, true);
                }
                if (saved.originMoment() != null) {
                    data.set(originMomentKey, PersistentDataType.STRING, saved.originMoment());
                }
                if (saved.sonicBarkLast() != null) {
                    data.set(sonicBarkKey, PersistentDataType.LONG, saved.sonicBarkLast());
                }
                looks.add(wolf);
                size.add(wolf);
                quirks.add(wolf);
            } else if (reason == null) {
                getServer().getScheduler().runTask(this, () -> assign(wolf, DogOrigin.TAMED_BEFORE_DOGGO));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (event.getEntity() instanceof Wolf wolf) {
            getServer().getScheduler().runTask(this, () -> {
                if (!event.isCancelled()) {
                    assign(wolf, DogOrigin.TAMED);
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBirth(EntityBreedEvent event) {
        if (event.getEntity() instanceof Wolf wolf) {
            getServer().getScheduler().runTask(this, () -> {
                if (!event.isCancelled()) {
                    assign(wolf, DogOrigin.BORN);
                }
            });
        }
    }

    /** Read-only. Covers wolves that needsImport skips because a profile is present; assign covers the rest. */
    private void reportUnusableProfile(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        if (wolf.isTamed() && data.has(profileKey, PersistentDataType.STRING)) {
            unusableProfiles.checkSavedProfile(wolf.getUniqueId(),
                    data.get(profileKey, PersistentDataType.STRING), getLogger()::warning);
        } else if (wolf.isTamed() && data.has(profileKey)) {
            // Another type under the profile key: assign() already counts it as present, so no reroll.
            unusableProfiles.checkNonTextProfile(wolf.getUniqueId(), getLogger()::warning);
        }
    }

    private boolean needsImport(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        if (data.has(transferErrorKey)) {
            String diagnostic = data.has(transferErrorKey, PersistentDataType.STRING)
                    ? data.get(transferErrorKey, PersistentDataType.STRING)
                    : "Unreadable transfer marker. Recovery data: BukkitValues." + transferErrorKey;
            warnTransferProblem(wolf, diagnostic);
            return false;
        }
        return wolf.isTamed() && !data.has(profileKey);
    }

    private void recordTransferProblem(Wolf wolf, String reason, Path dimension,
                                       NativeDogTransfer.ChunkBackup backup) {
        var data = wolf.getPersistentDataContainer();
        String location;
        if (backup.directory() != null) {
            location = dimension.relativize(backup.directory()) + " in source dimension " + wolf.getWorld().getKey();
        } else if (backup.embeddedRecord() != null) {
            data.set(transferRecordKey, PersistentDataType.BYTE_ARRAY, backup.embeddedRecord());
            if (backup.embeddedExternal() != null) {
                data.set(transferExternalKey, PersistentDataType.BYTE_ARRAY, backup.embeddedExternal());
            }
            location = "BukkitValues." + transferRecordKey;
        } else {
            location = "original entity region in " + dimension.resolve("entities");
        }
        String diagnostic = NativeDogTransfer.append(reason, backup.problem()) + ". Recovery data: " + location;
        data.set(transferErrorKey, PersistentDataType.STRING, diagnostic);
        warnTransferProblem(wolf, diagnostic);
    }

    private void warnTransferProblem(Wolf wolf, String diagnostic) {
        getLogger().warning("Wolf " + wolf.getUniqueId() + ": Doggo transfer: " + diagnostic);
    }

    private void assign(Wolf wolf, DogOrigin origin) {
        if (!wolf.isValid() || !wolf.isTamed()) {
            return;
        }
        var data = wolf.getPersistentDataContainer();
        reportUnusableProfile(wolf);
        initializer.initialize(wolf.getVariant().getKey().toString(), origin, true, data.has(profileKey) || data.has(transferErrorKey),
                        ThreadLocalRandom.current())
                .ifPresent(profile -> {
                    data.set(profileKey, PersistentDataType.STRING, DogProfileCodec.encode(profile));
                    if (origin.hasMoment()) {
                        data.set(originMomentKey, PersistentDataType.STRING, momentOf(wolf).encode());
                    }
                    looks.add(wolf);
                    size.add(wolf);
                    quirks.add(wolf);
                    if (wolf.getOwner() instanceof Player owner && owner.isOnline()) {
                        dogTag.sendMessage(owner, initializer.assignmentMessage(profile));
                    }
                });
    }

    private String savedOriginMoment(Wolf wolf) {
        var data = wolf.getPersistentDataContainer();
        return data.has(originMomentKey, PersistentDataType.STRING)
                ? data.get(originMomentKey, PersistentDataType.STRING) : null;
    }

    /** The Overworld's clock everywhere: the Nether has none, and the End has one of its own. */
    static DogMoment momentOf(Wolf wolf) {
        var place = wolf.getLocation();
        return new DogMoment(Bukkit.getWorlds().getFirst().getFullTime(), place.getBlockX(), place.getBlockY(),
                place.getBlockZ(), wolf.getWorld().getKey().toString());
    }

    private record ChunkPosition(int x, int z) {}
}
