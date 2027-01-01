package dev.dogbreeds.paper;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import dev.dogbreeds.core.DogSize;
import dev.dogbreeds.core.LookRound;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.plugin.Plugin;

/**
 * The size of a dog on Paper: docs/design/companion-perks.md, section 3. The rule is {@link DogSize}. The size is one
 * transient modifier on the game's scale attribute, which Paper sends to every client, modded or not. It is set in
 * {@link #sync} only, from the dog's state, and each dog is looked at again and again, so growing up and a lost perk show.
 * <p>
 * The game refreshes a changed attribute, and with it the dog's box, only at the end of the dog's tick, after its check for
 * a wall. A dog that loads sitting against a block would take a point of damage in its first tick and stand up. So after a
 * change the box is refreshed at once, with the one call that Paper's API lacks, by name as in {@link PaperSittingPose}.
 * <p>
 * Not inside {@link EntityAddToWorldEvent}: the chunk system is updating the dog's section there, and the refresh ends in a
 * position update that Paper refuses with an error in the log. A dog from a save gets its box in {@link EntitiesLoadEvent}
 * (called from the chunk's load callback, outside that update and before the chunk ticks entities). A dog added otherwise
 * gets it in the next tick; it is looked at in between only if it is already ticking.
 */
final class PaperDogSize implements Listener {
    private final Function<Wolf, String> savedProfile;
    private final NamespacedKey modifierKey;
    private final LookRound<Wolf> round = new LookRound<>();
    private final Plugin plugin;
    private final Logger logger;
    private boolean cannotRefreshTheBox;

    PaperDogSize(Function<Wolf, String> savedProfile, NamespacedKey modifierKey, Plugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.savedProfile = savedProfile;
        this.modifierKey = modifierKey;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(EntitiesLoadEvent event) {
        for (var entity : event.getEntities()) {
            if (entity instanceof Wolf dog && dog.isValid()) {
                round.add(dog);
                sync(dog);
                if (hasSize(dog)) {
                    refreshTheBox(dog);
                }
            }
        }
    }

    /** Call this for a dog that is being added to the world, or that gets its profile: the box follows in the next tick. */
    void add(Wolf dog) {
        round.add(dog);
        if (sync(dog)) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (dog.isValid()) {
                    refreshTheBox(dog);
                }
            });
        }
    }

    private boolean hasSize(Wolf dog) {
        var scale = dog.getAttribute(Attribute.SCALE);
        return scale != null && scale.getModifier(modifierKey) != null;
    }

    /** Call this once in each tick. */
    void tick() {
        for (Wolf dog : round.next()) {
            if (dog.isValid()) {
                if (sync(dog)) {
                    refreshTheBox(dog);
                }
            } else {
                round.remove(dog);
            }
        }
    }

    /**
     * Setting the same size twice changes nothing, and other modifiers of the scale stay as they are.
     *
     * @return whether the modifier changed, so that the box has to follow
     */
    private boolean sync(Wolf dog) {
        var scale = dog.getAttribute(Attribute.SCALE);
        if (scale == null) {
            return false;
        }
        double factor = DogSize.factor(savedProfile.apply(dog), dog.isAdult());
        var current = scale.getModifier(modifierKey);
        if (factor == 1) {
            if (current != null) {
                scale.removeModifier(modifierKey);
                return true;
            }
            return false;
        }
        double amount = factor - 1;
        if (current != null && current.getAmount() == amount) {
            return false;
        }
        if (current != null) {
            scale.removeModifier(modifierKey);
        }
        scale.addTransientModifier(new AttributeModifier(modifierKey, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        return true;
    }

    /** Where the server differs, the log says so once and the dog gets its box at the end of its tick, as without this. */
    private void refreshTheBox(Wolf dog) {
        if (cannotRefreshTheBox) {
            return;
        }
        try {
            var handle = dog.getClass().getMethod("getHandle").invoke(dog);
            handle.getClass().getMethod("refreshDimensions").invoke(handle);
        } catch (ReflectiveOperationException | RuntimeException differs) {
            cannotRefreshTheBox = true;
            logger.log(Level.WARNING, "A dog's size shows a tick late, because this server differs.", differs);
        }
    }
}
