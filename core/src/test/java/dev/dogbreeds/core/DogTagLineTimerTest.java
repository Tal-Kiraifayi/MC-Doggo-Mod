package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** docs/design/dog-tag-item.md, section 4: when the line is due. The game shows a message for 60 ticks. */
public final class DogTagLineTimerTest {
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID DOG = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER_DOG = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private final DogTagLineTimer timer = new DogTagLineTimer();

    @Test
    void theFirstLookShowsTheLineAtOnce() {
        assertTrue(timer.isDue(PLAYER, DOG, 100));
        assertTrue(timer.isDue(OTHER_PLAYER, DOG, 100));
    }

    // Before the game starts to fade it.
    @Test
    void theLineIsSentAgainEveryTwoSeconds() {
        assertTrue(timer.isDue(PLAYER, DOG, 100));
        assertFalse(timer.isDue(PLAYER, DOG, 110));
        assertFalse(timer.isDue(PLAYER, DOG, 139));
        assertTrue(timer.isDue(PLAYER, DOG, 140));
        assertFalse(timer.isDue(PLAYER, DOG, 179));
    }

    @Test
    void anotherDogShowsItsLineAtOnce() {
        timer.isDue(PLAYER, DOG, 100);
        assertTrue(timer.isDue(PLAYER, OTHER_DOG, 110));
    }

    // Catches: a tag line covers the breed message of a puppy, or the reason for a refusal.
    @Test
    void anotherDoggoMessageKeepsEveryLineAwayWhileTheGameShowsIt() {
        timer.isDue(PLAYER, DOG, 90);
        timer.messageSent(PLAYER, 100);
        assertFalse(timer.isDue(PLAYER, DOG, 159));
        assertFalse(timer.isDue(PLAYER, OTHER_DOG, 159));
        assertTrue(timer.isDue(OTHER_PLAYER, DOG, 159));
        assertTrue(timer.isDue(PLAYER, DOG, 160));
    }

    // Catches: in single-player the tick count starts again with the next world, and a line would wait for the old one.
    @Test
    void aPlayerWhoLeftStartsAfresh() {
        timer.messageSent(PLAYER, 50_000);
        timer.forget(PLAYER);
        assertTrue(timer.isDue(PLAYER, DOG, 10));
    }
}
