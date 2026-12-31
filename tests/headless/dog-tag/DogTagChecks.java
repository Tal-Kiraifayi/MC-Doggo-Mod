package doggofixture;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * The dog tag with players on a real server, the same on both platforms (docs/design/dog-tag-item.md). The players are
 * stand-ins without a network, as in {@link BringItScreenChecks}, which also gives this class the platform's own part.
 */
final class DogTagChecks {
    /** The same text for both platforms: a dog tag made on one has to be a dog tag on the other. */
    private static final String DOG_TAG = """
            {id:"minecraft:recovery_compass",count:1,components:{
              "minecraft:item_name":"Dog Tag",
              "minecraft:lore":["Use it on your own dog"],
              "minecraft:item_model":"minecraft:name_tag",
              "minecraft:custom_data":{PublicBukkitValues:{"mcdoggomod:dog_tag":1b}}}}
            """;
    private static final String OWNER = "dog_tag_owner";
    private static final String STRANGER = "dog_tag_other";
    private static final String DOG_NAME = "Rex";
    private static final String FIRST_LINE = "Rex \u00b7 Owner: dog_tag_owner";
    private static final String SECOND_LINE = "Border Collie (Companion) \u00b7 Agility Marathoner, Bring It";
    private static final String NOT_THE_OWNER = "Only this dog's owner can put a dog tag on it.";

    /** Between the chunks of the other checks. */
    private static final int CHUNK = 50;
    private static final BlockPos PLACE = new BlockPos(CHUNK * 16 + 8, BringItScreenChecks.HEIGHT, 8);
    private static final int FLOOR_RADIUS = 7;
    private static final int STEP_BACK = 2;

    private final ServerLevel world;
    private final String platform;
    private final BringItScreenChecks platformPart;
    private StandIn owner;
    private StandIn stranger;
    private Wolf tagged;
    private Wolf untagged;
    private Wolf protectedDog;
    private Wolf dying;

    DogTagChecks(ServerLevel world, String platform, BringItScreenChecks platformPart) {
        this.world = world;
        this.platform = platform;
        this.platformPart = platformPart;
    }

    /** The platform's fixture cancels every interaction with this dog, as a plugin or mod that protects it would. */
    boolean isProtected(UUID entity) {
        return protectedDog != null && protectedDog.getUUID().equals(entity);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, this::prepare)
                .then(() -> world.isPositionEntityTicking(PLACE), this::use)
                .then(() -> dying.isRemoved(), this::dropped)
                .then(this::strangerHasReadBothLines, this::looked);
    }

    void addAfterRestartTo(WaitingSteps steps) throws IOException {
        var dog = UUID.fromString(Files.readString(taggedDogFile()));
        world.setChunkForced(CHUNK, 0, true);
        steps.then(() -> world.getEntity(dog) != null, () -> check(
                world.getEntity(dog) instanceof Wolf wolf && wearsTag(wolf) && isNamed(wolf),
                "dog tag and name survive a restart"));
    }

    private Path taggedDogFile() {
        return world.getServer().getWorldPath(LevelResource.ROOT).resolve("dog-tag-fixture-dog");
    }

    private void prepare() {
        world.setChunkForced(CHUNK, 0, true);
        world.getChunk(CHUNK, 0);
        for (BlockPos floor : BlockPos.betweenClosed(PLACE.offset(-FLOOR_RADIUS, -1, -FLOOR_RADIUS),
                PLACE.offset(FLOOR_RADIUS, -1, FLOOR_RADIUS))) {
            world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        }
        owner = new StandIn(OWNER);
        stranger = new StandIn(STRANGER);
        tagged = spawnDog(-6);
        untagged = spawnDog(-2);
        protectedDog = spawnDog(2);
        dying = spawnDog(6);
    }

    private Wolf spawnDog(int offset) {
        var dog = new Wolf(EntityTypes.WOLF, world);
        dog.setNoAi(true);
        dog.setNoGravity(true);
        dog.setPersistenceRequired();
        dog.setTame(true, false);
        dog.setOwner(owner.player);
        dog.setPos(PLACE.getX() + offset + 0.5, PLACE.getY(), PLACE.getZ() + 0.5);
        platformPart.giveBringIt(dog);
        if (!world.addFreshEntity(dog)) {
            throw new IllegalStateException("Fixture dog failed to spawn");
        }
        return dog;
    }

    private void use() throws IOException {
        recipe();

        int left = owner.use(dogTags(2), tagged);
        check(left == 1 && wearsTag(tagged), "putting a dog tag on uses up one");
        boolean sat = tagged.isOrderedToSit();
        left = owner.use(dogTags(2), tagged);
        check(left == 2 && tagged.isOrderedToSit() == sat, "a second dog tag is refused and not used up");

        left = stranger.use(dogTags(1), untagged);
        check(left == 1 && !wearsTag(untagged) && stranger.hasRead(NOT_THE_OWNER),
                "somebody who isn't the owner is refused, hears why, and keeps the dog tag");
        left = owner.use(dogTags(1), protectedDog);
        check(left == 1 && !wearsTag(protectedDog), "an interaction that somebody else cancelled stays cancelled");

        left = stranger.use(nameTag(), untagged);
        check(left == 0 && isNamed(untagged) && !wearsTag(untagged), "a name tag still names a dog without a dog tag");
        left = stranger.use(nameTag(), tagged);
        check(left == 0 && isNamed(tagged) && wearsTag(tagged), "a name tag still names a dog with a dog tag");
        Files.writeString(taggedDogFile(), tagged.getUUID().toString());

        owner.player.setGameMode(GameType.CREATIVE);
        left = owner.use(dogTags(1), dying);
        owner.player.setGameMode(GameType.SURVIVAL);
        check(left == 1 && wearsTag(dying), "a player in creative mode keeps the dog tag");
        owner.player.getInventory().clearContent();
        owner.standBefore(tagged);
        dying.kill(world);

        stranger.standBefore(tagged);
    }

    private void recipe() {
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.NAME_TAG), new ItemStack(Items.INK_SAC)));
        var made = world.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, world)
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        check(isOneDogTag(made), "a name tag and an ink sac make one dog tag");
    }

    private void dropped() {
        var drops = world.getEntitiesOfClass(ItemEntity.class, dying.getBoundingBox().inflate(3, 50, 3)).stream()
                .map(ItemEntity::getItem).toList();
        check(drops.size() == 1 && isOneDogTag(drops.getFirst()),
                "the dog tag drops once when the dog dies, with mob drops off");
    }

    private boolean strangerHasReadBothLines() {
        return stranger.hasRead(FIRST_LINE) && stranger.hasRead(SECOND_LINE);
    }

    private void looked() {
        check(strangerHasReadBothLines(), "a look at a dog with a dog tag shows its two lines to anybody");
    }

    private ItemStack dogTags(int count) {
        try {
            var ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            return ItemStack.CODEC.parse(ops, TagParser.parseCompoundFully(DOG_TAG)).getOrThrow().copyWithCount(count);
        } catch (CommandSyntaxException failure) {
            throw new IllegalStateException(failure);
        }
    }

    /** Compares the saved form: Paper's own text class isn't equal to the game's in both directions. */
    private boolean isOneDogTag(ItemStack item) {
        return !item.isEmpty() && saved(item).equals(saved(dogTags(1)));
    }

    private Tag saved(ItemStack item) {
        var ops = world.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.CODEC.encodeStart(ops, item).getOrThrow();
    }

    private static ItemStack nameTag() {
        var tag = new ItemStack(Items.NAME_TAG);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal(DOG_NAME));
        return tag;
    }

    private static boolean isNamed(Wolf dog) {
        return dog.getCustomName() != null && DOG_NAME.equals(dog.getCustomName().getString());
    }

    /** Read where a save has it, on Paper or on NeoForge. */
    private boolean wearsTag(Wolf dog) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
        dog.saveWithoutId(output);
        CompoundTag saved = output.buildResult();
        return saved.getCompoundOrEmpty("BukkitValues").getBooleanOr("mcdoggomod:dog_tag", false)
                || saved.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("mc_doggo_mod:dog_tag")
                        .getBooleanOr("value", false);
    }

    private void check(boolean passed, String property) {
        platformPart.check(passed, platform + " " + property);
    }

    /** A player without a network, who remembers every text above their hotbar. */
    private final class StandIn {
        private final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        private final EmbeddedChannel channel = new EmbeddedChannel(connection);
        private final Set<String> read = new HashSet<>();
        private final ServerPlayer player;

        private StandIn(String name) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
            player = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
            player.snapTo(PLACE.getX() + 0.5, PLACE.getY(), PLACE.getZ() + 0.5 - STEP_BACK, 0, 0);
            platformPart.configure(connection, cookie);
            world.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
        }

        /** Uses the item on the dog, as a client's packet does, and returns how many are left in the hand. */
        private int use(ItemStack item, Wolf dog) {
            standBefore(dog);
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
            player.connection.handleInteract(
                    new ServerboundInteractPacket(dog.getId(), InteractionHand.MAIN_HAND, dog.position(), false));
            return player.getItemInHand(InteractionHand.MAIN_HAND).getCount();
        }

        private void standBefore(Wolf dog) {
            player.snapTo(dog.getX(), dog.getY(), dog.getZ() - STEP_BACK, 0, 0);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, dog.getBoundingBox().getCenter());
        }

        private boolean hasRead(String text) {
            channel.flushOutbound();
            for (Object sent; (sent = channel.readOutbound()) != null; ) {
                if (sent instanceof ClientboundBundlePacket bundle) {
                    bundle.subPackets().forEach(this::remember);
                } else {
                    remember(sent);
                }
            }
            return read.contains(text);
        }

        /** Paper and NeoForge use a different packet for the same place on the screen. */
        private void remember(Object packet) {
            if (packet instanceof ClientboundSetActionBarTextPacket actionBar) {
                read.add(actionBar.text().getString());
            } else if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                read.add(chat.content().getString());
            }
        }
    }
}
