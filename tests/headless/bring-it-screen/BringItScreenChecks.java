package doggofixture;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;
import net.minecraft.network.HashedStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Bring It screen with a player on a real server, the same on both platforms (issue #73). The player is the game's
 * own mock from GameTestHelper: a real ServerPlayer without a network. Every step goes in as the packet a client sends.
 *
 * <p>{@link #addTo} queues the checks of the first server run, which ends with one screen still open.
 * {@link #addAfterRestartTo} queues the check of the next run, which looks for that screen's items.
 */
abstract class BringItScreenChecks {
    /** Above every hill of a new world: a dog inside one would suffocate while the checks still need it. */
    static final int HEIGHT = 300;
    private static final String BRING_IT = "1|border_collie|COMPANION|border_collie|border_collie";
    private static final int FIRST_CHUNK = 25;
    /** Too far from everything else for another player or fixture to keep its chunk loaded. */
    private static final int LONELY_CHUNK = 120;
    private static final int FAR_AWAY = 1000;
    private static final int MIDDLE_OF_CHUNK = 8;
    private static final int FLOOR_RADIUS = 7;
    /** Enough to double an item that is still in the menu, and an end for a menu that never empties. */
    private static final int CLOSES_DURING_DROPS = 3;
    private static final int FIRST_SPARE = 2;
    private static final int LAST_SPARE = 4;
    private static final int SCREEN_SLOTS = 5;
    private static final int FIRST_HOTBAR_SLOT = 32;
    private static final int OFF_HAND = 40;
    private static final int BESIDE_THE_SLOTS = -999;

    private static final int LEFT = 0;
    private static final int RIGHT = 1;
    private static final int CREATIVE_DRAG = 2;

    /** What the clicks try to put into a spare slot, and what lies in one when the screen closes. */
    private static final Item SPARE_ITEM = Items.DIAMOND;
    private static final int SPARE_COUNT = 5;
    private static final Item CURSOR_ITEM = Items.GOLD_INGOT;
    private static final int CURSOR_COUNT = 2;
    private static final Item DOG_ITEM = Items.EMERALD;
    private static final int DOG_COUNT = 3;

    private final ServerLevel world;
    private final String platform;
    private final List<Visit> visits = new ArrayList<>();
    private Visit ways;
    private Visit closed;
    private Visit fullInventory;
    private Visit closedAgain;
    private Visit quit;
    private Visit kicked;
    private Visit ownerDies;
    private Visit ownerAndDogDie;
    private Visit deadAndClosedAgain;
    private Visit ownerChangesWorld;
    private Visit dogDies;
    private Visit dogChangesHands;
    private Visit dogUnloads;
    private Visit serverStops;

    BringItScreenChecks(ServerLevel world, String platform) {
        this.world = world;
        this.platform = platform;
    }

    /** Gives a tamed wolf this text as its saved profile. */
    abstract void giveProfile(Wolf dog, String profile);

    /** Saves this game time as the one of the dog's last Sonic Bark. */
    abstract void giveLastBark(Wolf dog, long gameTime);

    final void giveBringIt(Wolf dog) {
        giveProfile(dog, BRING_IT);
    }

    /**
     * Runs Doggo's own import on a tamed wolf whose save from the other platform has these texts and a dog tag. Without a
     * profile the save has one that can't be read.
     */
    abstract void importTaggedDog(Wolf dog, String profile, String originMoment, long lastBark) throws Exception;

    /** How many of an item the dog's saved slots hold. */
    abstract int stored(Wolf dog, Item item);

    /** What a login does on this platform before the player joins the world. */
    abstract void configure(Connection connection, CommonListenerCookie cookie);

    abstract void check(boolean passed, String property);

    /**
     * Whether the off-hand checks apply here. Paper's click goes through the game's menu and a cancelled click event,
     * which the playtest found right; this fixture has not read what Paper sends, so it does not assert it.
     */
    boolean checksOffHandResend() {
        return true;
    }

    /** The platform calls this from its own event for a dropped item, where other mods' code runs as well. */
    final void itemDropped(BlockPos at) {
        for (Visit visit : visits) {
            if (visit.closesLeft > 0 && visit.screenIsOpen() && at.closerThan(visit.place, FLOOR_RADIUS)) {
                visit.closesLeft--;
                visit.playerNow().closeContainer();
            }
        }
    }

    final void addTo(WaitingSteps steps) {
        steps.then(() -> true, this::prepare)
                .then(() -> visits.stream().allMatch(visit -> world.isPositionEntityTicking(visit.place)), this::run)
                .then(this::everyoneIsDone, this::settled)
                .then(this::lonelyDogIsAway, this::unloaded)
                .then(this::lonelyDogIsBack, this::reloaded);
    }

    private void prepare() {
        ways = visit();
        closed = visit();
        fullInventory = visit();
        closedAgain = visit();
        quit = visit();
        kicked = visit();
        ownerDies = visit();
        ownerAndDogDie = visit();
        deadAndClosedAgain = visit();
        ownerChangesWorld = visit();
        dogDies = visit();
        dogChangesHands = visit();
        serverStops = visit();
        dogUnloads = visitIn(LONELY_CHUNK);
    }

    private Visit visit() {
        return visitIn(FIRST_CHUNK + visits.size());
    }

    private Visit visitIn(int chunk) {
        var visit = new Visit(chunk);
        visits.add(visit);
        return visit;
    }

    private void run() throws IOException {
        boolean allOpen = true;
        for (Visit visit : visits) {
            visit.sneakAndUseDog();
            allOpen &= visit.screenIsOpen();
        }
        check(allOpen, platform + " sneak and use opens the hopper screen for the owner");
        if (!allOpen) {
            return;
        }
        waysIn();
        waysToClose();
    }

    private void waysIn() {
        var player = ways.player;
        spareSlotsRefuse("a left click", slot -> {
            ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, LEFT, ContainerInput.PICKUP);
        });
        spareSlotsRefuse("a right click", slot -> {
            ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, RIGHT, ContainerInput.PICKUP);
        });
        for (int button : new int[] {LEFT, RIGHT}) {
            String name = button == LEFT ? "left" : "right";
            spareSlotsRefuse("a " + name + " drag that stays on one slot", slot -> {
                ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
                ways.drag(button, slot);
            });
            spareSlotsRefuseTogether("a " + name + " drag over the three", () -> {
                ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
                ways.drag(button, 2, 3, 4);
            });
            spareSlotsRefuseTogether("a " + name + " drag over all five", () -> {
                ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
                ways.drag(button, 0, 1, 2, 3, 4);
            });
        }
        spareSlotsRefuse("a number key", slot -> {
            player.getInventory().setItem(0, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, 0, ContainerInput.SWAP);
        });
        spareSlotsRefuse("the off-hand key", slot -> {
            player.getInventory().setItem(OFF_HAND, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, OFF_HAND, ContainerInput.SWAP);
        });
        if (checksOffHandResend()) {
            offHandIsSentAgainAfterARefusedSwap();
            offHandIsLeftAloneAfterAnAllowedSwap();
        }
        spareSlotsRefuse("a double click that collects", slot -> {
            player.getInventory().setItem(0, new ItemStack(SPARE_ITEM, SPARE_COUNT - 1));
            ways.carry(new ItemStack(SPARE_ITEM));
            ways.click(slot, LEFT, ContainerInput.PICKUP);
            ways.click(slot, LEFT, ContainerInput.PICKUP_ALL);
        });
        spareSlotsRefuseTogether("a shift click in the inventory", () -> {
            player.getInventory().setItem(0, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(FIRST_HOTBAR_SLOT, LEFT, ContainerInput.QUICK_MOVE);
        });
        bundle();
        creative();

        dogSlots();
        ways.clear();
    }

    /**
     * The client swaps in advance and the server refuses, and the off hand is no slot of this menu, so the menu's own
     * resync leaves the client's off hand drawn empty. The server has to send the off hand again.
     */
    private void offHandIsSentAgainAfterARefusedSwap() {
        boolean sent = true;
        for (int slot = FIRST_SPARE; slot <= LAST_SPARE; slot++) {
            ways.clear();
            ways.player.getInventory().setItem(OFF_HAND, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.offHandPackets();
            ways.click(slot, OFF_HAND, ContainerInput.SWAP);
            var packets = ways.offHandPackets();
            sent &= !packets.isEmpty() && ItemStack.matches(packets.getLast(), new ItemStack(SPARE_ITEM, SPARE_COUNT));
        }
        check(sent, platform + " a refused off-hand key sends the player's off hand to the client again");
    }

    /** The client's own swap was right, so nothing is resent. */
    private void offHandIsLeftAloneAfterAnAllowedSwap() {
        boolean quiet = true;
        for (int slot = 0; slot < FIRST_SPARE; slot++) {
            ways.clear();
            ways.player.getInventory().setItem(OFF_HAND, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.offHandPackets();
            ways.click(slot, OFF_HAND, ContainerInput.SWAP);
            quiet &= ways.inSlot(slot) == SPARE_COUNT && ways.offHandPackets().isEmpty();
        }
        check(quiet, platform + " an allowed off-hand key sends no off hand to the client");
    }

    /** The same ways again on the dog's two slots: a click or drag that does nothing at all must not pass as a refusal. */
    private void dogSlots() {
        var player = ways.player;
        dogSlotsTake("a left click", SPARE_COUNT, slot -> {
            ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, LEFT, ContainerInput.PICKUP);
        });
        dogSlotsTake("a right click", 1, slot -> {
            ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, RIGHT, ContainerInput.PICKUP);
        });
        dogSlotsTake("a number key", SPARE_COUNT, slot -> {
            player.getInventory().setItem(0, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, 0, ContainerInput.SWAP);
        });
        dogSlotsTake("the off-hand key", SPARE_COUNT, slot -> {
            player.getInventory().setItem(OFF_HAND, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(slot, OFF_HAND, ContainerInput.SWAP);
        });
        dogSlotsTake("a right click with a filled bundle", SPARE_COUNT, slot -> {
            ways.carry(filledBundle());
            ways.click(slot, RIGHT, ContainerInput.PICKUP);
        });
        dragFillsBothDogSlots("left", LEFT, SPARE_COUNT / 2);
        dragFillsBothDogSlots("right", RIGHT, 1);
        player.setGameMode(GameType.CREATIVE);
        dragFillsBothDogSlots("creative middle-button", CREATIVE_DRAG, SPARE_ITEM.getDefaultMaxStackSize());
        player.setGameMode(GameType.SURVIVAL);

        ways.clear();
        ways.put(0, new ItemStack(SPARE_ITEM, SPARE_COUNT));
        ways.click(0, LEFT, ContainerInput.QUICK_MOVE);
        check(ways.inSlot(0) == 0 && player.getInventory().countItem(SPARE_ITEM) == SPARE_COUNT,
                platform + " a shift click takes an item out of the dog's slot");
    }

    private void dogSlotsTake(String way, int expected, IntConsumer act) {
        boolean taken = true;
        for (int slot = 0; slot < FIRST_SPARE; slot++) {
            ways.clear();
            act.accept(slot);
            taken &= ways.inSlot(slot) == expected;
        }
        check(taken, platform + " the dog's own slots take " + way);
    }

    private void dragFillsBothDogSlots(String name, int button, int expected) {
        ways.clear();
        ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
        ways.drag(button, 0, 1);
        int left = Math.max(0, SPARE_COUNT - 2 * expected);
        check(ways.inSlot(0) == expected && ways.inSlot(1) == expected
                        && ways.player.containerMenu.getCarried().getCount() == left,
                platform + " a " + name + " drag fills both of the dog's own slots from the cursor");
    }

    private static ItemStack filledBundle() {
        var contents = BundleContents.EMPTY.asMutable();
        contents.tryInsert(new ItemStack(SPARE_ITEM, SPARE_COUNT));
        var bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, contents.toImmutable());
        return bundle;
    }

    private void bundle() {
        boolean refused = true;
        for (int slot = FIRST_SPARE; slot <= LAST_SPARE; slot++) {
            ways.clear();
            ways.carry(filledBundle());
            ways.click(slot, RIGHT, ContainerInput.PICKUP);
            int kept = ways.player.containerMenu.getCarried().getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY)
                    .itemCopies().mapToInt(ItemStack::getCount).sum();
            refused &= ways.sparesAreEmpty() && kept == SPARE_COUNT;
        }
        check(refused, platform + " spare slots refuse a right click with a filled bundle");
    }

    private void creative() {
        ways.player.setGameMode(GameType.CREATIVE);
        boolean refused = true;
        for (int slot = FIRST_SPARE; slot <= LAST_SPARE; slot++) {
            ways.clear();
            ways.put(0, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.click(0, 2, ContainerInput.CLONE);
            int cloned = ways.player.containerMenu.getCarried().getCount();
            ways.click(slot, LEFT, ContainerInput.PICKUP);
            refused &= cloned == SPARE_ITEM.getDefaultMaxStackSize() && ways.sparesAreEmpty()
                    && ways.player.containerMenu.getCarried().getCount() == cloned && ways.inSlot(0) == SPARE_COUNT;
        }
        check(refused, platform + " spare slots refuse a creative clone");
        spareSlotsRefuseTogether("a creative middle-button drag", () -> {
            ways.carry(new ItemStack(SPARE_ITEM, SPARE_COUNT));
            ways.drag(CREATIVE_DRAG, 2, 3, 4);
        });
        ways.player.setGameMode(GameType.SURVIVAL);
    }

    private void spareSlotsRefuse(String way, IntConsumer act) {
        boolean refused = true;
        for (int slot = FIRST_SPARE; slot <= LAST_SPARE; slot++) {
            refused &= refuses(act, slot);
        }
        check(refused, platform + " spare slots refuse " + way);
    }

    private void spareSlotsRefuseTogether(String way, Runnable act) {
        check(refuses(ignored -> act.run(), FIRST_SPARE), platform + " spare slots refuse " + way);
    }

    private boolean refuses(IntConsumer act, int slot) {
        ways.clear();
        act.accept(slot);
        return ways.sparesAreEmpty() && ways.held(SPARE_ITEM) + ways.inSlot(0) + ways.inSlot(1) == SPARE_COUNT;
    }

    private void waysToClose() throws IOException {
        var server = world.getServer();
        visits.stream().filter(visit -> visit != ways).forEach(Visit::fillScreen);

        closed.closeScreen();
        fullInventory.fillInventory();
        fullInventory.closeScreen();
        closedAgain.fillInventory();
        closedAgain.closesLeft = CLOSES_DURING_DROPS;
        closedAgain.closeScreen();

        quit.connection.disconnect(Component.literal("quit"));
        quit.leave();
        kicked.player.connection.disconnect(Component.literal("kicked"));
        kicked.leave();
        check(server.getPlayerList().getPlayer(quit.player.getUUID()) == null
                && server.getPlayerList().getPlayer(kicked.player.getUUID()) == null, platform + " quit and kicked players left");

        ownerDies.killOwner();
        ownerDies.respawn();
        // One explosion can do this: the owner's screen then closes on a dead player, whose inventory respawning discards.
        ownerAndDogDie.killOwner();
        ownerAndDogDie.dog.kill(world);
        deadAndClosedAgain.closesLeft = CLOSES_DURING_DROPS;
        deadAndClosedAgain.killOwner();
        deadAndClosedAgain.dog.kill(world);
        dogDies.dog.kill(world);

        ownerChangesWorld.goToTheNether();
        check(ownerChangesWorld.playerNow().level().dimension() == Level.NETHER, platform + " the owner reached the Nether");
        dogUnloads.goFarAwayAndLetTheChunkUnload();

        dogChangesHands.dog.setOwnerReference(EntityReference.of(UUID.randomUUID()));
        dogChangesHands.click(0, LEFT, ContainerInput.QUICK_MOVE);
        ways.closeScreen();
        Files.writeString(openAtStop(), serverStops.player.getUUID() + "\n" + serverStops.dog.getUUID() + "\n" + serverStops.chunk);
    }

    /** Names the player, the dog and the chunk of the screen that is open when the first server run stops. */
    private Path openAtStop() {
        return world.getServer().getWorldPath(LevelResource.ROOT).resolve("bring-it-screen-open-at-stop");
    }

    private boolean everyoneIsDone() {
        return visits.stream().noneMatch(visit -> visit != serverStops && visit.screenIsOpen())
                && dogDies.dog.isRemoved() && ownerAndDogDie.dog.isRemoved() && deadAndClosedAgain.dog.isRemoved();
    }

    private void settled() {
        check(visits.stream().noneMatch(visit -> visit != serverStops && visit.screenIsOpen()),
                platform + " every screen that should close is closed");
        returned(closed, "closing the screen gives the items back", true);
        returned(fullInventory, "closing with a full inventory drops the items at the player's feet", false);
        returnedOnce(closedAgain, "a second close during the drop");
        neitherLostNorDoubled(quit, "quitting with the screen open");
        neitherLostNorDoubled(kicked, "a kick with the screen open");
        returned(ownerDies, "the owner dying with the screen open drops the items", false);
        returned(ownerAndDogDie, "owner and dog dying with the screen open drops the items", false);
        returnedOnce(deadAndClosedAgain, "a second close during a dead owner's drop");
        neitherLostNorDoubled(ownerChangesWorld, "changing world with the screen open");
        returned(dogDies, "the dog dying gives the items back", true);
        returned(dogChangesHands, "the dog changing hands gives the items back", true);
        returned(dogUnloads, "going out of the dog's reach gives the items back", true);
        visits.stream().filter(visit -> visit != serverStops && visit != dogUnloads).forEach(Visit::leave);
    }

    /**
     * The chunk took the dog away. Not found by its id is not enough: a chunk on its way out hides its dogs first, and
     * one that is forced again at that moment shows the same dog, which was never saved.
     */
    private boolean lonelyDogIsAway() {
        return dogUnloads.dog.isRemoved() && world.getEntity(dogUnloads.dog.getUUID()) == null;
    }

    /** A dog of this id is in the world and it is not the one we spawned, so it was read from a save. */
    private boolean lonelyDogIsBack() {
        var dog = world.getEntity(dogUnloads.dog.getUUID());
        return dog != null && dog != dogUnloads.dog;
    }

    private void unloaded() {
        check(lonelyDogIsAway(), platform + " the dog's chunk unloaded");
        world.setChunkForced(LONELY_CHUNK, 0, true);
    }

    private void reloaded() {
        check(world.getEntity(dogUnloads.dog.getUUID()) instanceof Wolf reloaded && reloaded != dogUnloads.dog
                        && stored(reloaded, DOG_ITEM) == DOG_COUNT
                        && stored(reloaded, SPARE_ITEM) == 0 && stored(reloaded, CURSOR_ITEM) == 0,
                platform + " the dog keeps its own items, and only those, through the unload");
        dogUnloads.leave();
    }

    /** For the platform's very last step, so that no other check stands between it and the stop. */
    final void lastBeforeTheStop() {
        check(serverStops.screenIsOpen(), platform + " one screen is still open when the server stops");
    }

    final void addAfterRestartTo(WaitingSteps steps) throws IOException {
        var ids = Files.readAllLines(openAtStop());
        var player = UUID.fromString(ids.get(0));
        var dog = UUID.fromString(ids.get(1));
        int chunk = Integer.parseInt(ids.get(2));
        world.setChunkForced(chunk, 0, true);
        steps.then(() -> world.getEntity(dog) != null, () -> check(
                world.getEntity(dog) instanceof Wolf wolf && stored(wolf, DOG_ITEM) == DOG_COUNT
                        && afterRestart(player, wolf, chunk, SPARE_ITEM) == SPARE_COUNT
                        && afterRestart(player, wolf, chunk, CURSOR_ITEM) == CURSOR_COUNT
                        && afterRestart(player, wolf, chunk, DOG_ITEM) == DOG_COUNT,
                platform + " a server stop with the screen open neither loses nor doubles an item"));
    }

    private int afterRestart(UUID player, Wolf dog, int chunk, Item item) {
        return saved(player, item) + stored(dog, item) + onTheGround(placeIn(chunk), item);
    }

    private void returned(Visit visit, String property, boolean toInventory) {
        int spares = toInventory ? visit.held(SPARE_ITEM) : visit.onTheGround(SPARE_ITEM);
        int cursor = toInventory ? visit.held(CURSOR_ITEM) : visit.onTheGround(CURSOR_ITEM);
        check(spares == SPARE_COUNT && cursor == CURSOR_COUNT && visit.countsAreRight(), platform + " " + property);
    }

    private void returnedOnce(Visit visit, String property) {
        check(visit.closesLeft < CLOSES_DURING_DROPS && visit.onTheGround(SPARE_ITEM) == SPARE_COUNT
                        && visit.onTheGround(CURSOR_ITEM) == CURSOR_COUNT && visit.countsAreRight(),
                platform + " " + property + " gives each item once");
    }

    private void neitherLostNorDoubled(Visit visit, String property) {
        check(visit.countsAreRight(), platform + " " + property + " neither loses nor doubles an item");
    }

    private static BlockPos placeIn(int chunk) {
        return new BlockPos(chunk * 16 + MIDDLE_OF_CHUNK, HEIGHT, MIDDLE_OF_CHUNK);
    }

    /** In every world: an owner who changes world arrives at the same coordinates. */
    private int onTheGround(BlockPos place, Item item) {
        var around = new AABB(place).inflate(FLOOR_RADIUS, 50, FLOOR_RADIUS);
        int count = 0;
        for (ServerLevel level : world.getServer().getAllLevels()) {
            count += level.getEntitiesOfClass(ItemEntity.class, around).stream()
                    .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        }
        return count;
    }

    /** In the file of a player who has left. */
    private int saved(UUID player, Item item) {
        var file = world.getServer().getPlayerList().loadPlayerData(new NameAndId(player, "")).orElseThrow();
        String id = item.builtInRegistryHolder().key().identifier().toString();
        int count = 0;
        for (var slot : file.getListOrEmpty("Inventory")) {
            var saved = slot.asCompound().orElseThrow();
            count += saved.getStringOr("id", "").equals(id) ? saved.getIntOr("count", 1) : 0;
        }
        return count;
    }

    /** One player with one dog, out of reach of the others. */
    private final class Visit {
        private final int chunk;
        private final BlockPos place;
        private final Connection connection = new Connection(PacketFlow.SERVERBOUND);
        private EmbeddedChannel channel;
        private final ServerPlayer player;
        private final Wolf dog;
        private boolean left;
        private int closesLeft;

        private Visit(int chunk) {
            this.chunk = chunk;
            place = placeIn(chunk);
            world.setChunkForced(chunk, 0, true);
            world.getChunk(chunk, 0);
            for (BlockPos floor : BlockPos.betweenClosed(place.offset(-FLOOR_RADIUS, -1, -FLOOR_RADIUS),
                    place.offset(FLOOR_RADIUS, -1, FLOOR_RADIUS))) {
                world.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
            }
            player = join("bring_it_" + chunk);
            dog = spawnDog();
        }

        private ServerPlayer join(String name) {
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
            var joining = new ServerPlayer(world.getServer(), world, cookie.gameProfile(), cookie.clientInformation());
            joining.snapTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, 0, 0);
            channel = new EmbeddedChannel(connection);
            configure(connection, cookie);
            world.getServer().getPlayerList().placeNewPlayer(connection, joining, cookie);
            joining.setGameMode(GameType.SURVIVAL);
            return joining;
        }

        private Wolf spawnDog() {
            var wolf = new Wolf(EntityTypes.WOLF, world);
            wolf.setNoAi(true);
            wolf.setNoGravity(true);
            wolf.setPersistenceRequired();
            wolf.setTame(true, false);
            wolf.setOwner(player);
            wolf.setPos(place.getX() + 1.5, place.getY(), place.getZ() + 0.5);
            giveBringIt(wolf);
            if (!world.addFreshEntity(wolf)) {
                throw new IllegalStateException("Fixture dog failed to spawn");
            }
            return wolf;
        }

        private void sneakAndUseDog() {
            player.getInventory().clearContent();
            player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
            player.connection.handleInteract(
                    new ServerboundInteractPacket(dog.getId(), InteractionHand.MAIN_HAND, dog.position(), true));
        }

        private boolean screenIsOpen() {
            var now = playerNow();
            return now.containerMenu != now.inventoryMenu && now.containerMenu.getType() == MenuType.HOPPER;
        }

        /** What the server sent for the off hand since the last call, in order, bundles opened. */
        private List<ItemStack> offHandPackets() {
            var contents = new ArrayList<ItemStack>();
            for (Object sent; (sent = channel.readOutbound()) != null; ) {
                if (sent instanceof ClientboundBundlePacket bundle) {
                    bundle.subPackets().forEach(packet -> addOffHand(packet, contents));
                } else {
                    addOffHand(sent, contents);
                }
            }
            return contents;
        }

        private static void addOffHand(Object packet, List<ItemStack> contents) {
            if (packet instanceof ClientboundSetPlayerInventoryPacket update && update.slot() == OFF_HAND) {
                contents.add(update.contents());
            }
        }

        private void click(int slot, int button, ContainerInput input) {
            var menu = player.containerMenu;
            player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(),
                    (short) slot, (byte) button, input, new Int2ObjectOpenHashMap<>(), HashedStack.EMPTY));
        }

        private void drag(int type, int... slots) {
            click(BESIDE_THE_SLOTS, AbstractContainerMenu.getQuickcraftMask(0, type), ContainerInput.QUICK_CRAFT);
            for (int slot : slots) {
                click(slot, AbstractContainerMenu.getQuickcraftMask(1, type), ContainerInput.QUICK_CRAFT);
            }
            click(BESIDE_THE_SLOTS, AbstractContainerMenu.getQuickcraftMask(2, type), ContainerInput.QUICK_CRAFT);
        }

        private void closeScreen() {
            player.connection.handleContainerClose(new ServerboundContainerClosePacket(player.containerMenu.containerId));
        }

        private void killOwner() {
            player.setHealth(0);
            player.die(world.damageSources().genericKill());
        }

        private void respawn() {
            player.connection.handleClientCommand(
                    new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }

        private void goToTheNether() {
            var nether = world.getServer().getLevel(Level.NETHER);
            player.teleport(new TeleportTransition(nether, Vec3.atCenterOf(place), Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
        }

        /** The way a chunk unloads around a dog with an open screen: its owner is suddenly somewhere else. */
        private void goFarAwayAndLetTheChunkUnload() {
            player.snapTo(place.getX() + FAR_AWAY, place.getY(), place.getZ(), 0, 0);
            world.getChunkSource().move(player);
            world.setChunkForced(chunk, 0, false);
        }

        /** NeoForge gives a respawned player a new object. */
        private ServerPlayer playerNow() {
            var online = world.getServer().getPlayerList().getPlayer(player.getUUID());
            return online == null ? player : online;
        }

        private void leave() {
            if (left) {
                return;
            }
            left = true;
            if (world.getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
                connection.disconnect(Component.literal("done"));
                connection.handleDisconnection();
            }
        }

        private void clear() {
            player.getInventory().clearContent();
            carry(ItemStack.EMPTY);
            for (int slot = 0; slot < SCREEN_SLOTS; slot++) {
                put(slot, ItemStack.EMPTY);
            }
        }

        private void carry(ItemStack item) {
            player.containerMenu.setCarried(item);
        }

        /** Past every rule, as another mod could do it. */
        private void put(int slot, ItemStack item) {
            player.containerMenu.getSlot(slot).set(item);
        }

        private void fillScreen() {
            put(0, new ItemStack(DOG_ITEM, DOG_COUNT));
            put(FIRST_SPARE + 1, new ItemStack(SPARE_ITEM, SPARE_COUNT));
            carry(new ItemStack(CURSOR_ITEM, CURSOR_COUNT));
        }

        private void fillInventory() {
            for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
        }

        private int inSlot(int slot) {
            return player.containerMenu.getSlot(slot).getItem().getCount();
        }

        private boolean sparesAreEmpty() {
            for (int slot = FIRST_SPARE; slot <= LAST_SPARE; slot++) {
                if (inSlot(slot) != 0) {
                    return false;
                }
            }
            return true;
        }

        /** In the inventory, or in the saved file once the player has left, and on the cursor. */
        private int held(Item item) {
            var now = playerNow();
            var carried = now.containerMenu.getCarried();
            return (left ? saved(now.getUUID(), item) : now.getInventory().countItem(item))
                    + (carried.is(item) ? carried.getCount() : 0);
        }

        private int stored(Item item) {
            return BringItScreenChecks.this.stored(dog, item);
        }

        private int onTheGround(Item item) {
            return BringItScreenChecks.this.onTheGround(place, item);
        }

        /** Each item once, and the dog's own with the dog, or on the ground once it is dead. */
        private boolean countsAreRight() {
            return everywhere(SPARE_ITEM) == SPARE_COUNT && everywhere(CURSOR_ITEM) == CURSOR_COUNT
                    && everywhere(DOG_ITEM) == DOG_COUNT
                    && (dog.isDeadOrDying() ? onTheGround(DOG_ITEM) : stored(DOG_ITEM)) == DOG_COUNT;
        }

        private int everywhere(Item item) {
            return held(item) + stored(item) + onTheGround(item);
        }
    }
}
