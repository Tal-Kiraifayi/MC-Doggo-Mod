package dev.dogbreeds.paper;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import dev.dogbreeds.core.DogQuirks;
import java.util.function.Function;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/** The quirks on Paper: docs/design/quirks.md. The rules are in the core. */
final class PaperDogQuirks implements Listener {
    private final Function<Wolf, String> savedProfile;
    private final NamespacedKey goalKey;
    private final PaperSittingPose pose;
    private final DogQuirks quirks = new DogQuirks();

    PaperDogQuirks(Function<Wolf, String> savedProfile, NamespacedKey goalKey, PaperSittingPose pose) {
        this.savedProfile = savedProfile;
        this.goalKey = goalKey;
        this.pose = pose;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        quirks.add(savedProfile.apply(dog), new PaperQuirkDog(dog, goalKey, pose));
    }

    /** Call this once in each tick. */
    void tick() {
        quirks.tick();
    }

    /** The dogs live longer than a plugin that is turned off. */
    void stop() {
        quirks.stop();
    }
}
