package doggofixture;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundShowDialogPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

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
    private static final String SHORT_LINE = "Rex \u00b7 Border Collie \u00b7 Owner: dog_tag_owner";
    /** In every short line, and in no refusal. */
    private static final String PART_OF_A_LINE = "Owner: ";
    /** The profile of the fixture's dogs has no origin, as a dog from before has none. */
    private static final List<String> FIELDS = List.of("Name: Rex", "Owner: dog_tag_owner", "Breed: Border Collie",
            "Role: Companion", "Quirk: Agility Marathoner", "Perk Lv 1: Bring It", "Born or tamed: unknown");
    private static final String NOT_THE_OWNER = "Only this dog's owner can put a dog tag on it.";
    private static final String NO_BREED = "Doggo knows no breed for this dog, so it can't wear a dog tag.";
    private static final String MEMORIAL = "Dog Tag Memorial";

    /** Early in a minute of the clock, because the moment is saved a tick or two after the event. */
    private static final int CLOCK_AT_ORIGIN = 12 * 24_000 + 2_505;
    private static final String TIME_AT_ORIGIN = "Day 12, 08:30";
    private static final int CLOCK_AT_DEATH = 87 * 24_000 + 5_005;
    private static final String TIME_AT_DEATH = "Day 87, 11:00";

    /** A born dog with a dog tag, as the other platform saved it. */
    private static final String IMPORTED_PROFILE = "2|border_collie|COMPANION|border_collie|border_collie|BORN";
    private static final String IMPORTED_MOMENT = "1|120000|1|2|3|minecraft:overworld";
    /** Larger than an int, so that nobody reads it as one. */
    private static final long IMPORTED_BARK = 5_000_000_000L;
    private static final String IMPORTED_ORIGIN = "Born: Day 5, 06:00, at 1, 2, 3";

    /** Between the chunks of the other checks. */
    private static final int CHUNK = 50;
    private static final BlockPos PLACE = new BlockPos(CHUNK * 16 + 8, BringItScreenChecks.HEIGHT, 8);
    private static final int FLOOR_RADIUS = 7;
    /** Far enough behind the first row that nobody who looks at a dog there sees one of these. */
    private static final int SECOND_ROW = 5;
    private static final int STEP_BACK = 2;
    /** A bone tames one time in three. */
    private static final int MOST_BONES = 200;
    private static final int ANVIL_RESULT = 2;

    private final ServerLevel world;
    private final String platform;
    private final BringItScreenChecks platformPart;
    private StandIn owner;
    private StandIn stranger;
    private StandIn atUntagged;
    private StandIn behindTheWall;
    private Wolf tagged;
    private Wolf untagged;
    private Wolf walled;
    private Wolf protectedDog;
    private Wolf withoutBreed;
    private Wolf survivor;
    private Wolf wild;
    private Wolf shorn;
    private Wolf imported;
    /** Its profile from the other platform can't be read. */
    private Wolf unreadable;
    private Wolf puppy;
    private List<String> textBeforeDeath;

    DogTagChecks(ServerLevel world, String platform, BringItScreenChecks platformPart) {
        this.world = world;
        this.platform = platform;
        this.platformPart = platformPart;
    }

    /** The platform's fixture cancels every interaction with this dog, as a plugin or mod that protects it would. */
    boolean isProtected(UUID entity) {
        return is(protectedDog, entity);
    }

    /** The platform's fixture cancels the death of this dog, as a plugin or mod that saves it would. */
    boolean isSaved(UUID entity) {
        return is(survivor, entity);
    }

    private static boolean is(Wolf dog, UUID entity) {
        return dog != null && dog.getUUID().equals(entity);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, this::prepare)
                .then(() -> world.isPositionEntityTicking(PLACE), this::use)
                .then(() -> savedText(wild, "origin_moment") != null && savedText(puppy, "origin_moment") != null,
                        this::tamedAndBorn)
                .then(() -> wild.isRemoved(), this::memorial)
                .then(() -> stranger.hasRead(SHORT_LINE), this::looked);
    }

    void addAfterRestartTo(WaitingSteps steps) throws IOException {
        var lines = Files.readAllLines(dogsFile());
        var dog = UUID.fromString(lines.get(0));
        var born = UUID.fromString(lines.get(1));
        world.setChunkForced(CHUNK, 0, true);
        steps.then(() -> world.getEntity(dog) != null && world.getEntity(born) != null, () -> {
            check(world.getEntity(dog) instanceof Wolf wolf && wearsTag(wolf) && isNamed(wolf),
                    "dog tag and name survive a restart");
            check(world.getEntity(born) instanceof Wolf wolf && lines.get(2).equals(savedText(wolf, "profile"))
                    && lines.get(3).equals(savedText(wolf, "origin_moment")),
                    "a puppy's profile and the moment of its birth survive a restart unchanged");
        });
    }

    private Path dogsFile() {
        return world.getServer().getWorldPath(LevelResource.ROOT).resolve("dog-tag-fixture-dogs");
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
        atUntagged = new StandIn("dog_tag_untagged");
        behindTheWall = new StandIn("dog_tag_wall");
        tagged = spawnDog(-6, 0);
        untagged = spawnDog(-4, 0);
        walled = spawnDog(-2, 0);
        protectedDog = spawnDog(0, 0);
        withoutBreed = spawn(tamed(wolf(2, 0)));
        survivor = spawnDog(4, 0);
        wild = spawn(wolf(6, 0));
        shorn = spawnDog(0, SECOND_ROW);
        imported = spawn(tamed(wolf(2, SECOND_ROW)));
        unreadable = spawn(tamed(wolf(4, SECOND_ROW)));

        atUntagged.standBefore(untagged);
        behindTheWall.standBefore(walled);
        for (int up = 0; up < 2; up++) {
            world.setBlockAndUpdate(walled.blockPosition().offset(0, up, -1), Blocks.STONE.defaultBlockState());
        }
    }

    /** A tame dog with the Bring It perk. */
    private Wolf spawnDog(int x, int z) {
        var dog = tamed(wolf(x, z));
        platformPart.giveBringIt(dog);
        return spawn(dog);
    }

    private Wolf wolf(int x, int z) {
        var wolf = new Wolf(EntityTypes.WOLF, world);
        holdStill(wolf);
        wolf.setPos(PLACE.getX() + x + 0.5, PLACE.getY(), PLACE.getZ() + z + 0.5);
        return wolf;
    }

    private static void holdStill(Wolf wolf) {
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setPersistenceRequired();
    }

    private Wolf tamed(Wolf wolf) {
        wolf.setTame(true, false);
        wolf.setOwner(owner.player);
        return wolf;
    }

    private Wolf spawn(Wolf wolf) {
        if (!world.addFreshEntity(wolf)) {
            throw new IllegalStateException("Fixture dog failed to spawn");
        }
        return wolf;
    }

    private void use() throws Exception {
        recipe();
        putOn();
        nameTags();
        cancelledDeath();
        shears();
        window();

        platformPart.importTaggedDog(imported, IMPORTED_PROFILE, IMPORTED_MOMENT, IMPORTED_BARK);
        check(wearsTag(imported) && IMPORTED_ORIGIN.equals(stranger.windowOf(imported).getLast()),
                "the dog tag and the moment of birth move over from the other platform");

        check(Long.valueOf(IMPORTED_BARK).equals(PerkStage.lastBark(imported)),
                "the time of the last Sonic Bark moves over from the other platform");

        platformPart.importTaggedDog(unreadable, null, IMPORTED_MOMENT, IMPORTED_BARK);
        boolean cameWithTag = wearsTag(unreadable);
        owner.use(new ItemStack(Items.SHEARS), unreadable);
        check(cameWithTag && !saved(unreadable).toString().contains("dog_tag"),
                "a dog tag taken off a dog with an unreadable record from the other platform is gone from that record as well");

        owner.use(dogTags(1), walled);
        tameAndBreed();
        owner.player.getInventory().clearContent();
        stranger.standBefore(tagged);
    }

    private void recipe() {
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.NAME_TAG), new ItemStack(Items.INK_SAC)));
        var made = world.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, world)
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
        check(isOneDogTag(made), "a name tag and an ink sac make one dog tag");
    }

    private void putOn() {
        boolean sat = tagged.isOrderedToSit();
        int left = owner.use(dogTags(2), tagged);
        check(left == 1 && wearsTag(tagged) && tagged.isOrderedToSit() == sat,
                "putting a dog tag on uses up one and doesn't make the dog sit or stand up");
        left = owner.use(dogTags(2), tagged);
        check(left == 2 && tagged.isOrderedToSit() == sat, "a second dog tag is refused and not used up");
        left = owner.use(InteractionHand.OFF_HAND, dogTags(1), shorn);
        check(left == 0 && wearsTag(shorn), "a dog tag in the off hand goes on as well");

        left = stranger.use(dogTags(1), untagged);
        check(left == 1 && !wearsTag(untagged) && stranger.hasRead(NOT_THE_OWNER),
                "somebody who isn't the owner is refused, hears why, and keeps the dog tag");
        left = owner.use(dogTags(1), protectedDog);
        check(left == 1 && !wearsTag(protectedDog), "an interaction that somebody else cancelled stays cancelled");
        left = owner.use(dogTags(1), withoutBreed);
        check(left == 1 && !wearsTag(withoutBreed) && owner.hasRead(NO_BREED),
                "a dog without a breed is refused, and its owner hears why and keeps the dog tag");

        owner.player.setGameMode(GameType.CREATIVE);
        left = owner.use(dogTags(1), survivor);
        owner.player.setGameMode(GameType.SURVIVAL);
        check(left == 1 && wearsTag(survivor), "a player in creative mode keeps the dog tag");
    }

    private void nameTags() {
        int left = stranger.use(nameTag(), untagged);
        check(left == 0 && isNamed(untagged) && !wearsTag(untagged), "a name tag still names a dog without a dog tag");
        left = stranger.use(nameTag(), tagged);
        check(left == 0 && isNamed(tagged) && wearsTag(tagged), "a name tag still names a dog with a dog tag");
    }

    private void cancelledDeath() {
        survivor.kill(world);
        check(survivor.isAlive() && !survivor.isDeadOrDying() && wearsTag(survivor) && memorials().isEmpty(),
                "a dog whose death is cancelled keeps its dog tag");
    }

    private void shears() {
        stranger.use(new ItemStack(Items.SHEARS), shorn);
        check(wearsTag(shorn), "the shears of somebody else leave the dog tag on");

        shorn.setLeashedTo(owner.player, true);
        owner.use(new ItemStack(Items.SHEARS), shorn);
        boolean leadFirst = !shorn.isLeashed() && wearsTag(shorn);
        shorn.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.WOLF_ARMOR));
        owner.use(new ItemStack(Items.SHEARS), shorn);
        check(leadFirst && shorn.getBodyArmorItem().isEmpty() && wearsTag(shorn),
                "shears take a lead and the armor off before the dog tag");

        owner.use(new ItemStack(Items.SHEARS), shorn);
        check(!wearsTag(shorn) && owner.player.getMainHandItem().getDamageValue() == 1
                        && onTheGround(this::isOneDogTag).size() == 1,
                "the owner's shears take the dog tag off, wear by one, and leave a blank dog tag");
    }

    private void window() {
        check(FIELDS.equals(stranger.windowOf(tagged)),
                "sneaking and the swap key with empty hands open the window with every field for anybody");
        check(stranger.windowOf(tagged, false, ItemStack.EMPTY).isEmpty()
                        && stranger.windowOf(tagged, true, new ItemStack(Items.STICK)).isEmpty()
                        && stranger.windowOf(untagged).isEmpty(),
                "no window opens without sneaking, with an item in hand, or for a dog without a dog tag");
        check(owner.sneakAndUseOpensBringIt(tagged), "sneaking and use still open the Bring It screen of a tagged dog");
    }

    /** Both in the game's own way, so that the platform's own event tells Doggo. */
    private void tameAndBreed() {
        setClock(CLOCK_AT_ORIGIN);
        for (int bones = 0; bones < MOST_BONES && !wild.isTame(); bones++) {
            owner.use(new ItemStack(Items.BONE), wild);
        }
        var mother = spawnDog(-4, SECOND_ROW);
        var father = spawnDog(-2, SECOND_ROW);
        mother.spawnChildFromBreeding(world, father);
        puppy = world.getEntitiesOfClass(Wolf.class, mother.getBoundingBox().inflate(1), Wolf::isBaby).getFirst();
        holdStill(puppy);
        // They stand where the puppy is and would be looked at instead.
        mother.discard();
        father.discard();
    }

    private void setClock(int ticks) {
        var server = world.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "time set " + ticks);
    }

    private void tamedAndBorn() throws IOException {
        owner.use(dogTags(1), wild);
        owner.use(dogTags(1), puppy);
        textBeforeDeath = stranger.windowOf(wild);
        check(!textBeforeDeath.isEmpty() && textBeforeDeath.getLast().equals("Tamed: " + TIME_AT_ORIGIN + at(wild)),
                "a tamed dog says when and where it was tamed");
        var ofPuppy = stranger.windowOf(puppy);
        check(!ofPuppy.isEmpty() && ofPuppy.getLast().equals("Born: " + TIME_AT_ORIGIN + at(puppy)),
                "a puppy says when and where it was born");
        Files.write(dogsFile(), List.of(tagged.getUUID().toString(), puppy.getUUID().toString(),
                savedText(puppy, "profile"), savedText(puppy, "origin_moment")));

        // Out of reach of what the dog drops.
        owner.standBefore(tagged);
        stranger.standBefore(tagged);
        setClock(CLOCK_AT_DEATH);
        wild.kill(world);
    }

    private static String at(Wolf dog) {
        var place = dog.blockPosition();
        return ", at " + place.getX() + ", " + place.getY() + ", " + place.getZ();
    }

    private void memorial() {
        var expected = new ArrayList<>(textBeforeDeath);
        expected.add("Died: " + TIME_AT_DEATH + at(wild));
        var found = memorials();
        check(found.size() == 1 && expected.equals(textOf(found.getFirst())),
                "a dead dog's tag drops once as a memorial with its text and its death, with mob drops off");
        if (found.isEmpty()) {
            return;
        }
        int left = owner.use(found.getFirst().copy(), untagged);
        check(left == 1 && !wearsTag(untagged), "a memorial can't be put on a dog");
        // The blank dog tag shows that this anvil does rename.
        check(renamed(found.getFirst()).isEmpty() && !renamed(dogTags(1)).isEmpty(), "an anvil can't rename a memorial");
        owner.player.getInventory().clearContent();
        stranger.standBefore(tagged);
    }

    private List<ItemStack> memorials() {
        return onTheGround(item -> MEMORIAL.equals(
                item.getOrDefault(DataComponents.ITEM_NAME, Component.empty()).getString()));
    }

    private List<ItemStack> onTheGround(Predicate<ItemStack> wanted) {
        return world.getEntitiesOfClass(ItemEntity.class, new AABB(PLACE).inflate(FLOOR_RADIUS, 50, FLOOR_RADIUS)).stream()
                .map(ItemEntity::getItem).filter(wanted).toList();
    }

    private static List<String> textOf(ItemStack item) {
        return item.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().stream().map(Component::getString).toList();
    }

    private ItemStack renamed(ItemStack item) {
        var anvil = new AnvilMenu(0, owner.player.getInventory(), ContainerLevelAccess.create(world, PLACE));
        anvil.getSlot(0).set(item.copy());
        anvil.setItemName("Another name");
        return anvil.getSlot(ANVIL_RESULT).getItem();
    }

    /** The other two were there in the same tick as the stranger, and as near to a dog. */
    private void looked() {
        check(stranger.hasRead(SHORT_LINE), "a look at a dog with a dog tag shows its line to anybody");
        check(!atUntagged.hasReadPart(PART_OF_A_LINE), "a dog without a dog tag shows no line");
        check(wearsTag(walled) && !behindTheWall.hasReadPart(PART_OF_A_LINE), "a wall hides the line of a dog tag");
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

    private boolean wearsTag(Wolf dog) {
        var saved = saved(dog);
        return saved.getCompoundOrEmpty("BukkitValues").getBooleanOr("mcdoggomod:dog_tag", false)
                || saved.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("mc_doggo_mod:dog_tag")
                        .getBooleanOr("value", false);
    }

    /** One of Doggo's own texts, or null. */
    private String savedText(Wolf dog, String key) {
        var saved = saved(dog);
        var attachments = saved.getCompoundOrEmpty("neoforge:attachments");
        return saved.getCompoundOrEmpty("BukkitValues").getString("mcdoggomod:" + key)
                .or(() -> attachments.getString("mc_doggo_mod:" + key))
                .or(() -> attachments.getCompoundOrEmpty("mc_doggo_mod:" + key).getString("value")).orElse(null);
    }

    /** As a save has it, on Paper or on NeoForge. */
    static CompoundTag saved(Entity entity) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    private void check(boolean passed, String property) {
        platformPart.check(passed, platform + " " + property);
    }

    /** A player without a network, who remembers every text above their hotbar and the last window. */
    private final class StandIn {
        private final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        private final EmbeddedChannel channel = new EmbeddedChannel(connection);
        private final Set<String> read = new HashSet<>();
        private List<String> window = List.of();
        private final ServerPlayer player;

        private StandIn(String name) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
            player = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
            player.snapTo(PLACE.getX() + 0.5, PLACE.getY(), PLACE.getZ() + 0.5 - STEP_BACK, 0, 0);
            platformPart.configure(connection, cookie);
            world.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
        }

        private int use(ItemStack item, Wolf dog) {
            return use(InteractionHand.MAIN_HAND, item, dog);
        }

        /** Uses the item on the dog, as a client's packet does, and returns how many are left in the hand. */
        private int use(InteractionHand hand, ItemStack item, Wolf dog) {
            standBefore(dog);
            hold(hand, item);
            player.connection.handleInteract(new ServerboundInteractPacket(dog.getId(), hand, dog.position(), false));
            return player.getItemInHand(hand).getCount();
        }

        private void hold(InteractionHand hand, ItemStack item) {
            player.getInventory().clearContent();
            player.setItemInHand(hand, item);
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        }

        private boolean sneakAndUseOpensBringIt(Wolf dog) {
            standBefore(dog);
            hold(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.connection.handleInteract(
                    new ServerboundInteractPacket(dog.getId(), InteractionHand.MAIN_HAND, dog.position(), true));
            boolean opened = player.containerMenu != player.inventoryMenu
                    && player.containerMenu.getType() == MenuType.HOPPER;
            player.closeContainer();
            player.setShiftKeyDown(false);
            return opened;
        }

        private List<String> windowOf(Wolf dog) {
            return windowOf(dog, true, ItemStack.EMPTY);
        }

        /** Presses the key that swaps the hands and returns the lines of the window that opens, or none. */
        private List<String> windowOf(Wolf dog, boolean sneaking, ItemStack held) {
            standBefore(dog);
            hold(InteractionHand.MAIN_HAND, held);
            readAll();
            window = List.of();
            player.setShiftKeyDown(sneaking);
            player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                    ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
            player.setShiftKeyDown(false);
            readAll();
            return window;
        }

        private void standBefore(Wolf dog) {
            player.snapTo(dog.getX(), dog.getY(), dog.getZ() - STEP_BACK, 0, 0);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, dog.getBoundingBox().getCenter());
        }

        private boolean hasRead(String text) {
            readAll();
            return read.contains(text);
        }

        private boolean hasReadPart(String part) {
            readAll();
            return read.stream().anyMatch(text -> text.contains(part));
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

        /** Paper and NeoForge use a different packet for the same place on the screen. */
        private void remember(Object packet) {
            if (packet instanceof ClientboundSetActionBarTextPacket actionBar) {
                read.add(actionBar.text().getString());
            } else if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                read.add(chat.content().getString());
            } else if (packet instanceof ClientboundShowDialogPacket dialog) {
                window = dialog.dialog().value().common().body().stream().map(PlainMessage.class::cast)
                        .map(line -> line.contents().getString()).toList();
            }
        }
    }
}
