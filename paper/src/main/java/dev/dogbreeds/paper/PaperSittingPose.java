package dev.dogbreeds.paper;

import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Wolf;

/**
 * Lets a dog sit without an order to sit. Paper's setSitting(true) gives the order as well, and taking it back after five
 * seconds is no way out: a save in between keeps the dog sitting for good, a click of the owner in between turns the order
 * off or is undone afterwards, and the dog doesn't defend its owner meanwhile. So this is the one place where the plugin
 * asks the server's own classes, by name. Where a server differs, the log says so once, and dogs stand instead.
 */
final class PaperSittingPose {
    private static final boolean TELLS_PLUGINS = true;

    private final Logger logger;
    /** Null where the server differs. */
    private GameMethods game;

    PaperSittingPose(Logger logger) {
        this.logger = logger;
        try {
            game = GameMethods.find();
        } catch (ReflectiveOperationException differs) {
            giveUp(differs);
        }
    }

    boolean isToldToSit(Wolf dog) {
        if (game != null) {
            try {
                return (boolean) game.isOrdered.invoke(game.dog.invoke(dog));
            } catch (ReflectiveOperationException differs) {
                giveUp(differs);
            }
        }
        // Bukkit's isSitting is the pose. Without the game's methods, only an order brings a dog into it.
        return dog.isSitting();
    }

    void show(Wolf dog, boolean isSitting) {
        // Another plugin hears of every call, so none without a change.
        if (game == null || dog.isSitting() == isSitting) {
            return;
        }
        try {
            game.setPose.invoke(game.dog.invoke(dog), isSitting, TELLS_PLUGINS);
            if (!isSitting && dog.isSitting()) {
                // Another plugin refused it. Nobody else would take the pose of a quirk back.
                game.setPose.invoke(game.dog.invoke(dog), false, !TELLS_PLUGINS);
            }
        } catch (ReflectiveOperationException differs) {
            giveUp(differs);
        }
    }

    /** For good, so that the log gets one warning and not one in each tick. */
    private void giveUp(ReflectiveOperationException differs) {
        game = null;
        logger.log(Level.WARNING, "Dogs will not sit during a quirk, because this server differs.", differs);
    }

    private record GameMethods(Method dog, Method isOrdered, Method setPose) {
        private static GameMethods find() throws ReflectiveOperationException {
            var server = Bukkit.getServer().getClass().getClassLoader();
            var wrapper = Class.forName("org.bukkit.craftbukkit.entity.CraftTameableAnimal", true, server);
            var animal = Class.forName("net.minecraft.world.entity.TamableAnimal", true, server);
            return new GameMethods(wrapper.getMethod("getHandle"), animal.getMethod("isOrderedToSit"),
                    animal.getMethod("setInSittingPose", boolean.class, boolean.class));
        }
    }
}
