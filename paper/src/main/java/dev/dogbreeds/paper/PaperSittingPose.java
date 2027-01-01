package dev.dogbreeds.paper;

import java.lang.reflect.Method;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Wolf;

/**
 * Lets a dog sit without an order to sit. Paper's own setSitting gives the order as well: then the dog would not defend its
 * owner, and a save would keep it sitting. So this is the one place where the plugin asks the server's own classes, by
 * name. Where a server has others, dogs stand instead.
 */
final class PaperSittingPose {
    private final Method gameDog;
    private final Method isOrdered;
    private final Method setPose;

    private PaperSittingPose(Method gameDog, Method isOrdered, Method setPose) {
        this.gameDog = gameDog;
        this.isOrdered = isOrdered;
        this.setPose = setPose;
    }

    static PaperSittingPose find(Logger logger) {
        try {
            var server = Bukkit.getServer().getClass().getClassLoader();
            var wrapper = Class.forName("org.bukkit.craftbukkit.entity.CraftTameableAnimal", true, server);
            var animal = Class.forName("net.minecraft.world.entity.TamableAnimal", true, server);
            return new PaperSittingPose(wrapper.getMethod("getHandle"), animal.getMethod("isOrderedToSit"),
                    animal.getMethod("setInSittingPose", boolean.class));
        } catch (ReflectiveOperationException unknownServer) {
            logger.warning("Dogs will not sit during a quirk, because this server differs: " + unknownServer);
            return new PaperSittingPose(null, null, null);
        }
    }

    boolean isToldToSit(Wolf dog) {
        // Bukkit's isSitting is the pose. Without the methods above, only an order brings a dog into it.
        return setPose == null ? dog.isSitting() : (boolean) call(isOrdered, dog);
    }

    void show(Wolf dog, boolean isSitting) {
        // Another plugin hears of every call, so none without a change.
        if (setPose != null && dog.isSitting() != isSitting) {
            call(setPose, dog, isSitting);
        }
    }

    private Object call(Method method, Wolf dog, Object... values) {
        try {
            return method.invoke(gameDog.invoke(dog), values);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
