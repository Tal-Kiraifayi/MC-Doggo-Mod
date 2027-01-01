package doggofixture;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.block.Blocks;

/**
 * The owner's rulings of 2026-12-31 for Sonic Bark (docs/design/companion-perks.md, section 9). Six dogs stand in two rows
 * of the stage, each with mobs two blocks away, and no dog is within four blocks of another one's mobs. So all checks run
 * in the time of one, beside the others. Nobody pushes anybody: the mobs refuse every push, and the dog's wait shows
 * whether it barked.
 */
final class SonicBarkRulingChecks {
    private static final String SONIC_BARK = "1|husky|COMPANION|husky|husky";
    private static final int WEST = -6;
    private static final int MIDDLE = 0;
    private static final int EAST = 6;
    /** The dogs of the front row, and their mobs two blocks on. */
    private static final int FRONT_DOGS = 0;
    private static final int FRONT_MOBS = 2;
    private static final int WALL = 1;
    private static final int WALL_HEIGHT = 3;
    /** The dogs of the back row, and their mobs two blocks towards the front. */
    private static final int BACK_DOGS = 7;
    private static final int BACK_MOBS = 5;
    /** Between the rows, and near the lead of the mob on it. */
    private static final int OWNER_AT = 3;

    private final PerkStage stage;
    private Wolf behindTheWall;
    private Wolf inTheOpen;
    private Wolf besideCalmOnes;
    private Wolf besideAngryEnderman;
    private Wolf besideIgnoredOnes;
    private Wolf besideAngryPiglin;
    private Mob leashed;

    SonicBarkRulingChecks(PerkStage stage) {
        this.stage = stage;
    }

    void setUp(ServerPlayer owner) {
        PerkStage.stand(owner, MIDDLE, OWNER_AT);
        behindTheWall = dog(owner, WEST, FRONT_DOGS);
        stage.fill(Blocks.STONE, WEST - 1, WEST + 1, WALL, WALL, WALL_HEIGHT);
        untouched(stage.statue(EntityTypes.HUSK, WEST, FRONT_MOBS));

        inTheOpen = dog(owner, MIDDLE, FRONT_DOGS);
        untouched(stage.statue(EntityTypes.HUSK, MIDDLE, FRONT_MOBS));

        besideCalmOnes = dog(owner, EAST, FRONT_DOGS);
        untouched(stage.statue(EntityTypes.ENDERMAN, EAST - 1, FRONT_MOBS));
        untouched(stage.statue(EntityTypes.ZOMBIFIED_PIGLIN, EAST + 1, FRONT_MOBS));

        besideAngryEnderman = dog(owner, WEST, BACK_DOGS);
        untouched(stage.setOn(stage.statue(EntityTypes.ENDERMAN, WEST, BACK_MOBS), owner));

        besideIgnoredOnes = dog(owner, MIDDLE, BACK_DOGS);
        untouched(stage.named(EntityTypes.HUSK, MIDDLE - 1, BACK_MOBS));
        leashed = untouched(stage.leashedTo(owner, EntityTypes.HUSK, MIDDLE, BACK_MOBS));
        untouched(stage.beingCuredBy(owner, MIDDLE + 1, BACK_MOBS));

        besideAngryPiglin = dog(owner, EAST, BACK_DOGS);
        untouched(stage.setOn(stage.statue(EntityTypes.ZOMBIFIED_PIGLIN, EAST, BACK_MOBS), besideAngryPiglin));
    }

    /** Some time after {@link #setUp}, at least two looks. */
    void check() {
        stage.check(barked(inTheOpen) && !barked(behindTheWall),
                "Sonic Bark pushes a mob that it sees and not one behind a wall");
        stage.check(!barked(besideIgnoredOnes),
                "Sonic Bark leaves a mob with a name, a mob on a lead and a zombie villager that is being cured alone");
        stage.check(!barked(besideCalmOnes), "Sonic Bark leaves a calm enderman and a calm zombified piglin alone");
        stage.check(barked(besideAngryEnderman) && barked(besideAngryPiglin),
                "Sonic Bark pushes an enderman that is angry at the owner and a zombified piglin that is angry at the dog");
        stage.fill(Blocks.AIR, WEST - 1, WEST + 1, WALL, WALL, WALL_HEIGHT);
        leashed.removeLeash();
    }

    private Wolf dog(ServerPlayer owner, int x, int z) {
        return stage.dog(owner, SONIC_BARK, x, z);
    }

    private <T extends Mob> T untouched(T mob) {
        stage.leaveAlone(mob);
        return mob;
    }

    private static boolean barked(Wolf dog) {
        return PerkStage.lastBark(dog) != null;
    }
}
