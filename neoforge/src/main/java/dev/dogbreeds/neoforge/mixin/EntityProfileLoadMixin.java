package dev.dogbreeds.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.logging.LogUtils;
import dev.dogbreeds.neoforge.DogProfileAttachment;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityProfileLoadMixin {
    @Unique
    private static final Logger DOGGO_LOGGER = LogUtils.getLogger();

    @WrapOperation(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/ValueInput;child(Ljava/lang/String;)Ljava/util/Optional;"))
    private Optional<ValueInput> doggo$upgradeLegacyProfile(
            ValueInput input, String key, Operation<Optional<ValueInput>> original) {
        var child = original.call(input, key);
        if (!((Object) this instanceof Wolf wolf) || !AttachmentHolder.ATTACHMENTS_NBT_KEY.equals(key)) {
            return child;
        }
        return DogProfileAttachment.upgradeLegacyInput(input, key, wolf.getUUID(), DOGGO_LOGGER::warn)
                .or(() -> child);
    }
}
