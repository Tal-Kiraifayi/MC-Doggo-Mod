package doggofixture;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Splash Zone over a rim with a step down behind it, as in the play test of 2027-01-01: five blocks of water, a rim one block
 * above the ground, and the owner eleven blocks away. docs/design/quirks.md, section 3.
 * <p>
 * The game gives up a walk on the first tick after the step, if the dog comes down short of the middle of a block. Where it
 * comes down is partly left to chance. So three dogs swim side by side, and all of them have to arrive. Between them swim two
 * without the quirk, which only show what the game does alone.
 * <p>
 * The tank leaves out the row at z = -5: the dog of LookPerkChecks waits there for the restart, and would suffocate in a wall.
 */
final class QuirkShoreChecks {
    /** Its own quirk needs a run of 200 blocks first. */
    private static final String ANOTHER_QUIRK = QuirkChecks.MARATHONER;

    private static final int WALL = -7;
    private static final int RIM = -1;
    private static final int BOTTOM = -3;
    private static final int NORTH_WALL = -4;
    private static final int SOUTH_WALL = 6;
    private static final int START = -6;
    private static final int OWNER = 5;
    /** An owner hears the splash of a dog that is less than three blocks from their own. */
    private static final List<Integer> LANES_WITH_THE_QUIRK = List.of(-3, 1, 5);
    private static final List<Integer> LANES_WITHOUT = List.of(-1, 3);
    private static final int TICKS_AFTER_THE_LAST_SHAKE = 20;

    private final PerkStage stage;
    private final BringItScreenChecks platformPart;
    private List<Swimmer> withTheQuirk = List.of();
    private List<Swimmer> without = List.of();
    private int ticks;
    private int ticksSinceAllShook;

    QuirkShoreChecks(PerkStage stage, BringItScreenChecks platformPart) {
        this.stage = stage;
        this.platformPart = platformPart;
    }

    void swim() {
        fill(WALL, RIM, BOTTOM, NORTH_WALL, SOUTH_WALL, Blocks.STONE);
        Stream.concat(LANES_WITH_THE_QUIRK.stream(), LANES_WITHOUT.stream())
                .forEach(lane -> fill(START, RIM - 1, BOTTOM + 1, lane, lane, Blocks.WATER));
        withTheQuirk = LANES_WITH_THE_QUIRK.stream()
                .map(lane -> new Swimmer("with the quirk", QuirkChecks.SPLASH_ZONE, lane)).toList();
        without = LANES_WITHOUT.stream().map(lane -> new Swimmer("without it", ANOTHER_QUIRK, lane)).toList();
    }

    /** From the bottom up to the height of the rim. */
    private void fill(int x1, int x2, int bottom, int z1, int z2, Block block) {
        for (BlockPos place : BlockPos.betweenClosed(stage.block(x1, bottom, z1), stage.block(x2, 0, z2))) {
            stage.world.setBlock(place, block.defaultBlockState(), QuirkChecks.WITHOUT_UPDATES);
        }
    }

    private Stream<Swimmer> all() {
        return Stream.concat(withTheQuirk.stream(), without.stream());
    }

    /** Call this in each tick. True a second after the last dog has shaken on land. */
    boolean haveShaken() {
        ticks++;
        all().forEach(Swimmer::follow);
        return all().allMatch(Swimmer::hasShaken) && ++ticksSinceAllShook >= TICKS_AFTER_THE_LAST_SHAKE;
    }

    void arrived() {
        all().forEach(swimmer -> stage.note(swimmer.account()));
        stage.check(withTheQuirk.stream().allMatch(Swimmer::shookBesideItsOwner),
                "Splash Zone goes on over a rim with a step down, and the dog shakes beside its owner");
        all().forEach(Swimmer::leave);
        cleanUp();
    }

    /** The floor itself is laid again by QuirkChecks. */
    void cleanUp() {
        fill(WALL, RIM, BOTTOM, NORTH_WALL, SOUTH_WALL, Blocks.AIR);
    }

    private final class Swimmer {
        private static final int NEVER = -1;

        private final String kind;
        private final QuirkWitness owner;
        private final Wolf dog;
        private final Set<Goal> goalsOfTheGame;
        private int quirkStarted = NEVER;
        private int leftTheWater = NEVER;
        private int lastHadAPath = NEVER;
        private String whereItLastHadAPath = "nowhere";
        private double nearest = Double.MAX_VALUE;
        private int shook = NEVER;
        private double shookAt = Double.MAX_VALUE;

        private Swimmer(String kind, String profile, int lane) {
            this.kind = kind + ", lane " + lane;
            owner = new QuirkWitness(stage.world, platformPart, stage.block(0, 0, 0), "quirk_rim_" + (lane - NORTH_WALL));
            PerkStage.stand(owner.player, OWNER, lane);
            dog = QuirkChecks.lively(stage, owner.player, profile, START, lane);
            owner.watch(dog);
            goalsOfTheGame = goals();
        }

        /** Asks for each goal whether it should go, which is open to everybody on both platforms, and keeps them all. */
        private Set<Goal> goals() {
            var found = new HashSet<Goal>();
            dog.removeAllGoals(goal -> {
                found.add(goal);
                return false;
            });
            return found;
        }

        private void follow() {
            double gap = dog.position().distanceTo(owner.player.position());
            nearest = Math.min(nearest, gap);
            if (quirkStarted == NEVER && !goalsOfTheGame.containsAll(goals())) {
                quirkStarted = ticks;
            }
            if (!dog.getNavigation().isDone()) {
                lastHadAPath = ticks;
                whereItLastHadAPath = gap + " blocks from its owner, " + (dog.onGround() ? "on the ground" : "not on the ground");
            }
            if (dog.isInWater()) {
                // In shallow water, the game starts and stops a shake all the time.
                owner.forget();
                leftTheWater = NEVER;
            } else if (leftTheWater == NEVER) {
                leftTheWater = ticks;
            }
            if (shook == NEVER && owner.has(QuirkWitness.SHAKE)) {
                shook = ticks;
                shookAt = gap;
            }
        }

        private boolean hasShaken() {
            return shook != NEVER;
        }

        private boolean shookBesideItsOwner() {
            return quirkStarted != NEVER && owner.has("splash") && shookAt > QuirkChecks.CLOSEST && shookAt < QuirkChecks.BESIDE;
        }

        private String account() {
            return "over the rim " + kind + ": left the water " + at(leftTheWater) + ", quirk started " + at(quirkStarted)
                    + ", last had a path " + at(lastHadAPath) + " (" + whereItLastHadAPath + "), nearest " + nearest
                    + ", shook " + at(shook) + (hasShaken() ? " (" + shookAt + " blocks from its owner)" : "") + ", "
                    + owner.account();
        }

        private static String at(int tick) {
            return tick == NEVER ? "never" : "at tick " + tick;
        }

        private void leave() {
            dog.discard();
            PerkStage.stand(owner.player, QuirkChecks.REACH, QuirkChecks.REACH);
        }
    }
}
