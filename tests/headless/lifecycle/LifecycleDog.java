package doggofixture;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.phys.AABB;

/**
 * One tame dog with Ankle Biter, a name, a sitting pose and a health of its own, alone in a chunk that the fixture
 * forces. The lifecycle checks (a chunk that unloads, a plugin that is enabled again) ask it the same questions.
 */
final class LifecycleDog {
    /** Ankle Biter: docs/design/companion-perks.md, section 3. */
    private static final String ANKLE_BITER = "1|chihuahua|COMPANION|chihuahua|chihuahua";
    private static final String NAME = "Lifecycle Dog";
    private static final float HEALTH = 17;
    /** What a tame wolf of the game bites for, and three times that: Ankle Biter against a spider. */
    private static final double PLAIN = 4;
    private static final double TRIPLE = 12;
    private static final double TOLERANCE = 0.01;
    private static final double MORE_THAN_ANY_BITE = 100;
    private static final int CHUNK_WIDTH = 16;
    private static final int TALLER_THAN_A_DOG = 10;

    private final ServerLevel world;
    private final BringItScreenChecks platformPart;
    private final int chunk;
    private UUID id;
    private Wolf original;

    LifecycleDog(ServerLevel world, BringItScreenChecks platformPart, int chunk) {
        this.world = world;
        this.platformPart = platformPart;
        this.chunk = chunk;
    }

    void spawn() {
        keepTheChunk();
        world.getChunk(chunk, 0);
        var dog = new Wolf(EntityTypes.WOLF, world);
        dog.setTame(true, false);
        dog.setNoAi(true);
        dog.setNoGravity(true);
        dog.setPersistenceRequired();
        dog.setCustomName(Component.literal(NAME));
        dog.setOrderedToSit(true);
        dog.setHealth(HEALTH);
        platformPart.giveProfile(dog, ANKLE_BITER);
        dog.setPos(chunkX() + 8.5, BringItScreenChecks.HEIGHT, 8.5);
        if (!world.addFreshEntity(dog)) {
            throw new IllegalStateException("The dog of the lifecycle checks failed to spawn");
        }
        id = dog.getUUID();
        original = dog;
    }

    void keepTheChunk() {
        world.setChunkForced(chunk, 0, true);
    }

    void letTheChunkGo() {
        world.setChunkForced(chunk, 0, false);
    }

    /** For the end of the checks: the dog goes, and so does the chunk's ticket. */
    void remove() {
        var dog = dog();
        if (dog != null) {
            dog.discard();
        }
        letTheChunkGo();
    }

    /** The chunk took the dog away: the object we spawned is removed, and nobody has loaded a dog of that id since. */
    boolean isAway() {
        return original.isRemoved() && world.getEntity(id) == null;
    }

    /** A dog of this id is in the world and it is not the object we spawned, so it was read from a save. */
    boolean isBack() {
        return dog() != null && dog() != original;
    }

    private Wolf dog() {
        return world.getEntity(id) instanceof Wolf wolf ? wolf : null;
    }

    /** One dog in the chunk, and it is this one. */
    boolean isThereOnce() {
        List<Wolf> dogs = world.getEntitiesOfClass(Wolf.class, chunkBox());
        return dogs.size() == 1 && dogs.getFirst().getUUID().equals(id);
    }

    private AABB chunkBox() {
        int x = chunkX();
        int y = BringItScreenChecks.HEIGHT;
        return new AABB(x, y - TALLER_THAN_A_DOG, 0, x + CHUNK_WIDTH, y + TALLER_THAN_A_DOG, CHUNK_WIDTH);
    }

    private int chunkX() {
        return chunk * CHUNK_WIDTH;
    }

    boolean keepsItsState() {
        var dog = dog();
        return dog != null && dog.isTame() && dog.isOrderedToSit()
                && dog.getCustomName() != null && NAME.equals(dog.getCustomName().getString())
                && Math.abs(dog.getHealth() - HEALTH) < TOLERANCE
                && ANKLE_BITER.equals(DogTagChecks.savedText(dog, "profile"));
    }

    boolean bitesThreeTimesAsHard() {
        return Math.abs(lossWhenItBitesASpider() - TRIPLE) < TOLERANCE;
    }

    boolean bitesAsInTheGame() {
        return Math.abs(lossWhenItBitesASpider() - PLAIN) < TOLERANCE;
    }

    /** The game's own melee attack, once, against a spider with more health than any bite takes. */
    private double lossWhenItBitesASpider() {
        var dog = dog();
        if (dog == null) {
            return Double.NaN;
        }
        Mob spider = EntityTypes.SPIDER.create(world, EntitySpawnReason.COMMAND);
        spider.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MORE_THAN_ANY_BITE);
        spider.getAttribute(Attributes.ARMOR).setBaseValue(0);
        spider.setHealth((float) MORE_THAN_ANY_BITE);
        spider.setNoAi(true);
        spider.setNoGravity(true);
        spider.setPersistenceRequired();
        spider.setPos(chunkX() + 11.5, BringItScreenChecks.HEIGHT, 8.5);
        if (!world.addFreshEntity(spider)) {
            throw new IllegalStateException("The spider of the lifecycle checks failed to spawn");
        }
        double before = spider.getHealth();
        dog.doHurtTarget(world, spider);
        double loss = before - spider.getHealth();
        spider.discard();
        return loss;
    }
}
