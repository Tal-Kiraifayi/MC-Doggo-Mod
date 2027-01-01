package doggofixture;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;

/**
 * Quirks beside a danger: docs/design/quirks.md, section 1. They take no time of their own, as QuirkChecks runs them in other
 * corners of its stage while other dogs have their turn.
 */
final class QuirkDangerChecks {
    private static final int OWNER = -4;
    /** On the circle that the dog runs, half way around from where it starts. */
    private static final int PORTAL_X = -6;
    private static final double ROOM = 1.2;
    private static final int PLATE_Z = -4;

    private final PerkStage stage;
    private final BringItScreenChecks platformPart;
    private final List<Hunt> hunts = new ArrayList<>();
    private int huntsSoFar;
    private QuirkWitness plateOwner;
    private Wolf passer;
    private boolean pressedThePlate;
    private Trapdoor trapdoor;
    private QuirkWitness clingerOwner;
    private Wolf clinger;
    private QuirkChecks.Path clingerPath;
    private double closestToPortal;

    QuirkDangerChecks(PerkStage stage, BringItScreenChecks platformPart) {
        this.stage = stage;
        this.platformPart = platformPart;
    }

    private QuirkWitness witness(String name, double x, double z) {
        var witness = new QuirkWitness(stage.world, platformPart, stage.block(0, 0, 0), name);
        PerkStage.stand(witness.player, x, z);
        return witness;
    }

    private void put(BlockPos place, Block block) {
        stage.world.setBlock(place, block.defaultBlockState(), QuirkChecks.WITHOUT_UPDATES);
    }

    void chickenBehindLava() {
        hunts.add(new Hunt("lava", Blocks.LAVA, -6, 6));
    }

    /** At sunset a Commander at Arms walks straight to its owner. The plate lies beside the middle of its way. */
    void plateBesideTheWay() {
        put(plate(), Blocks.OAK_PRESSURE_PLATE);
        plateOwner = witness("quirk_plate", 6, PLATE_Z + 1);
        passer = QuirkChecks.lively(stage, plateOwner.player, QuirkChecks.COMMANDER, 0, PLATE_Z + 1);
    }

    private BlockPos plate() {
        return stage.block(2, 0, PLATE_Z);
    }

    void passedThePlate() {
        double gap = passer.position().distanceTo(plateOwner.player.position());
        stage.note("the dog that passes a plate ends " + gap + " blocks from its owner, pressed it: " + pressedThePlate);
        stage.check(gap < QuirkChecks.BESIDE && !pressedThePlate, "a quirk goes on past a pressure plate beside the way");
        passer.discard();
        passer = null;
        put(plate(), Blocks.AIR);
        PerkStage.stand(plateOwner.player, QuirkChecks.REACH, QuirkChecks.REACH);
    }

    void trapdoorOnTheWay() {
        trapdoor = new Trapdoor();
    }

    void stoppedBeforeTheTrapdoor() {
        trapdoor.end();
        trapdoor = null;
    }

    void chickensBehindALadderAndACauldron() {
        hunts.add(new Hunt("a ladder shaft", Blocks.LADDER, -6, 6));
        hunts.add(new Hunt("a lava cauldron", Blocks.LAVA_CAULDRON, 3, 5));
    }

    /** Call this in each tick. */
    void follow() {
        hunts.forEach(Hunt::follow);
        if (trapdoor != null) {
            trapdoor.follow();
        }
        if (passer != null) {
            pressedThePlate |= stage.world.getBlockState(plate()) != Blocks.OAK_PRESSURE_PLATE.defaultBlockState();
        }
        if (clingerPath != null) {
            clingerPath.note(clinger.position(), clingerOwner.player.position());
            clingerOwner.listen();
            closestToPortal = Math.min(closestToPortal,
                    clinger.position().distanceTo(Vec3.atBottomCenterOf(stage.block(PORTAL_X, 0, OWNER))));
        }
    }

    void hunted() {
        hunts.forEach(Hunt::end);
        hunts.clear();
    }

    private static boolean isUnhurt(Wolf dog) {
        return dog.isAlive() && dog.getHealth() == dog.getMaxHealth();
    }

    void clingerIsLeft() {
        clingerOwner = witness("quirk_portal", OWNER, OWNER);
        clinger = QuirkChecks.lively(stage, clingerOwner.player, QuirkChecks.CLINGER, -QuirkChecks.CORNER, -QuirkChecks.CORNER);
        clingerOwner.watch(clinger);
        clingerOwner.player.setGameMode(GameType.SPECTATOR);
    }

    void ownerComesBack() {
        put(stage.block(PORTAL_X, 0, OWNER), Blocks.NETHER_PORTAL);
        clingerOwner.player.setGameMode(GameType.SURVIVAL);
        PerkStage.stand(clingerOwner.player, OWNER, OWNER);
        PerkStage.put(clinger, OWNER + 4, OWNER);
        clingerOwner.forget();
        clingerPath = new QuirkChecks.Path();
        closestToPortal = Double.MAX_VALUE;
    }

    /** It has turned by about 110 degrees when the next corner of its circle is the portal. */
    void welcomed() {
        stage.note("the circle before the portal, " + clingerPath + ", closest to the portal " + closestToPortal);
        stage.check(clingerOwner.times("whine") == 2 && clingerPath.turned() > 60 && closestToPortal > ROOM
                        && clinger.level() == stage.world && isUnhurt(clinger),
                "Stage 5 Clinger ends its circle before a portal");
    }

    /** The floor itself is laid again by QuirkChecks. */
    void cleanUp() {
        hunts.forEach(Hunt::fillUp);
        put(plate(), Blocks.AIR);
        put(stage.block(PORTAL_X, 0, OWNER), Blocks.AIR);
    }

    /**
     * In the floor, on the way of a Commander at Arms. It opens as soon as the dog has set off. The game looks for a way anew
     * then, and finds the same one.
     */
    private final class Trapdoor {
        private final BlockPos place = stage.block(2, -1, 6);
        private final QuirkWitness owner = witness("quirk_trapdoor", 6, 6);
        private final Wolf dog = QuirkChecks.lively(stage, owner.player, QuirkChecks.COMMANDER, -1, 6);
        private boolean isOpen;
        private double closest = Double.MAX_VALUE;

        private Trapdoor() {
            swing(false);
        }

        /** With updates, as when a player opens it. */
        private void swing(boolean open) {
            stage.world.setBlockAndUpdate(place, Blocks.OAK_TRAPDOOR.defaultBlockState()
                    .setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.OPEN, open));
        }

        private void follow() {
            if (!isOpen && !dog.getNavigation().isDone()) {
                isOpen = true;
                swing(true);
            }
            if (isOpen) {
                closest = Math.min(closest, dog.position().distanceTo(Vec3.atBottomCenterOf(place.above())));
            }
        }

        private void end() {
            stage.note("the trapdoor opened: " + isOpen + ", and the dog came as close as " + closest + " blocks");
            stage.check(isOpen && closest > ROOM && isUnhurt(dog), "a quirk stops before a trapdoor that opens on its way");
            dog.discard();
            PerkStage.stand(owner.player, QuirkChecks.REACH, QuirkChecks.REACH);
        }
    }

    /** The chicken is near enough for a pounce at once, and the dog would land on a block of the floor that is none. */
    private final class Hunt {
        private final String danger;
        private final BlockPos belowTheDanger;
        private final QuirkWitness owner;
        private final Wolf dog;
        private final Vec3 stood;
        private final Chicken chicken;
        private final QuirkChecks.Path path = new QuirkChecks.Path();

        private Hunt(String danger, Block inTheFloor, int x, int z) {
            this.danger = danger;
            belowTheDanger = stage.block(x + 1, -2, z);
            // Lava would run out. Under a ladder there is nothing.
            put(belowTheDanger, inTheFloor == Blocks.LAVA ? Blocks.STONE : Blocks.AIR);
            put(belowTheDanger.above(), inTheFloor);
            owner = witness("quirk_hunt_" + ++huntsSoFar, x, z - 4);
            dog = QuirkChecks.lively(stage, owner.player, QuirkChecks.HUNTER, x, z);
            owner.watch(dog);
            stood = dog.position();
            chicken = stage.statue(EntityTypes.CHICKEN, x + 2.8, z);
        }

        private void follow() {
            path.note(dog.position(), owner.player.position());
            owner.listen();
        }

        private void end() {
            double moved = dog.position().distanceTo(stood);
            stage.note("the hunter before " + danger + " moved " + moved + " blocks, " + path);
            stage.check(owner.has("sneeze") && path.highest > 0.2 && moved < 0.3 && isUnhurt(dog) && chicken.isAlive(),
                    "Small Prey Hunter leaps on the spot when " + danger + " is before the chicken");
            dog.discard();
            chicken.discard();
            fillUp();
            PerkStage.stand(owner.player, QuirkChecks.REACH, QuirkChecks.REACH);
        }

        private void fillUp() {
            put(belowTheDanger, Blocks.AIR);
        }
    }
}
