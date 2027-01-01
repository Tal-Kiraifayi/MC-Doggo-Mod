package doggofixture;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Two quirks beside a danger: docs/design/quirks.md, section 1. They take no time of their own, as QuirkChecks runs them in
 * another corner of its stage while other dogs have their turn.
 */
final class QuirkDangerChecks {
    private static final int LAVA_X = -5;
    private static final int LAVA_Z = 6;
    private static final int OWNER = -4;
    /** On the circle that the dog runs, half way around. */
    private static final int PORTAL_X = -6;
    private static final double ROOM = 1.2;

    private final PerkStage stage;
    private final BringItScreenChecks platformPart;
    private QuirkWitness hunterOwner;
    private Wolf hunter;
    private Vec3 hunterStood;
    private QuirkChecks.Path hunterPath;
    private Chicken chicken;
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

    /** The chicken is near enough for a pounce at once, and the dog would land in the lava. */
    void chickenComes() {
        put(stage.block(LAVA_X, -2, LAVA_Z), Blocks.STONE);
        put(stage.block(LAVA_X, -1, LAVA_Z), Blocks.LAVA);
        hunterOwner = witness("quirk_lava", -6, 2);
        hunter = QuirkChecks.lively(stage, hunterOwner.player, QuirkChecks.HUNTER, LAVA_X - 1, LAVA_Z);
        hunterOwner.watch(hunter);
        hunterStood = hunter.position();
        hunterPath = new QuirkChecks.Path();
        chicken = stage.statue(EntityTypes.CHICKEN, LAVA_X + 1.8, LAVA_Z);
    }

    /** Call this in each tick. */
    void follow() {
        if (hunter != null) {
            hunterPath.note(hunter.position(), hunterOwner.player.position());
            hunterOwner.listen();
        }
        if (clingerPath != null) {
            clingerPath.note(clinger.position(), clingerOwner.player.position());
            clingerOwner.listen();
            closestToPortal = Math.min(closestToPortal,
                    clinger.position().distanceTo(Vec3.atBottomCenterOf(stage.block(PORTAL_X, 0, OWNER))));
        }
    }

    void hunted() {
        double moved = hunter.position().distanceTo(hunterStood);
        stage.note("the hunter before the lava moved " + moved + " blocks, " + hunterPath);
        stage.check(hunterOwner.has("sneeze") && hunterPath.highest > 0.2 && moved < 0.3 && isUnhurt(hunter) && chicken.isAlive(),
                "Small Prey Hunter leaps on the spot when lava is before the chicken");
        hunter.discard();
        chicken.discard();
        hunter = null;
        PerkStage.stand(hunterOwner.player, QuirkChecks.REACH, QuirkChecks.REACH);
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
        PerkStage.put(clinger, OWNER, OWNER + 5);
        clingerOwner.forget();
        clingerPath = new QuirkChecks.Path();
        closestToPortal = Double.MAX_VALUE;
    }

    /** It turns to the portal and no further. */
    void welcomed() {
        stage.note("the circle before the portal, " + clingerPath + ", closest to the portal " + closestToPortal);
        stage.check(clingerOwner.times("whine") == 2 && clingerPath.turned() > 30 && closestToPortal > ROOM
                        && clinger.level() == stage.world && isUnhurt(clinger),
                "Stage 5 Clinger ends its circle before a portal");
    }

    /** The floor itself is laid again by QuirkChecks. */
    void cleanUp() {
        put(stage.block(LAVA_X, -2, LAVA_Z), Blocks.AIR);
        put(stage.block(PORTAL_X, 0, OWNER), Blocks.AIR);
    }
}
