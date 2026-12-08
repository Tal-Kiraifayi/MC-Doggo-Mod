package dev.doggobreeds.mixin;

import dev.doggobreeds.BreedDog;
import dev.doggobreeds.DogBreed;
import net.minecraft.client.render.entity.WolfEntityRenderer;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WolfEntityRenderer.class)
abstract class WolfEntityRendererMixin {
    @Inject(method = "getTexture(Lnet/minecraft/entity/passive/WolfEntity;)Lnet/minecraft/util/Identifier;",
            at = @At("HEAD"), cancellable = true)
    private void doggo$useBreedCoat(WolfEntity wolf, CallbackInfoReturnable<Identifier> cir) {
        DogBreed breed = ((BreedDog) wolf).doggo$getBreed();
        if (breed != null) {
            cir.setReturnValue(breed.texture());
        }
    }
}
