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

/**
 * The size of a dog on Paper: docs/design/companion-perks.md, section 3. The rule is {@link DogSize}. The size is one
 * transient modifier on the game's scale attribute, which Paper sends to every client, modded or not. It is set in
 * {@link #sync} only, from the dog's state, and each dog is looked at again and again, so growing up and a lost perk show.
 * <p>
 * The game refreshes a changed attribute, and with it the dog's box, only at the end of the dog's tick, after its check for
 * a wall. A dog that loads sitting against a block would take a point of damage in its first tick and stand up. So after a
 * change the box is refreshed at once, with the one call that Paper's API lacks, by name as in {@link PaperSittingPose}.
 */
final class PaperDogSize implements Listener {
    private final Function<Wolf, String> savedProfile;
    private final NamespacedKey modifierKey;
    private final LookRound<Wolf> round = new LookRound<>();
    private final Logger logger;
    private boolean cannotRefreshTheBox;

    PaperDogSize(Function<Wolf, String> savedProfile, NamespacedKey modifierKey, Logger logger) {
        this.logger = logger;
        this.savedProfile = savedProfile;
        this.modifierKey = modifierKey;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        round.add(dog);
        sync(dog);
    }

    /** Call this once in each tick. */
    void tick() {
        for (Wolf dog : round.next()) {
            if (dog.isValid()) {
                sync(dog);
            } else {
                round.remove(dog);
            }
        }
    }

    /** Setting the same size twice changes nothing, and other modifiers of the scale stay as they are. */
    void sync(Wolf dog) {
        var scale = dog.getAttribute(Attribute.SCALE);
        if (scale == null) {
            return;
        }
        double factor = DogSize.factor(savedProfile.apply(dog), dog.isAdult());
        var current = scale.getModifier(modifierKey);
        if (factor == 1) {
            if (current != null) {
                scale.removeModifier(modifierKey);
                refreshTheBox(dog);
            }
            return;
        }
        double amount = factor - 1;
        if (current != null && current.getAmount() == amount) {
            return;
        }
        if (current != null) {
            scale.removeModifier(modifierKey);
        }
        scale.addTransientModifier(new AttributeModifier(modifierKey, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
        refreshTheBox(dog);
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
