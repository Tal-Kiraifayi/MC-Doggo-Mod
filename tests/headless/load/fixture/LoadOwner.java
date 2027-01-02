package loadfixture;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/** The stand-in owner of all dogs, joined as tests/headless/bring-it-screen does. make_dogs.py writes its UUID as OWNER. */
final class LoadOwner {
    static final UUID ID = new UUID(1L, 2L);

    private LoadOwner() {}

    /** Joins the owner above the middle of the floor, hovering, so that every dog is within a few blocks of it. */
    static void join(ServerLevel world, BiConsumer<Connection, CommonListenerCookie> configure) {
        var cookie = CommonListenerCookie.createInitial(new GameProfile(ID, "load_owner"), false);
        var owner = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
        owner.snapTo(0.5, 101, 0.5, 0, 0);
        owner.setNoGravity(true);
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        configure.accept(connection, cookie);
        world.getServer().getPlayerList().placeNewPlayer(connection, owner, cookie);
        owner.setGameMode(GameType.SURVIVAL);
    }
}
