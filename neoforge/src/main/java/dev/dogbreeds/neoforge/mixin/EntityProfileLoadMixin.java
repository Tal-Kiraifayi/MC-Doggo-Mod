package dev.dogbreeds.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.dogbreeds.neoforge.DogProfileAttachment;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class EntityProfileLoadMixin {
    @SuppressWarnings("deprecation")
    @WrapOperation(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/storage/ValueInput;child(Ljava/lang/String;)Ljava/util/Optional;"))
    private Optional<ValueInput> doggo$upgradeLegacyProfile(
            ValueInput input, String key, Operation<Optional<ValueInput>> original) {
        var child = original.call(input, key);
        if (!((Object) this instanceof Wolf) || !AttachmentHolder.ATTACHMENTS_NBT_KEY.equals(key)) {
            return child;
        }
        return input.read(key, CompoundTag.CODEC)
                .flatMap(DogProfileAttachment::upgradeLegacy)
                .map(migrated -> TagValueInput.create(ProblemReporter.DISCARDING, input.lookup(), migrated))
                .or(() -> child);
    }
}
