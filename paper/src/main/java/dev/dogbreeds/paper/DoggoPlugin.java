package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DoggoPlugin extends JavaPlugin implements Listener {
    private final DogInitializer initializer = new DogInitializer();
    private final NamespacedKey profileKey = new NamespacedKey(this, "profile");
    private final NamespacedKey inventoryKey = new NamespacedKey(this, "bring_it");

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        for (var world : getServer().getWorlds()) {
            for (Wolf wolf : world.getEntitiesByClass(Wolf.class)) {
                if (needsImport(wolf)) {
                    var location = wolf.getLocation();
                    importOnLoad(world.getWorldPath(), location.getBlockX() >> 4,
                            location.getBlockZ() >> 4, List.of(wolf));
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        var candidates = event.getEntities().stream().filter(Wolf.class::isInstance)
                .map(Wolf.class::cast).filter(this::needsImport).toList();
        if (candidates.isEmpty()) {
            return;
        }
        var chunk = event.getChunk();
        importOnLoad(event.getWorld().getWorldPath(), chunk.getX(), chunk.getZ(), candidates);
    }

    private void importOnLoad(Path world, int chunkX, int chunkZ, List<Wolf> candidates) {
        Map<UUID, NativeDogTransfer.SavedDog> saved;
        try {
            saved = NativeDogTransfer.readNeoForgeChunk(world, chunkX, chunkZ);
        } catch (IOException | RuntimeException failure) {
            candidates.forEach(wolf -> warnImportFailure(wolf, failure));
            return;
        }
        candidates.forEach(wolf -> queuePreviouslyTamed(wolf, saved.get(wolf.getUniqueId())));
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

    private boolean needsImport(Wolf wolf) {
        return wolf.isTamed() && !wolf.getPersistentDataContainer().has(profileKey);
    }

    private void queuePreviouslyTamed(Wolf wolf, NativeDogTransfer.SavedDog saved) {
        if (saved != null) {
            var data = wolf.getPersistentDataContainer();
            data.set(profileKey, PersistentDataType.STRING, saved.profile());
            if (saved.paperInventory() != null && !data.has(inventoryKey)) {
                data.set(inventoryKey, PersistentDataType.BYTE_ARRAY, saved.paperInventory());
            }
            return;
        }
        getServer().getScheduler().runTask(this, () -> assign(wolf, DogOrigin.TAMED_BEFORE_DOGGO));
    }

    private void warnImportFailure(Wolf wolf, Exception failure) {
        getLogger().warning("Wolf " + wolf.getUniqueId() + ": skipped Doggo assignment because the saved entity "
                + "could not be checked for a NeoForge profile: " + failure.getMessage());
    }

    private void assign(Wolf wolf, DogOrigin origin) {
        if (!wolf.isValid() || !wolf.isTamed()) {
            return;
        }
        var data = wolf.getPersistentDataContainer();
        initializer.initialize(wolf.getVariant().getKey().toString(), origin, true, data.has(profileKey),
                        ThreadLocalRandom.current())
                .ifPresent(profile -> {
                    data.set(profileKey, PersistentDataType.STRING, DogProfileCodec.encode(profile));
                    if (wolf.getOwner() instanceof Player owner && owner.isOnline()) {
                        owner.sendActionBar(Component.text(initializer.assignmentMessage(profile)));
                    }
                });
    }
}
