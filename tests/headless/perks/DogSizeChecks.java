package doggofixture;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The size of a grown dog with Ankle Biter on a real server, the same on both platforms (docs/design/companion-perks.md,
 * section 3; owner's ruling of 2027-01-01): 75% of the game's size, puppies as they are. The mod looks at each dog about
 * every 10 ticks, so each step waits two looks. Scale is the game's own attribute, so a client without the mod sees it.
 */
final class DogSizeChecks {
    private static final String ANKLE_BITER = "1|chihuahua|COMPANION|chihuahua|chihuahua";
    private static final String ANOTHER_PERK = "1|border_collie|COMPANION|border_collie|border_collie";

    private static final double SMALL = 0.75;
    private static final double AS_IN_THE_GAME = 1;
    private static final double ANOTHER_SHARE = 1.2;
    private static final double TOLERANCE = 0.000_001;
    private static final double BITE_TOLERANCE = 0.01;
    private static final double PLAIN = 4;
    private static final double TRIPLE = 12;
    private static final double MORE_THAN_ANY_BITE = 100;
    private static final float ARMOR_TEST_HIT = 6;
    private static final double LEAST_HELD_OFF = 1;
    /** Two looks of the mod: a dog gets its turn about every 10 ticks. */
    private static final int TWO_LOOKS = 25;
    /** From mob to mob, middle to middle: the hitboxes are 0.6 apart, and a dog reaches further than that. */
    private static final double NEXT_TO = 1.2;
    private static final Identifier ANOTHER_MODIFIER = Identifier.fromNamespaceAndPath("doggofixture", "another_scale");

    private final PerkStage stage;
    private ServerPlayer owner;
    private Wolf grown;
    private Wolf wild;
    private Wolf puppy;
    private Wolf biter;
    private Wolf victim;
    private Wolf armored;
    private Wolf bare;
    /** Full size, and no perk: the same bite as in the game. */
    private Wolf control;
    private Mob zombie;
    private java.util.List<AttributeModifier> keptModifiers;

    DogSizeChecks(PerkStage stage) {
        this.stage = stage;
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, stage.closingIfItFails(this::prepare))
                .then(stage::isReady, stage.closingIfItFails(this::dogsArrive))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::firstLook))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::secondLook))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::thirdLook))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(this::anotherModifierStaysAfterTheSize))
                .then(PerkStage.after(TWO_LOOKS), stage.closingIfItFails(() -> {
                    try {
                        biteReachAndArmor();
                    } finally {
                        stage.close();
                    }
                }));
    }

    private void prepare() {
        stage.open();
        owner = stage.join("size_owner");
        PerkStage.stand(owner, 6, 6);
    }

    private void dogsArrive() {
        grown = stage.dog(owner, ANKLE_BITER, -5, -5);
        wild = stage.statue(EntityTypes.WOLF, -3, -5);
        puppy = stage.puppy(owner, ANKLE_BITER, -1, -5);
    }

    private void firstLook() {
        stage.check(sizeIs(grown, SMALL), "a grown dog with Ankle Biter is drawn and sized at 75%");
        stage.check(sizeIs(wild, AS_IN_THE_GAME), "a wolf without an owner keeps its size");
        stage.check(sizeIs(puppy, AS_IN_THE_GAME), "a puppy with Ankle Biter keeps its size");
        stage.tame(wild, owner, ANKLE_BITER);
        puppy.setBaby(false);
        stage.giveProfile(grown, ANOTHER_PERK);
    }

    private void secondLook() {
        stage.check(sizeIs(wild, SMALL), "a wolf that is tamed while it is in the world becomes 75%, once");
        keptModifiers = java.util.List.copyOf(wild.getAttribute(Attributes.SCALE).getModifiers());
        stage.check(sizeIs(puppy, SMALL), "a puppy with Ankle Biter becomes 75% when it grows up, once");
        stage.check(sizeIs(grown, AS_IN_THE_GAME), "a dog that loses Ankle Biter gets the game's size back");
        puppy.getAttribute(Attributes.SCALE).addTransientModifier(
                new AttributeModifier(ANOTHER_MODIFIER, ANOTHER_SHARE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private void thirdLook() {
        var now = wild.getAttribute(Attributes.SCALE).getModifiers();
        stage.check(!keptModifiers.isEmpty() && now.size() == keptModifiers.size()
                        && now.stream().allMatch(modifier -> keptModifiers.stream().anyMatch(kept -> kept == modifier)),
                "a second look at a dog that has its size leaves its modifier as it was");
        stage.check(sizeIs(puppy, SMALL * ANOTHER_SHARE),
                "a scale modifier of another mod stays beside the size of Ankle Biter, and the size is not added twice");
        stage.giveProfile(puppy, ANOTHER_PERK);
    }

    private void anotherModifierStaysAfterTheSize() {
        stage.check(sizeIs(puppy, ANOTHER_SHARE) && puppy.getAttribute(Attributes.SCALE).getModifier(ANOTHER_MODIFIER) != null,
                "a scale modifier of another mod stays when the size of Ankle Biter goes");
        biter = stage.dog(owner, ANKLE_BITER, -5, 3);
        victim = stage.dog(owner, ANOTHER_PERK, -5, 1);
        toughen(victim);
        // A husk: a zombie that doesn't burn in daylight. Probably (not proven): a burning zombie is at 1 fire damage when the bite comes, and the game then lets through only the 3 that the bite adds; a zombie bit for 3.0 of 4.0 (logged on NeoForge only; Paper's failing run logged no value).
        zombie = stage.statue(EntityTypes.HUSK, -5 + NEXT_TO, 3);
        toughen(zombie);
        armored = stage.dog(owner, ANKLE_BITER, 3, 3);
        armored.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.WOLF_ARMOR));
        bare = stage.dog(owner, ANKLE_BITER, 5, 3);
        control = stage.dog(owner, ANOTHER_PERK, 5, 1);
        toughen(armored);
        toughen(bare);
    }

    /** The bite is the game's own melee attack. A fresh target for each, as in PerkChecks. */
    private void biteReachAndArmor() {
        boolean small = sizeIs(biter, SMALL);
        boolean reaches = biter.isWithinMeleeAttackRange(zombie);
        var spider = stage.statue(EntityTypes.SPIDER, -5 + NEXT_TO, 3);
        toughen(spider);
        var equalHusk = stage.statue(EntityTypes.HUSK, 5 + NEXT_TO, 1);
        toughen(equalHusk);
        double zombieLoss = lossFromBite(zombie);
        double controlLoss = lossFromBite(control, equalHusk);
        double spiderLoss = lossFromBite(spider);
        stage.note("the dog at 75% (scale " + biter.getAttributeValue(Attributes.SCALE) + ", width " + biter.getBbWidth()
                + ") bit a zombie for " + zombieLoss + " (expected " + PLAIN + "; a full-size dog bit an equal husk for " + controlLoss + ") and a spider for " + spiderLoss
                + " (expected " + TRIPLE + "); spider height " + spider.getBbHeight() + ", in reach of the zombie: " + reaches);
        stage.check(small && Math.abs(zombieLoss - PLAIN) < BITE_TOLERANCE && Math.abs(zombieLoss - controlLoss) < BITE_TOLERANCE && Math.abs(spiderLoss - TRIPLE) < BITE_TOLERANCE,
                "the bite of a dog at 75% still hurts a zombie as in the game and a spider three times as hard");
        stage.check(small && Math.abs(lossFromBite(victim) - PLAIN) < BITE_TOLERANCE,
                "the bite of a dog at 75% still hurts another dog as in the game");
        stage.check(small && reaches, "a dog at 75% still reaches a zombie that stands next to it");

        double armoredLoss = lossFromHit(armored);
        double bareLoss = lossFromHit(bare);
        stage.note("a hit of " + ARMOR_TEST_HIT + " cost a dog at 75% " + armoredLoss + " with wolf armor and " + bareLoss
                + " without");
        stage.check(sizeIs(armored, SMALL) && !armored.getBodyArmorItem().isEmpty() && armored.getArmorValue() > 0
                        && armoredLoss < bareLoss - LEAST_HELD_OFF,
                "wolf armor stays on a dog at 75% and protects it");
    }

    private double lossFromBite(LivingEntity target) {
        return lossFromBite(biter, target);
    }

    private double lossFromBite(Wolf dog, LivingEntity target) {
        double before = target.getHealth();
        dog.doHurtTarget(stage.world, target);
        return before - target.getHealth();
    }

    private double lossFromHit(Wolf target) {
        double before = target.getHealth();
        target.hurtServer(stage.world, stage.world.damageSources().mobAttack(zombie), ARMOR_TEST_HIT);
        return before - target.getHealth();
    }

    /** More health than any bite takes, and no armor of its own unless given. */
    private static void toughen(LivingEntity mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MORE_THAN_ANY_BITE);
        mob.setHealth((float) MORE_THAN_ANY_BITE);
        if (!(mob instanceof Wolf)) {
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        }
    }

    private static boolean sizeIs(Wolf dog, double expected) {
        return Math.abs(dog.getAttributeValue(Attributes.SCALE) - expected) < TOLERANCE;
    }
}
