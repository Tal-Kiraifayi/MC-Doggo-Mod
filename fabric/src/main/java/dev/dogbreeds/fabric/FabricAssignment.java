package dev.dogbreeds.fabric;

import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogProfileCodec;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Wolf;

public final class FabricAssignment {
    private static final DogInitializer INITIALIZER = new DogInitializer();

    private FabricAssignment() {}

    public static void assign(Wolf wolf) {
        if (!(wolf.level() instanceof ServerLevel) || !wolf.isTame() || !wolf.isAlive()) {
            return;
        }
        WolfProfile data = (WolfProfile) wolf;
        if (!data.doggo$getProfile().isEmpty()) {
            return;
        }
        wolf.getVariant().unwrapKey().flatMap(key ->
                INITIALIZER.rollVanillaCoat(key.location().toString(), ThreadLocalRandom.current()))
                .ifPresent(profile -> {
                    data.doggo$setProfile(DogProfileCodec.encode(profile));
                    if (wolf.getOwner() instanceof ServerPlayer owner) {
                        owner.displayClientMessage(Component.literal(INITIALIZER.assignmentMessage(profile)), true);
                    }
                });
    }
}
