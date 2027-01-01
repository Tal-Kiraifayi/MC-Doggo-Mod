package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite.Place;
import dev.dogbreeds.core.QuirkDog;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.level.biome.Biome;

/** One dog of the game, as the quirks see and move it: docs/design/quirks.md, section 3. */
final class NeoForgeQuirkDog implements QuirkDog {
    /** Stronger than following its owner (6), weaker than sitting (2). */
    private static final int GOAL_PRIORITY = 5;
    /** Of a wolf of the game. */
    private static final float VOLUME = 0.4F;
    private static final byte SHAKE = 8;
    private static final byte STOP_SHAKING = 56;

    private final Wolf wolf;
    private final Goal goal = new QuirkGoal();
    private Place destination;
    private double speed;

    NeoForgeQuirkDog(Wolf wolf) {
        this.wolf = wolf;
    }

    private ServerLevel level() {
        return (ServerLevel) wolf.level();
    }

    @Override
    public UUID id() {
        return wolf.getUUID();
    }

    @Override
    public Object animal() {
        return wolf;
    }

    /** Dogs of a closed world are forgotten by {@link NeoForgeDogQuirks#onStopped}, so this asks with their own server. */
    @Override
    public boolean isGone() {
        return NeoForgePlaces.isGone(wolf, wolf.level().getServer());
    }

    @Override
    public boolean isAwake() {
        return wolf.isAlive() && wolf.isTame() && !wolf.isNoAi() && level().isPositionEntityTicking(wolf.blockPosition())
                && NeoForgePlaces.isFoundInItsWorld(wolf, level());
    }

    @Override
    public boolean isFree() {
        return !wolf.isOrderedToSit() && wolf.getTarget() == null && !wolf.isAngry() && wolf.getHealth() >= wolf.getMaxHealth()
                && !wolf.isLeashed() && !wolf.isPassenger() && !wolf.isInLove();
    }

    @Override
    public Place place() {
        return NeoForgePlaces.placeOf(wolf);
    }

    @Override
    public Optional<Owner> owner() {
        return NeoForgePlaces.ownerBeside(wolf).filter(owner -> !owner.isSpectator()).map(NeoForgeQuirkDog::asOwner);
    }

    private static Owner asOwner(LivingEntity owner) {
        return new Owner(owner.getUUID(), NeoForgePlaces.placeOf(owner), !owner.isSleeping() && !owner.isPassenger(),
                owner.isSprinting(), owner.isInWater());
    }

    @Override
    public OptionalLong sunClock() {
        var world = level().dimensionType();
        return world.hasFixedTime() || !world.hasSkyLight() ? OptionalLong.empty()
                : OptionalLong.of(level().getDefaultClockTime());
    }

    @Override
    public boolean isInSnow() {
        var feet = wolf.blockPosition();
        return level().getBlockState(feet).is(BlockTags.SNOW) || level().getBlockState(feet.below()).is(BlockTags.SNOW)
                || level().precipitationAt(feet) == Biome.Precipitation.SNOW;
    }

    @Override
    public boolean isInWater() {
        return wolf.isInWater();
    }

    @Override
    public boolean isInRain() {
        return level().isRainingAt(wolf.blockPosition());
    }

    @Override
    public boolean isOnGround() {
        return wolf.onGround();
    }

    @Override
    public boolean isWalking() {
        return !wolf.getNavigation().isDone();
    }

    @Override
    public List<Prey> chickensAround(double blocks) {
        return level().getEntitiesOfClass(Chicken.class, wolf.getBoundingBox().inflate(blocks), LivingEntity::isAlive).stream()
                .<Prey>map(chicken -> new NeoForgePrey(wolf, chicken)).toList();
    }

    @Override
    public void begin() {
        wolf.goalSelector.addGoal(GOAL_PRIORITY, goal);
    }

    /** Leaves its speed alone: whoever hit the dog pushed it. */
    @Override
    public void end() {
        if (destination != null) {
            wolf.getNavigation().stop();
        }
        wolf.goalSelector.removeGoal(goal);
        standUp();
    }

    @Override
    public void walkTo(Place place, double atSpeed) {
        destination = place;
        speed = atSpeed;
        wolf.getNavigation().moveTo(place.x(), place.y(), place.z(), 0, atSpeed);
    }

    @Override
    public void stop() {
        destination = null;
        wolf.getNavigation().stop();
        wolf.setDeltaMovement(0, wolf.getDeltaMovement().y, 0);
    }

    @Override
    public void leap(double x, double up, double z) {
        wolf.setDeltaMovement(x, up, z);
    }

    @Override
    public void lookAt(Place place) {
        wolf.getLookControl().setLookAt(place.x(), place.y(), place.z());
    }

    @Override
    public void sit() {
        wolf.setInSittingPose(true);
    }

    @Override
    public void standUp() {
        wolf.setInSittingPose(wolf.isOrderedToSit());
    }

    @Override
    public void play(Noise noise) {
        play(soundOf(noise));
    }

    private void play(SoundEvent sound) {
        level().playSound(null, wolf.getX(), wolf.getY(), wolf.getZ(), sound, SoundSource.NEUTRAL, VOLUME, 1);
    }

    private SoundEvent soundOf(Noise noise) {
        var variant = Optional.ofNullable(wolf.get(DataComponents.WOLF_SOUND_VARIANT)).map(Holder::value)
                .orElseGet(() -> SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC));
        var voice = wolf.isBaby() ? variant.babySounds() : variant.adultSounds();
        return switch (noise) {
            case BARK -> voice.ambientSound().value();
            case PANT -> voice.pantSound().value();
            case WHINE -> voice.whineSound().value();
            case SNEEZE -> SoundEvents.PANDA_SNEEZE;
            case SPLASH -> SoundEvents.GENERIC_SPLASH;
        };
    }

    /** The picture comes from the player's own game. The sound does not. */
    @Override
    public void shake() {
        level().broadcastEntityEvent(wolf, SHAKE);
        play(SoundEvents.WOLF_SHAKE);
    }

    @Override
    public void stopShaking() {
        level().broadcastEntityEvent(wolf, STOP_SHAKING);
    }

    @Override
    public void dropSnowflakes() {
        level().sendParticles(ParticleTypes.SNOWFLAKE, wolf.getX(), wolf.getY() + 0.8, wolf.getZ(), 4, 0.3, 0.1, 0.3, 0.05);
    }

    @Override
    public void showThreeHearts() {
        level().sendParticles(ParticleTypes.HEART, wolf.getX(), wolf.getY() + 1, wolf.getZ(), 3, 0.3, 0.2, 0.3, 0);
    }

    /** Keeps the game's own goals of the same kind from starting. */
    private final class QuirkGoal extends Goal {
        private QuirkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        /** The goal that had to stop for this one, following its owner, took the way along with it. */
        @Override
        public void start() {
            if (destination != null) {
                walkTo(destination, speed);
            }
        }

        /** Something stronger moves the dog now. */
        @Override
        public void stop() {
            destination = null;
        }
    }

    private record NeoForgePrey(Wolf dog, Chicken chicken) implements Prey {
        @Override
        public Place place() {
            return NeoForgePlaces.placeOf(chicken);
        }

        @Override
        public boolean isThere() {
            return chicken.isAlive() && chicken.level() == dog.level();
        }

        @Override
        public boolean isSeen() {
            return dog.hasLineOfSight(chicken);
        }
    }
}
