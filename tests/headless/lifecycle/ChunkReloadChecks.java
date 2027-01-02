package doggofixture;

import net.minecraft.server.level.ServerLevel;

/**
 * A chunk that holds a dog is unloaded and loaded again in a running server, the same on both platforms. The dog comes
 * back once, with the identity and the state it had, and its perk still works. Each wait ends after the waiting steps'
 * patience, and a note in the log says what was missing.
 */
final class ChunkReloadChecks {
    /** Far from the chunks of the other checks. */
    private static final int CHUNK = 130;
    private static final int CHUNK_BY_A_WALL = 131;
    private static final int CHUNK_OF_THE_CONTROL = 132;
    private static final String FULL_SIZE = "1|border_collie|COMPANION|border_collie|border_collie";

    private final String platform;
    private final BringItScreenChecks platformPart;
    private final LifecycleDog dog;
    private final LifecycleDog walled;
    /** Full size, in the same place against a wall: the game must hurt it or stand it up, or the staging shows nothing. */
    private final LifecycleDog control;

    ChunkReloadChecks(ServerLevel world, String platform, BringItScreenChecks platformPart) {
        this.platform = platform;
        this.platformPart = platformPart;
        this.dog = new LifecycleDog(world, platformPart, CHUNK);
        this.walled = new LifecycleDog(world, platformPart, CHUNK_BY_A_WALL, true, "1|chihuahua|COMPANION|chihuahua|chihuahua");
        this.control = new LifecycleDog(world, platformPart, CHUNK_OF_THE_CONTROL, true, FULL_SIZE);
    }

    void addTo(WaitingSteps steps) {
        steps.then(() -> true, this::seedAndLetTheChunkGo)
                .then(() -> dog.isAway() && walled.isAway() && control.isAway(), this::unloaded)
                .then(() -> dog.isBack() && walled.isBack() && control.isBack() && walled.hasTicked() && control.hasTicked(), this::reloaded);
    }

    private void seedAndLetTheChunkGo() {
        dog.spawn();
        dog.remember();
        dog.letTheChunkGo();
        walled.spawn();
        walled.remember();
        walled.letTheChunkGo();
        control.spawn();
        control.remember();
        control.letTheChunkGo();
    }

    private void unloaded() {
        boolean away = dog.isAway();
        check(away, "a chunk that holds a dog unloads once nothing forces it");
        noteIfMissing(away, "the dog's chunk was still loaded when the wait ended");
        dog.keepTheChunk();
        walled.keepTheChunk();
        control.keepTheChunk();
    }

    private void reloaded() {
        boolean back = dog.isBack();
        noteIfMissing(back, "no dog read from a save was back when the wait ended");
        check(back && dog.isThereOnce(), "a dog comes back once when its chunk is loaded again");
        noteIfMissing(dog.keepsItsState(), "the dog differed after the reload: " + dog.differences());
        check(dog.keepsItsState(), "a dog comes back with its name, pose, health and profile");
        check(dog.bitesThreeTimesAsHard(), "a dog that comes back with its chunk still has its perk");
        check(back && dog.isThreeQuartersTheSize(), "a grown dog with Ankle Biter that comes back with its chunk is 75% once");
        check(back && dog.savesNoSize(), "a dog that comes back with its chunk has no size in its save");
        noteIfMissing(walled.keepsItsState(), "the dog by the wall differed after the reload: " + walled.differences());
        check(walled.hasTicked() && walled.keepsItsState() && walled.isThreeQuartersTheSize(),
                "a dog at 75% that sits against a full block comes back with its health and still sitting");
        noteIfMissing(control.isHurtOrStoodUp(), "the full-size control dog by the wall showed nothing: the staging is wrong");
        check(control.hasTicked() && control.isHurtOrStoodUp(),
                "a full-size dog against a wall loses health or stands up after a reload, so the wall check is staged right");
        dog.remove();
        walled.remove();
        control.remove();
    }

    private void noteIfMissing(boolean found, String missing) {
        if (!found) {
            System.out.println("FIXTURE NOTE " + platform + " " + missing);
        }
    }

    private void check(boolean passed, String property) {
        platformPart.check(passed, platform + " " + property);
    }
}
