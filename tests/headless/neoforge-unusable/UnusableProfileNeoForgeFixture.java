package doggofixture;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * First start: saves one tamed wolf with an unusable profile and one with a usable profile, then stops.
 * Second start: finds both wolves again and checks that their stored values are unchanged. The log check
 * (check-unusable-log.sh) counts the warnings. A wolf that cannot be found fails; it never passes silently.
 */
@Mod("unusable_profile_fixture")
public final class UnusableProfileNeoForgeFixture {
    private static final String BAD = "9|a|COMPANION|a|a";
    private static final String GOOD = "1|border_collie|COMPANION|border_collie|border_collie";
    /** A made-up owner. A tame state is saved only through its owner, so a tame wolf needs one to stay tame. */
    private static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-00000000d061");
    private static final Path IDS = Path.of("unusable-ids.txt");
    private ServerLevel world;
    private Supplier<AttachmentType<String>> profile;
    private boolean secondStart;
    private int ticks;
    private int failures;

    public UnusableProfileNeoForgeFixture() {
        NeoForge.EVENT_BUS.addListener(this::started);
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    @SuppressWarnings("unchecked")
    private void started(ServerStartedEvent event) {
        try {
            world = event.getServer().overworld();
            var field = Class.forName("dev.dogbreeds.neoforge.DoggoMod").getDeclaredField("PROFILE");
            field.setAccessible(true);
            profile = (Supplier<AttachmentType<String>>) field.get(null);
            world.setChunkForced(0, 0, true);
            secondStart = Files.exists(IDS);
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
            if (ticks == 1 && !secondStart) {
                seed();
            } else if (ticks == 40) {
                if (secondStart) {
                    checkTame("bad");
                    checkTame("good");
                    check(stored("bad", BAD), "bad wolf found with its stored value unchanged");
                    check(stored("good", GOOD), "good wolf found with its stored value unchanged");
                } else {
                    check(stored("bad", BAD) && stored("good", GOOD), "seeded one unusable and one usable profile");
                }
                finish();
            }
        } catch (Exception failure) {
            check(false, "fixture " + failure);
            finish();
        }
    }

    private void seed() throws Exception {
        world.getChunk(0, 0);
        Wolf bad = spawn(0.5, BAD);
        Wolf good = spawn(2.5, GOOD);
        Files.writeString(IDS, "bad " + bad.getUUID() + "\ngood " + good.getUUID() + "\n");
    }

    private Wolf spawn(double x, String stored) {
        var wolf = new Wolf(EntityTypes.WOLF, world);
        wolf.setNoAi(true);
        wolf.setNoGravity(true);
        wolf.setTame(true, false);
        wolf.setOwnerReference(EntityReference.<LivingEntity>of(OWNER));
        wolf.setPersistenceRequired();
        wolf.setPos(x, 100, 0.5);
        if (!world.addFreshEntity(wolf)) {
            throw new IllegalStateException("Fixture wolf failed to spawn");
        }
        wolf.setData(profile, stored);
        return wolf;
    }

    /** True only when the wolf is found and its stored profile equals the expected text. */
    private boolean stored(String name, String expected) {
        var wolf = find(name);
        return wolf != null && wolf.hasData(profile) && expected.equals(wolf.getData(profile));
    }

    /** Doggo looks only at tame wolves, so a wolf that loads wild would hide a missing warning. */
    private void checkTame(String name) {
        var wolf = find(name);
        boolean tame = wolf != null && wolf.isTame();
        check(tame, name + " wolf still tame"
                + (tame ? "" : wolf == null ? " (wolf not found)" : " (the wolf loaded wild; no owner was saved)"));
    }

    private Wolf find(String name) {
        try {
            for (String line : Files.readAllLines(IDS)) {
                if (line.startsWith(name + " ")) {
                    return world.getEntity(UUID.fromString(line.substring(name.length() + 1))) instanceof Wolf found
                            ? found : null;
                }
            }
        } catch (Exception failure) {
            return null;
        }
        return null;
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
        System.out.println("FIXTURE END " + failures);
    }
}
