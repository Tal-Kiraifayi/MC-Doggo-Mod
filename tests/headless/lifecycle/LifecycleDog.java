package doggofixture;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Blocks;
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
    private final UUID owner = UUID.randomUUID();
    /** What a tame wolf of the game bites for, and three times that: Ankle Biter against a spider. */
    private static final double PLAIN = 4;
    private static final double TRIPLE = 12;
    private static final double TOLERANCE = 0.01;
    private static final double THREE_QUARTERS = 0.75;
    private static final double MORE_THAN_ANY_BITE = 100;
    private static final int CHUNK_WIDTH = 16;
    private static final int TALLER_THAN_A_DOG = 10;

    private final ServerLevel world;
    private final BringItScreenChecks platformPart;
    private final int chunk;
    /** A dog at 75% that sits flush against a full block: at the game's full size its eyes would be in the wall. */
    private final boolean besideAWall;
    private final String profile;
    private UUID id;
    private Wolf original;
    private State before;

    LifecycleDog(ServerLevel world, BringItScreenChecks platformPart, int chunk) {
        this(world, platformPart, chunk, false, ANKLE_BITER);
    }

    LifecycleDog(ServerLevel world, BringItScreenChecks platformPart, int chunk, boolean besideAWall,
            String profile) {
        this.world = world;
        this.platformPart = platformPart;
        this.chunk = chunk;
        this.besideAWall = besideAWall;
        this.profile = profile;
    }

    void spawn() {
        keepTheChunk();
        world.getChunk(chunk, 0);
        var dog = new Wolf(EntityTypes.WOLF, world);
        // The game saves a dog as tame only while it has an owner. The owner is not online: Ankle Biter works without.
        dog.setTame(true, false);
        dog.setOwnerReference(EntityReference.of(owner));
        dog.setNoAi(true);
        dog.setNoGravity(true);
        dog.setPersistenceRequired();
        dog.setCustomName(Component.literal(NAME));
        dog.setOrderedToSit(true);
        dog.setHealth(HEALTH);
        platformPart.giveProfile(dog, profile);
        double x = chunkX() + 8.5;
        if (besideAWall) {
            // Two blocks, as high as the dog's eyes, with the dog's 75% body (0.225 to its side) touching them.
            for (int up = 0; up < 2; up++) {
                world.setBlockAndUpdate(new BlockPos(chunkX() + 9, BringItScreenChecks.HEIGHT + up, 8), Blocks.STONE.defaultBlockState());
            }
            x = chunkX() + 9 - THREE_QUARTERS * 0.3;
        }
        dog.setPos(x, BringItScreenChecks.HEIGHT, 8.5);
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

    /**
     * Call right before the chunk is let go or the plugin is disabled. The dog is then compared with this. It is read
     * from the object we spawned: a dog added to a chunk that is not ticking yet is not found by its id.
     */
    void remember() {
        before = stateOf(original);
    }

    /** Whether the wall did something to the dog since it was remembered: it lost health or stands. */
    boolean isHurtOrStoodUp() {
        var now = stateOf(dog());
        return before != null && now != null
                && (now.health() < before.health() || before.sitting() && !now.sitting());
    }

    /** The parts in which the dog differs from what it was when remembered. Empty: none. A note names them. */
    String differences() {
        var now = stateOf(dog());
        if (before == null) {
            return "nothing was remembered";
        }
        if (now == null) {
            return "no dog of this id is in the world";
        }
        var parts = new ArrayList<String>();
        addIfDifferent(parts, "tame", before.tame(), now.tame());
        addIfDifferent(parts, "owner", before.owner(), now.owner());
        addIfDifferent(parts, "sitting", before.sitting(), now.sitting());
        addIfDifferent(parts, "name", before.name(), now.name());
        addIfDifferent(parts, "health", before.health(), now.health());
        addIfDifferent(parts, "profile", before.profile(), now.profile());
        return String.join("; ", parts);
    }

    private static void addIfDifferent(List<String> parts, String part, Object was, Object is) {
        if (!java.util.Objects.equals(was, is)) {
            parts.add(part + " was " + was + ", is " + is);
        }
    }

    private static State stateOf(Wolf dog) {
        return dog == null ? null : new State(dog.isTame(), dog.getOwnerReference() == null ? null
                : dog.getOwnerReference().getUUID(), dog.isOrderedToSit(),
                dog.getCustomName() == null ? null : dog.getCustomName().getString(), dog.getHealth(),
                DogTagChecks.savedText(dog, "profile"));
    }

    private record State(boolean tame, UUID owner, boolean sitting, String name, float health, String profile) {}

    boolean keepsItsState() {
        return differences().isEmpty();
    }

    boolean bitesThreeTimesAsHard() {
        return Math.abs(lossWhenItBitesASpider() - TRIPLE) < TOLERANCE;
    }

    /** The dog read from the save has been through at least two ticks of the game, so its first wall check has run. */
    boolean hasTicked() {
        var dog = dog();
        return dog != null && dog != original && dog.tickCount >= 2;
    }

    /** The size is a transient modifier, so the save must not hold it: a saved one would make the dog small without the mod. */
    boolean savesNoSize() {
        var dog = dog();
        return dog != null && !DogTagChecks.saved(dog).toString().contains("ankle_biter_size");
    }

    /** Ankle Biter's size, set once: a second modifier would make it smaller. Owner's ruling of 2027-01-01. */
    boolean isThreeQuartersTheSize() {
        var dog = dog();
        return dog != null && Math.abs(dog.getAttributeValue(Attributes.SCALE) - THREE_QUARTERS) < TOLERANCE;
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
