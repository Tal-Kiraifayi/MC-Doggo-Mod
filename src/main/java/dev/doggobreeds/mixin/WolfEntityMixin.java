package dev.doggobreeds.mixin;

import dev.doggobreeds.BreedDog;
import dev.doggobreeds.DogBreed;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WolfEntity.class)
abstract class WolfEntityMixin implements BreedDog {
    @Unique private static final String DOGGO_BREED_KEY = "doggo_breeds:breed";
    @Unique private static final TrackedData<String> DOGGO_BREED =
            DataTracker.registerData(WolfEntity.class, TrackedDataHandlerRegistry.STRING);
    @Unique private static final Identifier DOGGO_SCALE = Identifier.of("doggo_breeds", "breed_scale");
    @Unique private static final Identifier DOGGO_QUIRK = Identifier.of("doggo_breeds", "breed_quirk");
    @Unique private boolean doggo$noticedHostile;

    @Inject(method = "initDataTracker", at = @At("TAIL"))
    private void doggo$trackBreed(DataTracker.Builder builder, CallbackInfo ci) {
        builder.add(DOGGO_BREED, "");
    }

    @Override
    public DogBreed doggo$getBreed() {
        return DogBreed.fromId(doggo$wolf().getDataTracker().get(DOGGO_BREED));
    }

    @Override
    public void doggo$setBreed(DogBreed breed) {
        WolfEntity wolf = doggo$wolf();
        DogBreed previous = doggo$getBreed();
        if (previous != null && previous.attribute() != null) {
            doggo$setModifier(previous.attribute(), DOGGO_QUIRK, 0);
        }

        wolf.getDataTracker().set(DOGGO_BREED, breed == null ? "" : breed.id());
        doggo$setModifier(EntityAttributes.GENERIC_SCALE, DOGGO_SCALE, breed == null ? 0 : breed.scale() - 1);
        if (breed != null && breed.attribute() != null) {
            doggo$setModifier(breed.attribute(), DOGGO_QUIRK, breed.bonus());
        }
        if (wolf.getHealth() > wolf.getMaxHealth()) {
            wolf.setHealth(wolf.getMaxHealth());
        }
    }

    @Inject(method = "tryTame", at = @At("TAIL"))
    private void doggo$revealBreed(PlayerEntity player, CallbackInfo ci) {
        WolfEntity wolf = doggo$wolf();
        if (wolf.getWorld().isClient || !wolf.isTamed() || doggo$getBreed() != null) {
            return;
        }
        DogBreed breed = DogBreed.random(wolf.getRandom());
        doggo$setBreed(breed);
        wolf.setHealth(wolf.getMaxHealth());
        player.sendMessage(Text.translatable("message.doggo_breeds.tamed",
                breed.displayName(), breed.quirkDescription()), true);
    }

    @Inject(method = "writeCustomDataToNbt", at = @At("TAIL"))
    private void doggo$saveBreed(NbtCompound nbt, CallbackInfo ci) {
        DogBreed breed = doggo$getBreed();
        if (breed != null) {
            nbt.putString(DOGGO_BREED_KEY, breed.id());
        }
    }

    @Inject(method = "readCustomDataFromNbt", at = @At("TAIL"))
    private void doggo$loadBreed(NbtCompound nbt, CallbackInfo ci) {
        WolfEntity wolf = doggo$wolf();
        DogBreed breed = DogBreed.fromId(nbt.getString(DOGGO_BREED_KEY));
        if (wolf.isTamed() && !nbt.contains(DOGGO_BREED_KEY)) {
            breed = DogBreed.fromExistingDog(wolf.getUuid().hashCode());
        }
        doggo$setBreed(breed);
        if (nbt.contains("Health")) {
            // Vanilla loads health before the Mastiff's maximum health bonus is restored.
            wolf.setHealth(nbt.getFloat("Health"));
        }
    }

    @Inject(method = "createChild(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/passive/PassiveEntity;)Lnet/minecraft/entity/passive/WolfEntity;",
            at = @At("RETURN"))
    private void doggo$inheritBreed(ServerWorld world, PassiveEntity mate, CallbackInfoReturnable<WolfEntity> cir) {
        WolfEntity puppy = cir.getReturnValue();
        if (puppy == null || !(mate instanceof BreedDog otherDog)) {
            return;
        }
        DogBreed breed = DogBreed.inherit(doggo$getBreed(), otherDog.doggo$getBreed(), world.getRandom());
        ((BreedDog) puppy).doggo$setBreed(breed);
        puppy.setHealth(puppy.getMaxHealth());
    }

    @ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
    private float doggo$insulateHusky(float amount, DamageSource source) {
        if (doggo$getBreed() == DogBreed.HUSKY && source.isOf(DamageTypes.FREEZE)) {
            return amount * 0.25F;
        }
        return amount;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void doggo$tickQuirks(CallbackInfo ci) {
        WolfEntity wolf = doggo$wolf();
        if (!(wolf.getWorld() instanceof ServerWorld world) || !wolf.isAlive()) {
            return;
        }
        DogBreed breed = doggo$getBreed();
        int ticks = wolf.age + wolf.getId();
        if (breed == DogBreed.GOLDEN_RETRIEVER && ticks % 100 == 0 && wolf.isInSittingPose()
                && wolf.getOwner() instanceof PlayerEntity owner && wolf.squaredDistanceTo(owner) <= 16) {
            wolf.heal(1);
        }
        if (breed == DogBreed.POMERANIAN && ticks % 40 == 0) {
            boolean hostileNearby = wolf.isInSittingPose() && !world.getEntitiesByClass(
                    HostileEntity.class, wolf.getBoundingBox().expand(6),
                    hostile -> hostile.isAlive() && wolf.squaredDistanceTo(hostile) <= 36 && wolf.canSee(hostile)
            ).isEmpty();
            if (hostileNearby && !doggo$noticedHostile) {
                wolf.playSound(SoundEvents.ENTITY_WOLF_GROWL, 0.8F, 1.6F);
            }
            doggo$noticedHostile = hostileNearby;
        }
    }

    @Unique
    private void doggo$setModifier(RegistryEntry<EntityAttribute> attribute, Identifier id, double value) {
        EntityAttributeInstance instance = doggo$wolf().getAttributeInstance(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (value != 0) {
            instance.addTemporaryModifier(new EntityAttributeModifier(id, value, EntityAttributeModifier.Operation.ADD_VALUE));
        }
    }

    @Unique
    private WolfEntity doggo$wolf() {
        return (WolfEntity) (Object) this;
    }
}
