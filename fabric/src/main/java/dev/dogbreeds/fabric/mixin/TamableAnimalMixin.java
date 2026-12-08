package dev.dogbreeds.fabric.mixin;

import dev.dogbreeds.fabric.FabricAssignment;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TamableAnimal.class)
abstract class TamableAnimalMixin {
    @Inject(method = "tame", at = @At("TAIL"))
    private void doggo$onTame(Player player, CallbackInfo callback) {
        if ((Object) this instanceof Wolf wolf) {
            FabricAssignment.assign(wolf);
        }
    }
}
