package doggofixture;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** An owner without a network, who remembers what their game would show and play of a quirk. */
final class QuirkWitness {
    static final String SHAKE = "event 8";
    static final String STOP_SHAKING = "event 56";
    static final String SNOWFLAKES = "snowflakes";
    static final String THREE_HEARTS = "3 hearts";
    /** In blocks. Other dogs of the stage are further away from this one. */
    private static final double BESIDE_THE_DOG = 3;
    /** What the game sends at first, before a client has asked for more or less. */
    private static final float CHUNKS_PER_TICK = 9;

    final ServerPlayer player;
    private final EmbeddedChannel channel;
    private final List<String> noticed = new ArrayList<>();
    /** The animals and things that the owner's game shows, by their numbers. */
    private final Set<Integer> shown = new HashSet<>();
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

    /** Call this in each tick in which the dog moves: what it did counts only if it is heard beside it. */
    void listen() {
        readAll();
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

    /** For the log. Without its picture, an owner's game hears of no entity event of the dog, so that is told too. */
    String account() {
        readAll();
        return "noticed: " + noticed + (shown.contains(watched.getId()) ? "" : ", but the owner's game does not show the dog");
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

    /**
     * As a client does, which answers and moves all the time. On NeoForge the game asks whether a player sees an animal only
     * when the animal appears or one of the two moves, and the answer is no until the chunk was sent: ChunkMap.TrackedEntity.
     * A new owner and a dog that stand still would never see each other. Paper asks in every tick.
     */
    private void answerChunks() {
        player.connection.handleChunkBatchReceived(new ServerboundChunkBatchReceivedPacket(CHUNKS_PER_TICK));
        player.level().getChunkSource().move(player);
    }

    private void remember(Object packet) {
        if (packet instanceof ClientboundChunkBatchFinishedPacket) {
            answerChunks();
        } else if (packet instanceof ClientboundAddEntityPacket appears) {
            shown.add(appears.getId());
        } else if (packet instanceof ClientboundRemoveEntitiesPacket disappears) {
            shown.removeAll(disappears.entityIds());
        } else if (packet instanceof ClientboundSoundPacket sound && sound.getPitch() == 1
                && isBesideTheDog(sound.getX(), sound.getY(), sound.getZ())) {
            // The game plays every sound of an animal by itself with a pitch by chance.
            var name = sound.getSound().value().location().getPath();
            noticed.add(name.substring(name.lastIndexOf('.') + 1));
        } else if (packet instanceof ClientboundEntityEventPacket event && watched != null
                && event.getEntity(watched.level()) == watched) {
            noticed.add("event " + event.getEventId());
        } else if (packet instanceof ClientboundLevelParticlesPacket particles
                && isBesideTheDog(particles.x(), particles.y(), particles.z())) {
            if (particles.particle().getType() == ParticleTypes.SNOWFLAKE) {
                noticed.add(SNOWFLAKES);
            } else if (particles.particle().getType() == ParticleTypes.HEART) {
                noticed.add(particles.count() + " hearts");
            }
        }
    }

    private boolean isBesideTheDog(double x, double y, double z) {
        return watched != null && watched.position().distanceTo(new Vec3(x, y, z)) < BESIDE_THE_DOG;
    }
}
