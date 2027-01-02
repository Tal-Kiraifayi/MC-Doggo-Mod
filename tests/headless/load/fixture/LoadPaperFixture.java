package loadfixture;

import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper: puts the owner online one tick after the start. */
public final class LoadPaperFixture extends JavaPlugin {
    @Override
    public void onEnable() {
        getServer().getScheduler().runTask(this, () -> {
            LoadOwner.join(((CraftWorld) getServer().getWorlds().get(0)).getHandle(), (connection, cookie) -> {});
            getLogger().info("LOADFIXTURE owner online");
        });
    }
}
