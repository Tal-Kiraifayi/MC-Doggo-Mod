package doggofixture;

import dev.dogbreeds.transfer.NativeDogTransfer;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Drives DoggoMod's own failed-import code (issue #46): the public recoverPaperData, with a saved Paper
 * record whose profile is not a string (NativeDogTransfer.fromPaper reports "Missing Paper profile string").
 *
 * <p>Two boots. Boot 1 seeds a tamed wolf without a profile and recovers. Boot 2 reloads it from disk.
 * Expected values come from the contract in DoggoMod and the issue: the dog gets no new profile, the
 * original Paper record is kept in the paper_transfer_backup attachment, and every load warns.
 *
 * <p>To see this fail on purpose, delete this line in DoggoMod.recoverPaperData, then restore it:
 * {@code wolf.setData(UNREADABLE_PAPER_DATA, backup);}
 * The run script also fails if the "Doggo transfer" warning is missing from either boot's log.
 */
@Mod("import_recovery_fixture")
public final class ImportRecoveryNeoForgeFixture {
    /** A made-up owner. A tame state is saved only through its owner, so a tame wolf needs one to stay tame. */
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-00000000d058");
    private static final int WOLF_X = 416;
    private static final int CHECK_TICK = 40;
    private ServerLevel world;
    private Supplier<AttachmentType<String>> profile;
    private Method recover;
    private Method backupOf;
    private CompoundTag paper;
    private Wolf wolf;
    private UUID restart;
    private Path phase;
    private int ticks;
    private int failures;
    private boolean secondBoot;
    private String phaseName;
    private UUID wolfId;

    public ImportRecoveryNeoForgeFixture() {
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    @SuppressWarnings("unchecked")
    private void started(ServerStartedEvent event) {
        try {
            world = event.getServer().overworld();
            phase = event.getServer().getWorldPath(LevelResource.ROOT).resolve("import-fixture-phase");
            var mod = Class.forName("dev.dogbreeds.neoforge.DoggoMod");
            var field = mod.getDeclaredField("PROFILE");
            field.setAccessible(true);
            profile = (Supplier<AttachmentType<String>>) field.get(null);
            recover = mod.getMethod("recoverPaperData", Wolf.class, CompoundTag.class);
            backupOf = mod.getDeclaredMethod("paperTransferBackup", Wolf.class);
            backupOf.setAccessible(true);
            paper = new CompoundTag();
            paper.putInt(NativeDogTransfer.PAPER_PROFILE, 42);
            // The runner decides the phase, so a lost phase file cannot turn a reload boot into a second seed.
            phaseName = String.valueOf(System.getenv("IMPORT_FIXTURE_PHASE"));
            secondBoot = phaseName.equals("reload");
            if (!secondBoot && !phaseName.equals("seed") || secondBoot != Files.exists(phase)) {
                check(false, "phase " + phaseName + " does not match the phase file state");
                finish();
                world = null;
                return;
            }
            if (secondBoot) {
                restart = UUID.fromString(Files.readString(phase));
                wolfId = restart;
                world.setChunkForced(WOLF_X >> 4, 0, true);
            }
        } catch (Exception failure) {
            check(false, "fixture initialization " + failure);
            finish();
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (world == null) {
            return;
        }
        ticks++;
        try {
            if (ticks == 1 && !secondBoot) {
                seedAndRecover();
            } else if (ticks == CHECK_TICK) {
                // Late, so a re-roll queued for the tick after loading would already have happened.
                // Precondition: a wild wolf would pass the "no new profile" checks without proving anything.
                var subject = secondBoot ? world.getEntity(restart) : wolf;
                check(subject instanceof Wolf tame && tame.isTame(), "NeoForge fixture wolf is tame");
                if (secondBoot) {
                    check(world.getEntity(restart) instanceof Wolf reloaded && marked(reloaded),
                            "NeoForge marker survives save and reload, with no new profile");
                } else {
                    check(marked(wolf), "NeoForge failed import marks the wolf and gives it no new profile");
                }
                finish();
            }
        } catch (Exception failure) {
            check(false, "fixture " + failure);
            finish();
        }
    }

    private void seedAndRecover() throws Exception {
        world.setChunkForced(WOLF_X >> 4, 0, true);
        world.getChunk(WOLF_X >> 4, 0);
        wolf = new Wolf(EntityTypes.WOLF, world);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setTame(true, false);
        wolf.setOwnerReference(EntityReference.<LivingEntity>of(OWNER));
        wolf.setPersistenceRequired();
        wolf.setPos(WOLF_X + 0.5, 100, 0.5);
        if (!world.addFreshEntity(wolf)) {
            throw new IllegalStateException("Fixture wolf failed to spawn");
        }
        recover.invoke(null, wolf, paper);
        wolfId = wolf.getUUID();
        Files.writeString(phase, wolfId.toString());
    }

    private boolean marked(Wolf target) throws Exception {
        var backup = (NativeDogTransfer.PaperBackup) backupOf.invoke(null, target);
        return backup != null && paper.equals(backup.bukkit())
                && backup.reason().contains("Missing Paper profile string") && !target.hasData(profile);
    }

    private void check(boolean passed, String property) {
        System.out.println("FIXTURE " + (passed ? "PASS " : "FAIL ") + property);
        if (!passed) {
            failures++;
        }
    }

    private void finish() {
        if (world != null) {
            world.getServer().halt(false);
        }
        if (failures == 0 && wolfId != null) {
            System.out.println("FIXTURE PASS " + phaseName + " " + wolfId);
        }
        System.out.println("FIXTURE END " + failures);
    }
}
