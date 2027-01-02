package loadfixture;

import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/** NeoForge: puts the owner online when the server has started. */
@Mod("load_fixture")
public final class LoadNeoForgeFixture {
    public LoadNeoForgeFixture() {
        NeoForge.EVENT_BUS.addListener(this::started);
    }

    private void started(ServerStartedEvent event) {
        var server = event.getServer();
        LoadOwner.join(server.overworld(), (connection, cookie) -> {
            if (!NetworkRegistry.initializeOtherConnection(new ServerConfigurationPacketListenerImpl(server, connection, cookie))) {
                throw new IllegalStateException("The server refuses a client without NeoForge");
            }
        });
        System.out.println("LOADFIXTURE owner online");
    }
}
