package dev.dogbreeds.fabric.mixin;

import dev.dogbreeds.fabric.FabricAssignment;
import dev.dogbreeds.fabric.WolfProfile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void doggo$onSpawn(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue() && entity instanceof Wolf wolf
                && ((WolfProfile) wolf).doggo$consumeNewborn()) {
            FabricAssignment.assign(wolf);
        }
    }
}
