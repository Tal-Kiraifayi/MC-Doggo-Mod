package dev.dogbreeds.neoforge.mixin;

import dev.dogbreeds.neoforge.DoggoMod;
import dev.dogbreeds.transfer.NativeDogTransfer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class PaperDogDataLoadMixin {
    @Inject(method = "load", at = @At("TAIL"))
    private void doggo$recoverPaperData(ValueInput input, CallbackInfo callback) {
        if ((Object) this instanceof Wolf wolf && wolf.level() instanceof ServerLevel) {
            input.read(NativeDogTransfer.PAPER_DATA, CompoundTag.CODEC)
                    .ifPresent(data -> DoggoMod.recoverPaperData(wolf, data));
        }
    }
}
