package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** docs/design/dog-tag-item.md, section 4: which line is due, and when. The game shows a message for 60 ticks. */
public final class DogTagLineTimerTest {
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID DOG = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID OTHER_DOG = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final Optional<DogTagLine> NOTHING = Optional.empty();
    private static final Optional<DogTagLine> FIRST = Optional.of(DogTagLine.NAME_AND_OWNER);
    private static final Optional<DogTagLine> SECOND = Optional.of(DogTagLine.BREED_AND_TRAITS);

    private final DogTagLineTimer timer = new DogTagLineTimer();

    @Test
    void theFirstLookShowsTheFirstLineAtOnce() {
        assertEquals(FIRST, timer.next(PLAYER, DOG, 100));
        assertEquals(FIRST, timer.next(OTHER_PLAYER, DOG, 100));
    }

    @Test
    void theTwoLinesTakeTurnsEveryTwoSeconds() {
        assertEquals(FIRST, timer.next(PLAYER, DOG, 100));
        assertEquals(NOTHING, timer.next(PLAYER, DOG, 110));
        assertEquals(NOTHING, timer.next(PLAYER, DOG, 139));
        assertEquals(SECOND, timer.next(PLAYER, DOG, 140));
        assertEquals(NOTHING, timer.next(PLAYER, DOG, 179));
        assertEquals(FIRST, timer.next(PLAYER, DOG, 180));
    }

    // Catches: the turn is lost when the line was first shown between two looks, as when the tag has just been put on.
    @Test
    void theSecondLineFollowsAtTheNextLook() {
        assertEquals(FIRST, timer.next(PLAYER, DOG, 103));
        assertEquals(NOTHING, timer.next(PLAYER, DOG, 140));
        assertEquals(SECOND, timer.next(PLAYER, DOG, 150));
    }

    @Test
    void anotherDogStartsWithTheFirstLineAtOnce() {
        timer.next(PLAYER, DOG, 100);
        assertEquals(FIRST, timer.next(PLAYER, OTHER_DOG, 110));
    }

    @Test
    void afterLookingAwayTheSameDogStartsWithTheFirstLine() {
        timer.next(PLAYER, DOG, 100);
        assertEquals(FIRST, timer.next(PLAYER, DOG, 160));
    }

    // Catches: a tag line covers the breed message of a puppy, or the reason for a refusal.
    @Test
    void anotherDoggoMessageKeepsEveryLineAwayWhileTheGameShowsIt() {
        timer.next(PLAYER, DOG, 90);
        timer.messageSent(PLAYER, 100);
        assertEquals(NOTHING, timer.next(PLAYER, DOG, 159));
        assertEquals(NOTHING, timer.next(PLAYER, OTHER_DOG, 159));
        assertEquals(FIRST, timer.next(OTHER_PLAYER, DOG, 159));
        assertEquals(FIRST, timer.next(PLAYER, DOG, 160));
    }

    // Catches: in single-player the tick count starts again with the next world, and a line would wait for the old one.
    @Test
    void aPlayerWhoJoinsStartsAfresh() {
        timer.messageSent(PLAYER, 50_000);
        timer.forget(PLAYER);
        assertEquals(FIRST, timer.next(PLAYER, DOG, 10));
    }
}
