package loadfixture;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * NeoForge: puts the owner online when the server has started, and times the whole tick. The game stores the time that
 * `/tick query` reports before it fires ServerTickEvent.Post (MinecraftServer.tickServer), so that command leaves out
 * all work in Post handlers, which is where Doggo looks at its dogs. This times Pre (first) to Post (last) instead, and
 * prints the same percentiles as the command, each 100 ticks.
 */
@Mod("load_fixture")
public final class LoadNeoForgeFixture {
    private static final int SAMPLE = 100;
    private final long[] tickNanos = new long[SAMPLE];
    private long tickStart;
    private long ticks;

    public LoadNeoForgeFixture() {
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerTickEvent.Pre event) -> tickStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerTickEvent.Post event) -> tally(System.nanoTime() - tickStart));
    }

    private void tally(long nanos) {
        tickNanos[(int) (ticks++ % SAMPLE)] = nanos;
        if (ticks % SAMPLE == 0) {
            var sorted = tickNanos.clone();
            Arrays.sort(sorted);
            System.out.println(String.format(Locale.ROOT,
                    "LOADFIXTURE whole-tick Percentiles: P50: %.2fms P95: %.2fms P99: %.2fms. Sample: %d",
                    sorted[SAMPLE / 2] / 1e6, sorted[SAMPLE * 95 / 100] / 1e6, sorted[SAMPLE * 99 / 100] / 1e6, SAMPLE));
        }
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
