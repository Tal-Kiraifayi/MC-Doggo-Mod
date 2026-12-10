package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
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

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        for (var world : getServer().getWorlds()) {
            for (Wolf wolf : world.getEntitiesByClass(Wolf.class)) {
                queuePreviouslyTamed(wolf);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        for (var entity : event.getEntities()) {
            if (entity instanceof Wolf wolf) {
                queuePreviouslyTamed(wolf);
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

    private void queuePreviouslyTamed(Wolf wolf) {
        if (wolf.isTamed()) {
            getServer().getScheduler().runTask(this, () -> assign(wolf, DogOrigin.TAMED_BEFORE_DOGGO));
        }
    }

    private void assign(Wolf wolf, DogOrigin origin) {
        if (!wolf.isValid()) {
            return;
        }
        var data = wolf.getPersistentDataContainer();
        initializer.initialize(wolf.getVariant().getKey().toString(), origin, wolf.isTamed(),
                        data.has(profileKey), ThreadLocalRandom.current())
                .ifPresent(profile -> {
                    data.set(profileKey, PersistentDataType.STRING, DogProfileCodec.encode(profile));
                    if (wolf.getOwner() instanceof Player owner && owner.isOnline()) {
                        owner.sendActionBar(Component.text(initializer.assignmentMessage(profile)));
                    }
                });
    }
}
