package doggofixture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * Sonic Bark and Cuddle Buddy on a real server (docs/design/companion-perks.md, sections 4 and 5). {@link #addTo} leaves a
 * dog behind for {@link #addAfterRestartTo}.
 */
final class LookPerkChecks {
    private static final String SONIC_BARK = "1|husky|COMPANION|husky|husky";
    private static final String CUDDLE_BUDDY = "1|dalmatian|COMPANION|dalmatian|dalmatian";
    private static final List<String> BREEDS_THAT_BARK = List.of("husky", "malamute", "american_eskimo_dog", "samoyed");

    private static final int BARK_WAIT = 600;
    /** A dog gets its turn about every 10 ticks. */
    private static final int TWO_LOOKS = 25;
    private static final int UNTIL_A_PUSHED_MOB_LIES_STILL = 40;
    private static final double LEAST_PUSH = 4;
    private static final double MOST_PUSH = 6.5;
    private static final double TOLERANCE = 0.01;
    private static final int ROW = -5;
    private static final int DOG = -6;
    /** Out of the other dog's reach. */
    private static final int REFUSED_DOG = 4;
    /** Of the default coat, four breeds in ten bark. So hardly one run in a hundred million gets none. */
    private static final int PUPPIES = 40;

    private static final int CUDDLE_TICKS = 200;
    /** Regeneration I heals one point in 50 ticks. */
    private static final double HEALED_IN_THAT_TIME = 4;
    /** The longest time left when they part, and the dog's turn before it. */
    private static final int LONGEST_REST = 115;

    private final PerkStage stage;
    private ServerPlayer owner;
    private ServerPlayer stranger;
    private Wolf dog;
    private Wolf refused;
    private Husk nearest;
    private Husk second;
    private Cow cow;
    private Vec3 nearestStood;
    private Vec3 secondStood;
    private Vec3 cowStood;
    private Long firstBark;
    private long givenBark;
    private final List<Wolf> puppies = new ArrayList<>();
    private Wolf otherDog;
    private double healthBefore;
    private long since;
    private MobEffectInstance stronger;
    private final SonicBarkRulingChecks rulings;

    LookPerkChecks(PerkStage stage) {
        this.stage = stage;
        rulings = new SonicBarkRulingChecks(stage);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, stage.closingIfItFails(this::mobsToPush))
                .then(() -> nearest.onGround() && second.onGround() && cow.onGround(), stage.closingIfItFails(this::dogComes))
                .then(() -> PerkStage.lastBark(dog) != null, stage.closingIfItFails(() -> firstBark = PerkStage.lastBark(dog)))
                .then(PerkStage.after(UNTIL_A_PUSHED_MOB_LIES_STILL), stage.closingIfItFails(this::barked))
                .then(() -> PerkStage.lastBark(dog) > givenBark, stage.closingIfItFails(this::barkedAgain))
                .then(() -> nearest.onGround(), stage.closingIfItFails(() -> dog = stage.dog(owner, SONIC_BARK, DOG, ROW)))
                .then(() -> PerkStage.lastBark(dog) != null, stage.closingIfItFails(() -> firstBark = PerkStage.lastBark(dog)))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::pushCancelled))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::leftOthersAlone))
                .then(() -> puppies.stream().anyMatch(puppy -> PerkStage.lastBark(puppy) != null),
                        stage.closingIfItFails(this::puppyBarked))
                .then(() -> regenerates(dog) && regenerates(otherDog) && regenerates(owner),
                        stage.closingIfItFails(this::cuddled))
                .then(PerkStage.after(CUDDLE_TICKS), stage.closingIfItFails(this::healed))
                .then(() -> !regenerates(dog) && !regenerates(otherDog), stage.closingIfItFails(this::parted))
                .then(() -> regenerates(dog), stage.closingIfItFails(() -> {}))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::strongerStayed));
    }

    void addAfterRestartTo(WaitingSteps steps) throws IOException {
        var lines = Files.readAllLines(dogFile());
        var saved = UUID.fromString(lines.get(0));
        stage.load();
        steps.then(() -> stage.world.getEntity(saved) != null, () ->
                stage.check(stage.world.getEntity(saved) instanceof Wolf wolf
                                && Long.valueOf(lines.get(1)).equals(PerkStage.lastBark(wolf)),
                        "Sonic Bark's wait survives a restart"));
    }

    private Path dogFile() {
        return stage.world.getServer().getWorldPath(LevelResource.ROOT).resolve("sonic-bark-fixture-dog");
    }

    /** The dog will stand at the west end of the row. The closest one is pushed east along it. */
    private void mobsToPush() {
        owner = stage.join("look_owner");
        stranger = stage.join("look_stranger");
        nearest = stage.pushable(EntityTypes.HUSK, DOG + 2, ROW);
        second = stage.pushable(EntityTypes.HUSK, DOG, ROW + 3);
        cow = stage.pushable(EntityTypes.COW, DOG, ROW - 1);
    }

    private void dogComes() {
        nearestStood = nearest.position();
        secondStood = second.position();
        cowStood = cow.position();
        dog = stage.dog(owner, SONIC_BARK, DOG, ROW);
        dog.setOrderedToSit(true);
        dog.setInSittingPose(true);
    }

    private void barked() {
        double pushed = nearest.getX() - nearestStood.x;
        stage.note("Sonic Bark pushed a husk " + String.format(java.util.Locale.ROOT, "%.2f", pushed) + " blocks");
        stage.check(pushed >= LEAST_PUSH && pushed <= MOST_PUSH && Math.abs(nearest.getZ() - nearestStood.z) < TOLERANCE,
                "Sonic Bark pushes the closest hostile mob about five blocks straight away from the dog");
        stage.check(stands(second, secondStood) && stands(cow, cowStood) && nearest.getHealth() == nearest.getMaxHealth(),
                "Sonic Bark pushes nobody else and hurts nobody");
        stage.check(firstBark != null && dog.isOrderedToSit() && dog.isInSittingPose(),
                "a sitting dog barks and stays sitting");
        stage.check(firstBark != null && firstBark.equals(PerkStage.lastBark(dog)),
                "Sonic Bark waits although a hostile mob is near");
        givenBark = stage.world.getGameTime() - BARK_WAIT + TWO_LOOKS;
        stage.giveLastBark(dog, givenBark);
    }

    private static boolean stands(LivingEntity mob, Vec3 where) {
        return mob.position().distanceTo(where) < TOLERANCE;
    }

    private void barkedAgain() {
        long waited = PerkStage.lastBark(dog) - givenBark;
        stage.check(waited >= BARK_WAIT && waited <= BARK_WAIT + TWO_LOOKS && !stands(second, secondStood),
                "Sonic Bark is ready again after 600 ticks");
        stage.clear();
        nearest = stage.pushable(EntityTypes.HUSK, DOG + 2, ROW);
        stage.leaveAlone(nearest);
        nearestStood = nearest.position();
    }

    private void pushCancelled() {
        stage.check(firstBark != null && firstBark.equals(PerkStage.lastBark(dog)) && stands(nearest, nearestStood),
                "a push of Sonic Bark that somebody else cancels moves nobody and uses up the wait");
        stage.clear();
        dog = stage.dog(owner, SONIC_BARK, DOG, ROW);
        stage.statue(EntityTypes.COW, DOG, ROW - 1);
        stage.statue(EntityTypes.CAT, DOG, ROW + 1).setTame(true, false);
        PerkStage.stand(stranger, DOG + 1, ROW);
        refused = stage.refusedDog(dog, owner, SONIC_BARK, REFUSED_DOG, ROW);
        stage.statue(EntityTypes.HUSK, REFUSED_DOG + 2, ROW);
        rulings.setUp(owner);
    }

    private void leftOthersAlone() {
        stage.check(PerkStage.lastBark(dog) == null, "Sonic Bark doesn't sound for a player, a pet or a farm animal");
        stage.check(PerkStage.lastBark(refused) == null, "a dog that the game didn't let into the world doesn't bark");
        rulings.check();
        PerkStage.stand(stranger, 0, 0);
        stage.clear();
        breed();
    }

    /** They get their breed after they are born, and so after they have come into the world. */
    private void breed() {
        var mother = stage.dog(owner, CUDDLE_BUDDY, DOG, ROW);
        var father = stage.dog(owner, CUDDLE_BUDDY, DOG, ROW + 1);
        for (int born = 0; born < PUPPIES; born++) {
            mother.spawnChildFromBreeding(stage.world, father);
        }
        puppies.addAll(stage.world.getEntitiesOfClass(Wolf.class, mother.getBoundingBox().inflate(1), Wolf::isBaby));
        for (int puppy = 0; puppy < puppies.size(); puppy++) {
            holdAroundTheHusk(puppies.get(puppy), puppy);
        }
        stage.statue(EntityTypes.HUSK, DOG + 2, ROW);
    }

    /** Each on a place of its own, because the game hurts mobs that are crammed together. */
    private void holdAroundTheHusk(Wolf puppy, int number) {
        PerkStage.holdStill(puppy);
        PerkStage.put(puppy, DOG + 2 + (number % 8 - 3.5) * 0.7, ROW + (number / 8 - 2) * 0.7);
        stage.alsoClear(puppy);
    }

    private void puppyBarked() {
        var barking = puppies.stream().filter(puppy -> PerkStage.lastBark(puppy) != null).toList();
        stage.check(!barking.isEmpty() && barking.stream().allMatch(LookPerkChecks::isOfABreedThatBarks),
                "a dog born with Sonic Bark has it at once");
        stage.clear();

        PerkStage.stand(owner, 3, 0);
        dog = hurtDog(1, 0);
        otherDog = hurtDog(4, 1);
    }

    private static boolean isOfABreedThatBarks(Wolf puppy) {
        var profile = DogTagChecks.saved(puppy).toString();
        return BREEDS_THAT_BARK.stream().anyMatch(profile::contains);
    }

    private Wolf hurtDog(int x, int z) {
        var hurt = stage.dog(owner, CUDDLE_BUDDY, x, z);
        hurt.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        hurt.setHealth(20);
        return hurt;
    }

    private static boolean regenerates(LivingEntity body) {
        return body.hasEffect(MobEffects.REGENERATION);
    }

    private void cuddled() {
        stage.check(hasShortRegeneration(dog) && hasShortRegeneration(otherDog) && hasShortRegeneration(owner),
                "Cuddle Buddy gives Regeneration I to the dog and its owner for a short time");
        healthBefore = dog.getHealth();
    }

    private static boolean hasShortRegeneration(LivingEntity body) {
        var effect = body.getEffect(MobEffects.REGENERATION);
        return effect != null && effect.getAmplifier() == 0 && effect.getDuration() <= 100;
    }

    /** The owner is a stand-in, whose effects don't run. So the dog shows the pace. */
    private void healed() {
        double healed = dog.getHealth() - healthBefore;
        stage.check(Math.abs(healed - HEALED_IN_THAT_TIME) <= 1, "Cuddle Buddy heals as fast as Regeneration I of the game");
        PerkStage.stand(owner, -6, 0);
        since = stage.world.getGameTime();
    }

    private void parted() {
        stage.check(!regenerates(dog) && stage.world.getGameTime() - since <= LONGEST_REST,
                "Cuddle Buddy ends soon after the dog and its owner part");
        owner.removeAllEffects();
        stronger = new MobEffectInstance(MobEffects.REGENERATION, 40, 1);
        owner.addEffect(new MobEffectInstance(stronger));
        PerkStage.stand(owner, 3, 0);
    }

    /** The game keeps a weaker, longer effect behind a stronger one. */
    private void strongerStayed() throws IOException {
        stage.check(regenerates(dog) && stronger.equals(owner.getEffect(MobEffects.REGENERATION))
                        && !DogTagChecks.saved(owner).toString().contains("hidden_effect"),
                "Cuddle Buddy leaves a stronger regeneration alone");
        owner.removeAllEffects();
        stage.clear();
        leaveADogForTheRestart();
    }

    private void leaveADogForTheRestart() throws IOException {
        var kept = stage.dog(owner, SONIC_BARK, DOG, ROW);
        long barked = stage.world.getGameTime();
        stage.giveLastBark(kept, barked);
        stage.keep(kept);
        Files.write(dogFile(), List.of(kept.getUUID().toString(), Long.toString(barked)));
    }
}
