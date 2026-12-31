package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogTagFacts;
import dev.dogbreeds.core.DogTagLineTimer;
import dev.dogbreeds.core.DogTagText;
import dev.dogbreeds.core.DogTagUse;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The dog tag on NeoForge: docs/design/dog-tag-item.md. The rules and the texts are in the core. */
final class NeoForgeDogTag {
    /** data/mc_doggo_mod/recipe/dog_tag.json makes the same item as {@link #newDogTag}. */
    private static final ResourceKey<Recipe<?>> RECIPE = ResourceKey.create(Registries.RECIPE,
            Identifier.fromNamespaceAndPath(DoggoMod.MOD_ID, "dog_tag"));
    /** Where Paper keeps the data of plugins on an item. */
    private static final String PAPER_ITEM_DATA = "PublicBukkitValues";

    private final Supplier<AttachmentType<Boolean>> worn;
    private final Function<Wolf, String> savedProfile;
    private final Function<Wolf, String> savedOriginMoment;
    private final DogTagLineTimer lines = new DogTagLineTimer();

    NeoForgeDogTag(Supplier<AttachmentType<Boolean>> worn, Function<Wolf, String> savedProfile,
                   Function<Wolf, String> savedOriginMoment) {
        this.worn = worn;
        this.savedProfile = savedProfile;
        this.savedOriginMoment = savedOriginMoment;
    }

    /** A recovery compass does nothing when used, and no recipe takes it. PaperDogTag makes the same item. */
    private static ItemStack newDogTag() {
        var marker = new CompoundTag();
        marker.putBoolean(NativeDogTransfer.PAPER_DOG_TAG, true);
        var data = new CompoundTag();
        data.put(PAPER_ITEM_DATA, marker);
        var tag = new ItemStack(Items.RECOVERY_COMPASS);
        tag.set(DataComponents.ITEM_NAME, Component.literal(DogTagText.ITEM_NAME));
        tag.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(DogTagText.ITEM_HINT))));
        tag.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("name_tag"));
        tag.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return tag;
    }

    /** The text of the dog as it was, in gray. It has no marker, so it is no dog tag to put on. */
    private static ItemStack newMemorial(List<String> text) {
        var memorial = new ItemStack(Items.RECOVERY_COMPASS);
        memorial.set(DataComponents.ITEM_NAME, gray(DogTagText.MEMORIAL_NAME));
        memorial.set(DataComponents.LORE, new ItemLore(text.stream().map(NeoForgeDogTag::gray).toList()));
        memorial.set(DataComponents.ITEM_MODEL, Identifier.withDefaultNamespace("iron_nugget"));
        // The game's anvil renames only what has this component.
        memorial.remove(DataComponents.ENCHANTMENTS);
        return memorial;
    }

    private static Component gray(String text) {
        return Component.literal(text).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
    }

    private static DogTagUse.Held kindOf(ItemStack item) {
        if (item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getCompoundOrEmpty(PAPER_ITEM_DATA).contains(NativeDogTransfer.PAPER_DOG_TAG)) {
            return DogTagUse.Held.DOG_TAG;
        }
        return item.canPerformAction(ItemAbilities.SHEARS_REMOVE_ARMOR) ? DogTagUse.Held.SHEARS : DogTagUse.Held.OTHER;
    }

    void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.awardRecipesByKey(List.of(RECIPE));
        }
    }

    void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        lines.forget(event.getEntity().getUUID());
    }

    void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Wolf wolf) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DogTagUse use = DogTagUse.decide(kindOf(event.getItemStack()), player.isShiftKeyDown(), rulesView(wolf),
                player.getUUID());
        if (use == DogTagUse.LEAVE_TO_GAME) {
            return;
        }

        event.setCanceled(true);
        boolean done = switch (use) {
            case PUT_ON -> putOn(player, wolf, event.getItemStack());
            case TAKE_OFF -> takeOff(player, wolf, event.getItemStack(), event.getHand());
            default -> refuse(player, use);
        };
        event.setCancellationResult(done ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL);
    }

    private boolean putOn(ServerPlayer player, Wolf wolf, ItemStack dogTag) {
        wolf.setData(worn, true);
        dogTag.consume(1, player);
        showLine(player, wolf);
        return true;
    }

    /** As the game's own shears do with a saddle. The dog keeps its tag when the world refuses the drop. */
    private boolean takeOff(ServerPlayer player, Wolf wolf, ItemStack shears, InteractionHand hand) {
        if (!wolf.level().addFreshEntity(dropAt(wolf, newDogTag()))) {
            return false;
        }
        wolf.removeData(worn);
        DoggoMod.removeDogTagFromBackup(wolf);
        shears.hurtAndBreak(1, player, hand);
        wolf.gameEvent(GameEvent.SHEAR, player);
        wolf.playSound(SoundEvents.SHEARS_SNIP);
        return true;
    }

    private boolean refuse(ServerPlayer player, DogTagUse reason) {
        sendMessage(player, DogTagText.refusal(reason));
        return false;
    }

    private static ItemEntity dropAt(Wolf wolf, ItemStack item) {
        var drop = new ItemEntity(wolf.level(), wolf.getX(), wolf.getY(), wolf.getZ(), item);
        drop.setDefaultPickUpDelay();
        return drop;
    }

    /** The client sends this key with empty hands as well, where the game has nothing to swap. */
    void onSwapHands(LivingSwapItemsEvent.Hands event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        boolean handsAreEmpty = event.getItemSwappedToMainHand().isEmpty() && event.getItemSwappedToOffHand().isEmpty();
        if (DogTagUse.swapOpensWindow(player.isShiftKeyDown(), handsAreEmpty)) {
            taggedDogInView(player).ifPresent(wolf -> player.openDialog(Holder.direct(window(wolf))));
        }
    }

    private Dialog window(Wolf wolf) {
        var body = DogTagText.fields(factsOf(wolf)).stream()
                .<DialogBody>map(line -> new PlainMessage(Component.literal(line), DogTagText.WINDOW_WIDTH)).toList();
        return new NoticeDialog(new CommonDialogData(Component.literal(DogTagText.ITEM_NAME), Optional.empty(), true, true,
                DialogAction.CLOSE, body, List.of()), NoticeDialog.DEFAULT_ACTION);
    }

    private DogTagUse.Dog rulesView(Wolf wolf) {
        return wolf.isAlive() && wolf.isTame()
                ? new DogTagUse.Dog(ownerOf(wolf), savedProfile.apply(wolf), wearsTag(wolf),
                        hasLeadOrArmor(wolf)) : null;
    }

    private static boolean hasLeadOrArmor(Wolf wolf) {
        return wolf.isLeashed() || !Leashable.leashableLeashedTo(wolf).isEmpty() || !wolf.getBodyArmorItem().isEmpty();
    }

    private static UUID ownerOf(Wolf wolf) {
        var owner = wolf.getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }

    private boolean wearsTag(Wolf wolf) {
        return wolf.hasData(worn) && wolf.getData(worn);
    }

    /** The game asks for the drops only after a death that is not cancelled, with mob loot on or off. */
    void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Wolf wolf && wearsTag(wolf)) {
            var text = DogTagText.memorial(factsOf(wolf), DoggoMod.momentOf(wolf));
            event.getDrops().add(dropAt(wolf, newMemorial(text)));
        }
    }

    /** Sends a Doggo message above the hotbar, and keeps the line of a dog tag from covering it. */
    void sendMessage(ServerPlayer player, String message) {
        player.sendOverlayMessage(Component.literal(message));
        lines.messageSent(player.getUUID(), tickOf(player));
    }

    void afterTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % DogTagLineTimer.LOOK_INTERVAL_TICKS != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            taggedDogInView(player).ifPresent(wolf -> showLine(player, wolf));
        }
    }

    private Optional<Wolf> taggedDogInView(ServerPlayer player) {
        if (!chunksInViewAreLoaded(player)) {
            return Optional.empty();
        }
        var hit = ProjectileUtil.getHitResultOnViewVector(player, Wolf.class::isInstance,
                DogTagLineTimer.LOOK_DISTANCE_BLOCKS);
        return hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Wolf wolf && wearsTag(wolf)
                ? Optional.of(wolf) : Optional.empty();
    }

    /** The game's ray would wait for a missing chunk, for example right after a teleport. Paper's ray stops there. */
    private static boolean chunksInViewAreLoaded(ServerPlayer player) {
        var eyes = player.getEyePosition();
        var view = new AABB(eyes, eyes.add(player.getViewVector(0).scale(DogTagLineTimer.LOOK_DISTANCE_BLOCKS))).inflate(1);
        var chunks = player.level().getChunkSource();
        return ChunkPos.rangeClosed(ChunkPos.containing(BlockPos.containing(view.getMinPosition())),
                        ChunkPos.containing(BlockPos.containing(view.getMaxPosition())))
                .allMatch(chunk -> chunks.getChunkNow(chunk.x(), chunk.z()) != null);
    }

    private void showLine(ServerPlayer player, Wolf wolf) {
        if (lines.isDue(player.getUUID(), wolf.getUUID(), tickOf(player))) {
            player.sendOverlayMessage(Component.literal(DogTagText.shortLine(factsOf(wolf))));
        }
    }

    private DogTagFacts factsOf(Wolf wolf) {
        return new DogTagFacts(nameOf(wolf), ownerNameOf(wolf, wolf.level().getServer()), savedProfile.apply(wolf),
                savedOriginMoment.apply(wolf));
    }

    private static int tickOf(ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    private static String nameOf(Wolf wolf) {
        var name = wolf.getCustomName();
        return name == null ? null : name.getString();
    }

    /** From memory only: neither a file nor the network is read on the server thread. */
    private static String ownerNameOf(Wolf wolf, MinecraftServer server) {
        UUID owner = ownerOf(wolf);
        if (owner == null) {
            return null;
        }
        var online = server.getPlayerList().getPlayer(owner);
        return online != null ? online.getGameProfile().name()
                : server.services().nameToIdCache().get(owner).map(NameAndId::name).orElse(null);
    }
}
