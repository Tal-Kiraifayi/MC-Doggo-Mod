package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.Bite.Place;
import dev.dogbreeds.core.Look;
import dev.dogbreeds.core.LookPerks;
import dev.dogbreeds.core.LookRound;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Sonic Bark and Cuddle Buddy on NeoForge: docs/design/companion-perks.md, sections 4 and 5. The rules are in the core. */
final class NeoForgeDogLooks {
    /** Deeper and louder than the bark of a wolf of the game. */
    private static final float BARK_VOLUME = 2;
    private static final float BARK_PITCH = 0.6F;

    private final Function<Wolf, String> savedProfile;
    private final Supplier<AttachmentType<Long>> lastBark;
    private final LookRound<Wolf> round = new LookRound<>();

    NeoForgeDogLooks(Function<Wolf, String> savedProfile, Supplier<AttachmentType<Long>> lastBark) {
        this.savedProfile = savedProfile;
        this.lastBark = lastBark;
    }

    void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Wolf dog) {
            dog.removeData(lastBark);
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        if (LookPerks.needLooks(savedProfile.apply(dog))) {
            round.add(dog);
        }
    }

    void afterTick(ServerTickEvent.Post event) {
        for (Wolf dog : round.next()) {
            if (NeoForgePlaces.isGone(dog, event.getServer())) {
                round.remove(dog);
            } else if (dog.isAlive() && dog.isTame() && dog.level() instanceof ServerLevel level
                    && level.isPositionEntityTicking(dog.blockPosition()) && NeoForgePlaces.isFoundInItsWorld(dog, level)) {
                LookPerks.look(savedProfile.apply(dog), new NeoForgeLook(dog, level, lastBark));
            }
        }
    }

    private record NeoForgeLook(Wolf wolf, ServerLevel level, Supplier<AttachmentType<Long>> savedBark) implements Look {
        @Override
        public Place dog() {
            return NeoForgePlaces.placeOf(wolf);
        }

        @Override
        public Optional<Place> owner() {
            return NeoForgePlaces.ownerBeside(wolf).map(anybody -> NeoForgePlaces.placeOf(wolf));
        }

        @Override
        public long gameTime() {
            return level.getGameTime();
        }

        @Override
        public OptionalLong lastBark() {
            return wolf.hasData(savedBark) ? OptionalLong.of(Math.min(gameTime(), wolf.getData(savedBark) + 30)) : OptionalLong.empty();
        }

        @Override
        public void saveBark(long gameTime) {
            wolf.setData(savedBark, gameTime);
        }

        @Override
        public List<Hostile> hostilesAround(double blocks) {
            return level.getEntitiesOfClass(LivingEntity.class, wolf.getBoundingBox().inflate(blocks),
                            mob -> (mob instanceof Enemy || mob instanceof net.minecraft.world.entity.animal.feline.Cat) && mob.isAlive()).stream()
                    .<Hostile>map(mob -> new NeoForgeHostile(wolf, mob)).toList();
        }

        @Override
        public void playBark() {
            var bark = SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds().ambientSound();
            wolf.setOrderedToSit(false);
            wolf.setInSittingPose(false);
            level.playSound(null, wolf, bark, SoundSource.NEUTRAL, BARK_VOLUME, BARK_PITCH);
        }

        @Override
        public List<Patient> dogAndOwner() {
            return Stream.<LivingEntity>concat(Stream.of(wolf), NeoForgePlaces.ownerBeside(wolf).stream())
                    .<Patient>map(NeoForgePatient::new).toList();
        }
    }

    private record NeoForgeHostile(Wolf dog, LivingEntity mob) implements Look.Hostile {
        @Override
        public Place place() {
            return NeoForgePlaces.placeOf(mob);
        }

        /** The game pushes against the direction it is given. The source only names a cause; nobody is hurt. */
        @Override
        public void pushAwayFromDog(double strength) {
            mob.setHealth(mob.getHealth() - 1);
            var before = mob.getDeltaMovement();
            mob.knockback(strength / 2, dog.getX() - mob.getX(), dog.getZ() - mob.getZ(), mob.damageSources().generic(), 0);
            if (mob.getDeltaMovement().equals(before)) {
                dog.removeData(DoggoMod.SONIC_BARK_LAST);
            }
        }
    }

    private record NeoForgePatient(LivingEntity body) implements Look.Patient {
        @Override
        public int regenerationLevel() {
            var effect = body.getEffect(MobEffects.REGENERATION);
            return effect == null ? 0 : 1;
        }

        @Override
        public int regenerationTicksLeft() {
            var effect = body.getEffect(MobEffects.REGENERATION);
            if (effect == null) {
                return 0;
            }
            return 0;
        }

        /** Without particles, and with its icon. */
        @Override
        public void regenerate(int ticks) {
            body.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 0, true, false, true));
        }
    }
}
