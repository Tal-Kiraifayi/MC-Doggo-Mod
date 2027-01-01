package dev.dogbreeds.paper;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import dev.dogbreeds.core.Bite.Place;
import dev.dogbreeds.core.Look;
import dev.dogbreeds.core.LookPerks;
import dev.dogbreeds.core.LookRound;
import dev.dogbreeds.core.PerkTargets;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.stream.Stream;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Wolf;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Sonic Bark and Cuddle Buddy on Paper: docs/design/companion-perks.md, sections 4 and 5. The rules are in the core. */
final class PaperDogLooks implements Listener {
    /** Deeper and louder than the bark of a wolf of the game. */
    private static final float BARK_VOLUME = 2;
    private static final float BARK_PITCH = 0.6F;

    private final Function<Wolf, String> savedProfile;
    private final NamespacedKey lastBarkKey;
    private final LookRound<Wolf> round = new LookRound<>();

    PaperDogLooks(Function<Wolf, String> savedProfile, NamespacedKey lastBarkKey) {
        this.savedProfile = savedProfile;
        this.lastBarkKey = lastBarkKey;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) {
        if (event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        if (LookPerks.needLooks(savedProfile.apply(dog))) {
            round.add(dog);
        }
    }

    /** Call this once in each tick. */
    void tick() {
        for (Wolf dog : round.next()) {
            if (!dog.isValid()) {
                round.remove(dog);
            } else if (dog.isTamed() && dog.isTicking()) {
                LookPerks.look(savedProfile.apply(dog), new PaperLook(dog, lastBarkKey));
            }
        }
    }

    private record PaperLook(Wolf wolf, NamespacedKey lastBarkKey) implements Look {
        @Override
        public Place dog() {
            return PaperPlaces.placeOf(wolf);
        }

        @Override
        public Optional<Place> owner() {
            return PaperPlaces.ownerBeside(wolf).map(PaperPlaces::placeOf);
        }

        @Override
        public long gameTime() {
            return wolf.getWorld().getGameTime();
        }

        @Override
        public OptionalLong lastBark() {
            var data = wolf.getPersistentDataContainer();
            return data.has(lastBarkKey, PersistentDataType.LONG)
                    ? OptionalLong.of(data.get(lastBarkKey, PersistentDataType.LONG)) : OptionalLong.empty();
        }

        @Override
        public void saveBark(long gameTime) {
            wolf.getPersistentDataContainer().set(lastBarkKey, PersistentDataType.LONG, gameTime);
        }

        @Override
        public List<Hostile> hostilesAround(double blocks) {
            return wolf.getNearbyEntities(blocks, blocks, blocks).stream()
                    .filter(mob -> mob instanceof Enemy && !mob.isDead())
                    .<Hostile>map(mob -> new PaperHostile(wolf, (Enemy) mob)).toList();
        }

        @Override
        public void playBark() {
            wolf.getWorld().playSound(wolf, Sound.ENTITY_WOLF_AMBIENT, SoundCategory.NEUTRAL, BARK_VOLUME, BARK_PITCH);
        }

        @Override
        public List<Patient> dogAndOwner() {
            return Stream.<LivingEntity>concat(Stream.of(wolf), PaperPlaces.ownerBeside(wolf).stream())
                    .<Patient>map(PaperPatient::new).toList();
        }
    }

    private record PaperHostile(Wolf dog, Enemy mob) implements Look.Hostile {
        @Override
        public Place place() {
            return PaperPlaces.placeOf(mob);
        }

        @Override
        public PerkTargets.Facts facts() {
            return PaperMobFacts.of(mob, dog);
        }

        /** The game pushes against the direction it is given. */
        @Override
        public void pushAwayFromDog(double strength) {
            var toDog = dog.getLocation().subtract(mob.getLocation());
            mob.knockback(strength, toDog.getX(), toDog.getZ());
        }
    }

    private record PaperPatient(LivingEntity body) implements Look.Patient {
        @Override
        public int regenerationLevel() {
            var effect = body.getPotionEffect(PotionEffectType.REGENERATION);
            return effect == null ? 0 : effect.getAmplifier() + 1;
        }

        @Override
        public int regenerationTicksLeft() {
            var effect = body.getPotionEffect(PotionEffectType.REGENERATION);
            if (effect == null) {
                return 0;
            }
            return effect.isInfinite() ? Integer.MAX_VALUE : effect.getDuration();
        }

        /** Without particles, and with its icon. */
        @Override
        public void regenerate(int ticks) {
            body.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, ticks, 0, true, false, true));
        }
    }
}
