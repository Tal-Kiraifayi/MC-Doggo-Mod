package dev.dogbreeds.neoforge;

import dev.dogbreeds.core.DogTagLineTimer;
import dev.dogbreeds.core.DogTagText;
import dev.dogbreeds.core.DogTagUse;
import dev.dogbreeds.transfer.NativeDogTransfer;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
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
    private final DogTagLineTimer lines = new DogTagLineTimer();

    NeoForgeDogTag(Supplier<AttachmentType<Boolean>> worn, Function<Wolf, String> savedProfile) {
        this.worn = worn;
        this.savedProfile = savedProfile;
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

    private static boolean isDogTag(ItemStack item) {
        return item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getCompoundOrEmpty(PAPER_ITEM_DATA).contains(NativeDogTransfer.PAPER_DOG_TAG);
    }

    void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            lines.forget(player.getUUID());
            player.awardRecipesByKey(List.of(RECIPE));
        }
    }

    void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Wolf wolf) || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DogTagUse use = DogTagUse.decide(isDogTag(event.getItemStack()), rulesView(wolf), player.getUUID());
        if (use == DogTagUse.LEAVE_TO_GAME) {
            return;
        }

        event.setCanceled(true);
        if (use != DogTagUse.PUT_ON) {
            event.setCancellationResult(InteractionResult.FAIL);
            sendMessage(player, DogTagText.refusal(use));
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS_SERVER);
        wolf.setData(worn, true);
        event.getItemStack().consume(1, player);
        showLine(player, wolf);
    }

    private DogTagUse.Dog rulesView(Wolf wolf) {
        return wolf.isAlive() && wolf.isTame()
                ? new DogTagUse.Dog(ownerOf(wolf), savedProfile.apply(wolf), wearsTag(wolf)) : null;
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
            var drop = new ItemEntity(wolf.level(), wolf.getX(), wolf.getY(), wolf.getZ(), newDogTag());
            drop.setDefaultPickUpDelay();
            event.getDrops().add(drop);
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
            var hit = ProjectileUtil.getHitResultOnViewVector(player, Wolf.class::isInstance,
                    DogTagLineTimer.LOOK_DISTANCE_BLOCKS);
            if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof Wolf wolf && wearsTag(wolf)) {
                showLine(player, wolf);
            }
        }
    }

    private void showLine(ServerPlayer player, Wolf wolf) {
        lines.next(player.getUUID(), wolf.getUUID(), tickOf(player))
                .map(line -> DogTagText.line(line, nameOf(wolf), ownerNameOf(wolf, player.level().getServer()),
                        savedProfile.apply(wolf)))
                .ifPresent(text -> player.sendOverlayMessage(Component.literal(text)));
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
