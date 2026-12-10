package dev.dogbreeds.paper;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogOrigin;
import dev.dogbreeds.core.DogProfileCodec;
import dev.dogbreeds.core.PortableDogProfile;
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
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class DoggoPlugin extends JavaPlugin implements Listener {
    private final DogInitializer initializer = new DogInitializer();
    private final NamespacedKey profileKey = new NamespacedKey(this, "profile");
    private final PaperDogInventory inventory = new PaperDogInventory(this, profileKey);

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(inventory, this);
        for (var world : getServer().getWorlds()) {
            for (Wolf wolf : world.getEntitiesByClass(Wolf.class)) {
                queuePreviouslyTamed(wolf);
            }
        }
    }

    @Override
    public void onDisable() {
        inventory.closeAll();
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
        if (!wolf.isValid() || !wolf.isTamed()) {
            return;
        }
        var data = wolf.getPersistentDataContainer();
        String local = data.has(profileKey, PersistentDataType.STRING)
                ? data.get(profileKey, PersistentDataType.STRING) : null;
        boolean hasProfile = reconcileProfile(wolf, data, data.has(profileKey), local);
        initializer.initialize(wolf.getVariant().getKey().toString(), origin, true, hasProfile,
                        ThreadLocalRandom.current())
                .ifPresent(profile -> {
                    String encoded = DogProfileCodec.encode(profile);
                    data.set(profileKey, PersistentDataType.STRING, encoded);
                    reconcileProfile(wolf, data, true, encoded);
                    if (wolf.getOwner() instanceof Player owner && owner.isOnline()) {
                        owner.sendActionBar(Component.text(initializer.assignmentMessage(profile)));
                    }
                });
    }

    private boolean reconcileProfile(Wolf wolf, PersistentDataContainer data, boolean hasProfile, String local) {
        return PortableDogProfile.reconcile(wolf.getScoreboardTags(), hasProfile, local, wolf::addScoreboardTag,
                profile -> data.set(profileKey, PersistentDataType.STRING, profile),
                problem -> getLogger().warning("Wolf " + wolf.getUniqueId() + ": " + problem));
    }
}
