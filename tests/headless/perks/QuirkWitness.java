package doggofixture;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;

/** An owner without a network, who remembers what their game would show and play of a quirk. */
final class QuirkWitness {
    static final String SHAKE = "event 8";
    static final String STOP_SHAKING = "event 56";
    static final String SNOWFLAKES = "snowflakes";
    static final String THREE_HEARTS = "3 hearts";

    final ServerPlayer player;
    private final EmbeddedChannel channel;
    private final List<String> noticed = new ArrayList<>();
    private Wolf watched;

    QuirkWitness(ServerLevel world, BringItScreenChecks platformPart, BlockPos place, String name) {
        var connection = new Connection(PacketFlow.SERVERBOUND);
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        player = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
        player.snapTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, 0, 0);
        channel = new EmbeddedChannel(connection);
        platformPart.configure(connection, cookie);
        world.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
    }

    void watch(Wolf dog) {
        watched = dog;
        forget();
    }

    void forget() {
        readAll();
        noticed.clear();
    }

    long times(String what) {
        readAll();
        return noticed.stream().filter(what::equals).count();
    }

    boolean has(String what) {
        return times(what) > 0;
    }

    List<String> all() {
        readAll();
        return List.copyOf(noticed);
    }

    private void readAll() {
        channel.flushOutbound();
        for (Object sent; (sent = channel.readOutbound()) != null; ) {
            if (sent instanceof ClientboundBundlePacket bundle) {
                bundle.subPackets().forEach(this::remember);
            } else {
                remember(sent);
            }
        }
    }

    private void remember(Object packet) {
        if (packet instanceof ClientboundSoundPacket sound && sound.getPitch() == 1) {
            // The game plays every sound of an animal by itself with a pitch by chance.
            var name = sound.getSound().value().location().getPath();
            noticed.add(name.substring(name.lastIndexOf('.') + 1));
        } else if (packet instanceof ClientboundEntityEventPacket event && watched != null
                && event.getEntity(watched.level()) == watched) {
            noticed.add("event " + event.getEventId());
        } else if (packet instanceof ClientboundLevelParticlesPacket particles) {
            if (particles.particle().getType() == ParticleTypes.SNOWFLAKE) {
                noticed.add(SNOWFLAKES);
            } else if (particles.particle().getType() == ParticleTypes.HEART) {
                noticed.add(particles.count() + " hearts");
            }
        }
    }
}
