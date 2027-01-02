package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogSize;
import dev.dogbreeds.core.LookRound;
import java.util.function.Function;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The size of a dog on NeoForge: docs/design/companion-perks.md, section 3. The rule is {@link DogSize}. The size is one
 * transient modifier on the game's scale attribute, which the game sends to every client, modded or not. It is set in
 * {@link #sync} only, from the dog's state, and each dog is looked at again and again, so growing up and a lost perk show.
 * <p>
 * The game refreshes a changed attribute, and with it the dog's box, only at the end of the dog's tick, after its check for
 * a wall. A dog that loads sitting against a block would take a point of damage in its first tick and stand up. So after a
 * change the box is refreshed at once.
 */
final class NeoForgeDogSize {
    static final Identifier MODIFIER = Identifier.fromNamespaceAndPath(DoggoMod.MOD_ID, "ankle_biter_size");

    private final Function<Wolf, String> savedProfile;
    private final LookRound<Wolf> round = new LookRound<>();

    NeoForgeDogSize(Function<Wolf, String> savedProfile) {
        this.savedProfile = savedProfile;
    }

    void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Wolf dog) {
            add(dog);
        }
    }

    /** Call this as well for a dog that gets its profile while it is in the world. */
    void add(Wolf dog) {
        round.add(dog);
        sync(dog);
    }

    void afterTick(ServerTickEvent.Post event) {
        for (Wolf dog : round.next()) {
            if (NeoForgePlaces.isGone(dog, event.getServer())) {
                round.remove(dog);
            } else if (dog.isAlive()) {
                sync(dog);
            }
        }
    }

    /** Setting the same size twice changes nothing, and other modifiers of the scale stay as they are. */
    void sync(Wolf dog) {
        var scale = dog.getAttribute(Attributes.SCALE);
        if (scale == null) {
            return;
        }
        double factor = DogSize.factor(savedProfile.apply(dog), !dog.isBaby());
        var current = scale.getModifier(MODIFIER);
        if (factor == 1) {
            if (current != null) {
                scale.removeModifier(MODIFIER);
                dog.refreshDimensions();
            }
            return;
        }
        double amount = factor - 1;
        // addOrUpdateTransientModifier compares by reference: without this every look would mark the scale dirty and send a packet.
        if (current != null && current.amount() == amount) {
            return;
        }
        scale.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        dog.refreshDimensions();
    }
}
