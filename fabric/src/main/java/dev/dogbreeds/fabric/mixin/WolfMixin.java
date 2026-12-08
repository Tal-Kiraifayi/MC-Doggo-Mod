package dev.dogbreeds.fabric.mixin;

import dev.dogbreeds.fabric.WolfProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Wolf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Wolf.class)
abstract class WolfMixin implements WolfProfile {
    @Unique private static final String DOGGO_PROFILE_KEY = "mc_doggo_mod:profile";
    @Unique private String doggo$profile = "";
    @Unique private boolean doggo$newborn;

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void doggo$save(CompoundTag tag, CallbackInfo callback) {
        if (!doggo$profile.isEmpty()) {
            tag.putString(DOGGO_PROFILE_KEY, doggo$profile);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void doggo$load(CompoundTag tag, CallbackInfo callback) {
        doggo$profile = tag.getString(DOGGO_PROFILE_KEY);
    }

    @Inject(
            method = "getBreedOffspring(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/AgeableMob;)Lnet/minecraft/world/entity/animal/Wolf;",
            at = @At("RETURN"))
    private void doggo$markOffspring(ServerLevel level, AgeableMob mate, CallbackInfoReturnable<Wolf> callback) {
        if (callback.getReturnValue() instanceof WolfProfile puppy) {
            puppy.doggo$markNewborn();
        }
    }

    @Override
    public String doggo$getProfile() {
        return doggo$profile;
    }

    @Override
    public void doggo$setProfile(String profile) {
        doggo$profile = profile;
    }

    @Override
    public void doggo$markNewborn() {
        doggo$newborn = true;
    }

    @Override
    public boolean doggo$consumeNewborn() {
        boolean newborn = doggo$newborn;
        doggo$newborn = false;
        return newborn;
    }
}
