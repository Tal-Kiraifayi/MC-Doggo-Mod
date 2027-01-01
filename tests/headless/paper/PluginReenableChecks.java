package doggofixture;

import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;

/**
 * Doggo is disabled and enabled again in a running server, as an administrator's plugin manager does it. Bukkit's rule:
 * a disabled plugin has no listeners and no tasks. After the second enable the plugin has as many as after the first,
 * and a dog, its state and its perk work as before. The plugin has no commands (plugin.yml), so its recipe stands in
 * for "answers".
 */
final class PluginReenableChecks {
    private static final String PLUGIN = "MCDoggoMod";
    private static final int CHUNK = 131;
    private static final NamespacedKey DOG_TAG_RECIPE = new NamespacedKey("mcdoggomod", "dog_tag");

    private final BringItScreenChecks platformPart;
    private final LifecycleDog dog;

    PluginReenableChecks(net.minecraft.server.level.ServerLevel world, BringItScreenChecks platformPart) {
        this.platformPart = platformPart;
        this.dog = new LifecycleDog(world, platformPart, CHUNK);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, dog::spawn).then(() -> true, this::disableAndEnableAgain);
    }

    private void disableAndEnableAgain() {
        var doggo = Bukkit.getPluginManager().getPlugin(PLUGIN);
        if (doggo == null) {
            throw new IllegalStateException("The plugin " + PLUGIN + " is not loaded");
        }
        dog.remember();
        int listeners = listenersOf(doggo);
        int tasks = tasksOf(doggo);
        check(dog.bitesThreeTimesAsHard(), "a dog's perk works before the plugin is disabled");
        disabled(doggo);
        Bukkit.getPluginManager().disablePlugin(doggo);
        Bukkit.getPluginManager().enablePlugin(doggo);
        enabledAgain(doggo, listeners, tasks);
        dog.remove();
    }

    private void disabled(Plugin doggo) {
        check(!doggo.isEnabled() && listenersOf(doggo) == 0 && tasksOf(doggo) == 0,
                "disabling the plugin leaves it no listener and no task");
        check(dog.bitesAsInTheGame(), "a dog bites as in the game while the plugin is disabled");
        // Nothing shows that Bukkit removes recipes on disable, so the check below must not pass on a leftover.
        Bukkit.removeRecipe(DOG_TAG_RECIPE);
    }

    private void enabledAgain(Plugin doggo, int listenersBefore, int tasksBefore) {
        check(doggo.isEnabled(), "the plugin can be enabled again");
        check(listenersBefore > 0 && listenersOf(doggo) == listenersBefore,
                "enabling the plugin again registers its listeners once, not twice");
        check(tasksBefore > 0 && tasksOf(doggo) == tasksBefore,
                "enabling the plugin again starts its tasks once, not twice");
        if (!dog.keepsItsState()) {
            System.out.println("FIXTURE NOTE Paper the dog differed after the enable: " + dog.differences());
        }
        check(dog.keepsItsState(), "after the plugin is enabled again the dog keeps its state");
        check(dog.bitesThreeTimesAsHard(), "after the plugin is enabled again the dog's perk works");
        check(Bukkit.getRecipe(DOG_TAG_RECIPE) != null, "after the plugin is enabled again the dog tag recipe is back");
    }

    private static int listenersOf(Plugin plugin) {
        return HandlerList.getRegisteredListeners(plugin).size();
    }

    private static int tasksOf(Plugin plugin) {
        return (int) Bukkit.getScheduler().getPendingTasks().stream().filter(task -> task.getOwner() == plugin).count();
    }

    private void check(boolean passed, String property) {
        platformPart.check(passed, "Paper " + property);
    }
}
