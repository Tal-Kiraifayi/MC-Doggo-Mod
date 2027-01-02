package doggofixture;

import dev.dogbreeds.transfer.NativeDogTransfer;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerConfigurationPacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

@Mod("bring_it_fixture")
public final class BringItNeoForgeFixture {
    private static final byte[] BAD = {1, 0, 0, 0, 2, 42};
    private static final String BRING_IT = "1|border_collie|COMPANION|border_collie|border_collie";
    private ServerLevel world;
    private Supplier<AttachmentType<List<ItemStack>>> storage;
    private Supplier<AttachmentType<String>> savedProfile;
    private final WaitingSteps steps = new WaitingSteps();
    private BringItScreenChecks screen;
    private DogTagChecks dogTag;
    private PerkChecks perks;
    private PerkStage stage;
    private Supplier<AttachmentType<Long>> lastBark;
    private Object listener;
    private Constructor<?> container;
    private Method guardedOpen;
    private Method restore;
    private Wolf openDeath;
    private Wolf closeDeath;
    private Wolf intercepted;
    private Wolf cancelled;
    private Wolf broken;
    private UUID unloaded;
    private UUID restart;
    private int failures;
    private Path phase;

    public BringItNeoForgeFixture() {
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::closeAgain);
        NeoForge.EVENT_BUS.addListener(this::protectDog);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, this::cancelDamageEarly);
        NeoForge.EVENT_BUS.addListener(this::changeDamage);
        NeoForge.EVENT_BUS.addListener(this::refuseTarget);
        NeoForge.EVENT_BUS.addListener(this::cancelPush);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::eraseDrops);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::cancelDeath);
    }

    @SuppressWarnings("unchecked")
    private void started(ServerStartedEvent event) {
        try {
            world = event.getServer().overworld();
            phase = event.getServer().getWorldPath(LevelResource.ROOT).resolve("bring-it-fixture-phase");
            world.getGameRules().set(GameRules.MOB_DROPS, false, world.getServer());
            var mod = Class.forName("dev.dogbreeds.neoforge.DoggoMod");
            var field = mod.getDeclaredField("DOG_INVENTORY");
            field.setAccessible(true);
            storage = (Supplier<AttachmentType<List<ItemStack>>>) field.get(null);
            var profileField = mod.getDeclaredField("PROFILE");
            profileField.setAccessible(true);
            savedProfile = (Supplier<AttachmentType<String>>) profileField.get(null);
            var barkField = mod.getDeclaredField("SONIC_BARK_LAST");
            barkField.setAccessible(true);
            lastBark = (Supplier<AttachmentType<Long>>) barkField.get(null);
            restore = mod.getMethod("recoverPaperData", Wolf.class, CompoundTag.class);
            var type = Class.forName("dev.dogbreeds.neoforge.NeoForgeDogInventory");
            var constructor = type.getDeclaredConstructor(Supplier.class, Function.class);
            constructor.setAccessible(true);
            Function<Wolf, String> profile = wolf -> BRING_IT;
            listener = constructor.newInstance(storage, profile);
            container = Class.forName(type.getName() + "$DogContainer").getDeclaredConstructor(type, Wolf.class);
            container.setAccessible(true);
            try {
                guardedOpen = type.getDeclaredMethod("prepareMenu", Wolf.class);
                guardedOpen.setAccessible(true);
            } catch (NoSuchMethodException ignored) {
                // The original implementation constructs a container without checking the backup.
            }
            screen = new ScreenChecks(world);
            dogTag = new DogTagChecks(world, "NeoForge", screen);
            perks = new PerkChecks(world, "NeoForge", screen);
            stage = new PerkStage(world, "NeoForge", screen);
            var lookPerks = new LookPerkChecks(stage);
            if (Files.exists(phase)) {
                restart = UUID.fromString(Files.readString(phase));
                force(18, true);
                steps.then(() -> world.getEntity(restart) != null, this::restarted);
                screen.addAfterRestartTo(steps);
                dogTag.addAfterRestartTo(steps);
                lookPerks.addAfterRestartTo(steps);
            } else {
                steps.then(() -> true, this::seed)
                        .then(() -> world.getEntity(unloaded) == null, this::unloaded)
                        .then(() -> world.getEntity(unloaded) != null && theDeadAreGone(), this::settled);
                new ChunkReloadChecks(world, "NeoForge", screen).addTo(steps);
                screen.addTo(steps);
                dogTag.addTo(steps);
                perks.addTo(steps);
                new BedGuardChecks(stage).addTo(steps);
                lookPerks.addTo(steps);
                new WaterDogChecks(stage).addTo(steps);
                new DogSizeChecks(stage).addTo(steps);
                new QuirkChecks(stage, screen).addTo(steps);
                steps.then(() -> true, screen::lastBeforeTheStop);
            }
            steps.then(() -> true, this::finish);
        } catch (Exception failure) {
            check(false, "fixture initialization " + failure);
            finish();
        }
    }

    private void tick(ServerTickEvent.Post event) {
        try {
            steps.tick();
        } catch (Exception failure) {
            check(false, "fixture " + failure);
            finish();
        }
    }

    private void restarted() {
        check(world.getEntity(restart) instanceof Wolf wolf && stored(wolf, item("restart", 11)),
                "NeoForge restart with menu open at stop");
    }

    private void unloaded() {
        check(world.getEntity(unloaded) == null, "NeoForge chunk unloaded");
        force(64, true);
    }

    private boolean theDeadAreGone() {
        return Stream.of(openDeath, closeDeath, intercepted, broken).allMatch(Wolf::isRemoved);
    }

    private void settled() throws IOException {
        check(world.getEntity(unloaded) instanceof Wolf wolf && stored(wolf, item("unload after", 10)),
                "NeoForge chunk unload with menu open");
        drops(openDeath, item("open death", 5), "NeoForge death with menu open and mob drops off");
        drops(closeDeath, item("same tick close", 6), "NeoForge close and death in one tick");
        drops(intercepted, item("cleared list", 8), "NeoForge later listener clears drop list");
        check(cancelled.isAlive() && stored(cancelled, item("cancelled", 9)) && dropsNear(cancelled).isEmpty(),
                "NeoForge cancelled death keeps items");
        try (var files = Files.walk(world.getServer().getWorldPath(LevelResource.ROOT))) {
            var archive = files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().contains(broken.getUUID().toString()))
                    .findFirst();
            byte[] bytes = archive.isEmpty() ? null : NbtIo.readCompressed(archive.orElseThrow(),
                    NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("BukkitValues")
                    .getByteArray("mcdoggomod:bring_it").orElse(null);
            check(java.util.Arrays.equals(bytes, BAD), "NeoForge unreadable Paper bytes survive death");
        }
    }

    private void seed() throws Exception {
        openDeath = spawn(160);
        active(openDeath).setItem(0, item("open death", 5));
        openDeath.kill(world);

        closeDeath = spawn(176);
        var closed = active(closeDeath);
        closed.setItem(0, item("same tick close", 6));
        // The container's own part of a close leaves these slots in place. BringItScreenChecks closes a real screen.
        closed.stopOpen(null);
        closeDeath.kill(world);

        intercepted = spawn(208);
        active(intercepted).setItem(0, item("cleared list", 8));
        intercepted.kill(world);

        cancelled = spawn(224);
        active(cancelled).setItem(0, item("cancelled", 9));
        cancelled.hurtServer(world, world.damageSources().generic(), 80);

        broken = spawn(240);
        var paper = new CompoundTag();
        paper.putString("mcdoggomod:profile", BRING_IT);
        paper.putByteArray("mcdoggomod:bring_it", BAD);
        restore.invoke(null, broken, paper);
        var menu = active(broken);
        check(menu == null && !broken.hasData(storage), "NeoForge unreadable Paper items never open as empty");
        var transferSnapshot = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, world.registryAccess());
        broken.saveWithoutId(transferSnapshot);
        var exported = NativeDogTransfer.fromNeoForge(transferSnapshot.buildResult(), 5000);
        check(exported != null && java.util.Arrays.equals(exported.paperInventory(), BAD),
                "NeoForge exports untouched raw Paper items back to Paper");
        broken.kill(world);

        Wolf wolf = spawn(1024);
        active(wolf).setItem(0, item("unload after", 10));
        unloaded = wolf.getUUID();
        force(64, false);

        Wolf saved = spawn(288);
        active(saved).setItem(0, item("restart", 11));
        Files.writeString(phase, saved.getUUID().toString());
    }

    private Wolf spawn(int x) {
        force(x >> 4, true);
        world.getChunk(x >> 4, 0);
        if (x <= 240) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    world.setBlockAndUpdate(new BlockPos(x + dx, BringItScreenChecks.HEIGHT - 1, dz), Blocks.STONE.defaultBlockState());
                }
            }
        }
        var wolf = new Wolf(EntityTypes.WOLF, world);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setTame(true, false);
        wolf.setPersistenceRequired();
        wolf.setPos(x + 0.5, BringItScreenChecks.HEIGHT, 0.5);
        if (!world.addFreshEntity(wolf)) {
            throw new IllegalStateException("Fixture wolf failed to spawn");
        }
        if (x != 240) {
            wolf.setData(storage, List.of(ItemStack.EMPTY, secondSlot()));
        }
        return wolf;
    }

    private void force(int x, boolean value) {
        world.setChunkForced(x, 0, value);
    }

    private SimpleContainer active(Wolf wolf) throws Exception {
        return (SimpleContainer) (guardedOpen == null ? container.newInstance(listener, wolf)
                : guardedOpen.invoke(listener, wolf));
    }

    private void closeAgain(ItemTossEvent event) {
        screen.itemDropped(event.getEntity().blockPosition());
    }

    private void protectDog(PlayerInteractEvent.EntityInteract event) {
        if (dogTag != null && dogTag.isProtected(event.getTarget().getUUID())) {
            event.setCanceled(true);
        }
    }

    private void cancelDamageEarly(LivingIncomingDamageEvent event) {
        if (perks != null && perks.isProtectedEarly(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    /** At the normal order, as most mods listen. */
    private void changeDamage(LivingIncomingDamageEvent event) {
        UUID hurt = event.getEntity().getUUID();
        if (perks != null && perks.isProtected(hurt)) {
            event.setCanceled(true);
        } else if (perks != null && perks.isHurtMore(hurt)) {
            event.setAmount(event.getAmount() + PerkChecks.ADDED_BY_ANOTHER);
        }
    }

    private void refuseTarget(LivingChangeTargetEvent event) {
        var target = event.getNewAboutToBeSetTarget();
        if (stage != null && (target == null ? stage.keepsOnTarget(event.getEntity().getUUID())
                : stage.isLeftAlone(target.getUUID()))) {
            event.setCanceled(true);
        }
    }

    private void cancelPush(LivingKnockBackEvent event) {
        if (stage != null && stage.isLeftAlone(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }

    private void eraseDrops(LivingDropsEvent event) {
        if (event.getEntity() == intercepted) {
            event.getDrops().clear();
            event.setCanceled(true);
        }
    }

    private void cancelDeath(LivingDeathEvent event) {
        if (event.getEntity() == cancelled || dogTag != null && dogTag.isSaved(event.getEntity().getUUID())) {
            event.getEntity().setHealth(4);
            event.setCanceled(true);
        }
    }

    private static ItemStack item(String name, int count) {
        var item = new ItemStack(Items.DIAMOND, count);
        item.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return item;
    }

    private static ItemStack secondSlot() {
        var item = new ItemStack(Items.EMERALD, 13);
        item.set(DataComponents.CUSTOM_NAME, Component.literal("second slot"));
        return item;
    }

    private boolean stored(Wolf wolf, ItemStack expected) {
        return wolf.hasData(storage) && exact(wolf.getData(storage).getFirst(), expected)
                && exact(wolf.getData(storage).getLast(), secondSlot());
    }

    private void drops(Wolf wolf, ItemStack expected, String property) {
        var found = dropsNear(wolf);
        check(found.size() == 2 && found.stream().anyMatch(item -> exact(item, expected))
                && found.stream().anyMatch(item -> exact(item, secondSlot())), property);
    }

    private List<ItemStack> dropsNear(Wolf wolf) {
        return world.getEntitiesOfClass(ItemEntity.class, wolf.getBoundingBox().inflate(6, 50, 6))
                .stream().map(ItemEntity::getItem).toList();
    }

    private static boolean exact(ItemStack actual, ItemStack expected) {
        return actual.getCount() == expected.getCount() && ItemStack.isSameItemSameComponents(actual, expected);
    }

    private void check(boolean passed, String property) {
        System.out.println("FIXTURE " + (passed ? "PASS " : "FAIL ") + property);
        if (!passed) {
            failures++;
        }
    }

    private final class ScreenChecks extends BringItScreenChecks {
        private ScreenChecks(ServerLevel world) {
            super(world, "NeoForge");
        }

        @Override
        void giveProfile(Wolf dog, String profile) {
            dog.setData(savedProfile, profile);
        }

        @Override
        void giveLastBark(Wolf dog, long gameTime) {
            dog.setData(lastBark, gameTime);
        }

        @Override
        void importTaggedDog(Wolf dog, String profile, String originMoment, long bark) throws Exception {
            var paper = new CompoundTag();
            if (profile == null) {
                paper.putInt("mcdoggomod:profile", 42);
            } else {
                paper.putString("mcdoggomod:profile", profile);
            }
            paper.putString("mcdoggomod:origin_moment", originMoment);
            paper.putBoolean("mcdoggomod:dog_tag", true);
            paper.putLong("mcdoggomod:sonic_bark_last", bark);
            restore.invoke(null, dog, paper);
        }

        @Override
        int stored(Wolf dog, Item item) {
            return dog.hasData(storage) ? dog.getData(storage).stream().filter(stack -> stack.is(item))
                    .mapToInt(ItemStack::getCount).sum() : 0;
        }

        /** A client without NeoForge, which the server allows: this is what its login calls for one (DOG-D-6). */
        @Override
        void configure(Connection connection, CommonListenerCookie cookie) {
            var login = new ServerConfigurationPacketListenerImpl(world.getServer(), connection, cookie);
            if (!NetworkRegistry.initializeOtherConnection(login)) {
                throw new IllegalStateException("The server refuses a client without NeoForge");
            }
        }

        @Override
        void check(boolean passed, String property) {
            BringItNeoForgeFixture.this.check(passed, property);
        }
    }

    private void finish() {
        if (world != null) {
            world.getServer().halt(false);
        }
        System.out.println("FIXTURE END " + failures);
    }
}
