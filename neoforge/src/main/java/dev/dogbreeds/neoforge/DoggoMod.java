package dev.dogbreeds.neoforge;

import com.mojang.serialization.Codec;
import dev.dogbreeds.core.DogInitializer;
import dev.dogbreeds.core.DogProfileCodec;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.AnimalTameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(DoggoMod.MOD_ID)
public final class DoggoMod {
    public static final String MOD_ID = "mc_doggo_mod";
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);
    private static final Supplier<AttachmentType<String>> PROFILE = ATTACHMENTS.register(
            "profile", () -> AttachmentType.builder(() -> "").serialize(Codec.STRING).build());

    private final DogInitializer initializer = new DogInitializer();
    private final Queue<Supplier<? extends Entity>> pending = new ArrayDeque<>();

    public DoggoMod(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onTame);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBirth);
        NeoForge.EVENT_BUS.addListener(this::afterTick);
    }

    private void onTame(AnimalTameEvent event) {
        if (event.getAnimal() instanceof Wolf wolf && wolf.level() instanceof ServerLevel) {
            pending.add(() -> event.isCanceled() ? null : wolf);
        }
    }

    private void onBirth(BabyEntitySpawnEvent event) {
        if (event.getParentA() instanceof Wolf parent && parent.level() instanceof ServerLevel) {
            pending.add(() -> event.isCanceled() ? null : event.getChild());
        }
    }

    private void afterTick(ServerTickEvent.Post event) {
        for (Supplier<? extends Entity> candidate; (candidate = pending.poll()) != null; ) {
            if (candidate.get() instanceof Wolf wolf && wolf.level() instanceof ServerLevel level
                    && level.getServer() == event.getServer() && level.getEntity(wolf.getUUID()) == wolf
                    && wolf.isTame() && wolf.isAlive() && !wolf.hasData(PROFILE)) {
                assign(wolf);
            }
        }
    }

    private void assign(Wolf wolf) {
        wolf.getVariant().unwrapKey().flatMap(key ->
                initializer.rollVanillaCoat(key.location().toString(), ThreadLocalRandom.current()))
                .ifPresent(profile -> {
                    wolf.setData(PROFILE, DogProfileCodec.encode(profile));
                    if (wolf.getOwner() instanceof ServerPlayer owner) {
                        owner.displayClientMessage(Component.literal(initializer.assignmentMessage(profile)), true);
                    }
                });
    }
}
