package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogQuirks;
import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The quirks on NeoForge: docs/design/quirks.md. The rules are in the core. */
final class NeoForgeDogQuirks {
    private final Function<Wolf, String> savedProfile;
    private DogQuirks quirks = new DogQuirks();

    NeoForgeDogQuirks(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        quirks.add(savedProfile.apply(dog), new NeoForgeQuirkDog(dog));
    }

    void afterTick(ServerTickEvent.Post event) {
        quirks.tick();
    }

    /** In single player the mod lives longer than one server, and the next world has other dogs. */
    void onStopped(ServerStoppedEvent event) {
        quirks = new DogQuirks();
    }
}
