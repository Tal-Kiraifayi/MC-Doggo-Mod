package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bring It access and recovery rules from docs/dog-system.md (Bring It; Inventory, DOG-D-21).
 */
public final class DogInventoryRulesTest {
    private static final UUID OWNER = UUID.fromString("4eef7a22-177f-4d56-a60a-f85809442b7c");
    private static final UUID WOLF = UUID.fromString("ee480404-d6af-479a-a9bd-7382957e9c34");

    // Rule: dog-system.md ("Every role gets its Companion slot"; Bring It is the Companion perk of its breeds).
    // Catches: access is checked on the role or on the Service tier, so a Working dog cannot open its inventory.
    @Test
    void everyRoleWithABringItCompanionPerkCanOpen() {
        for (String saved : List.of(
                "1|border_collie|COMPANION|border_collie|border_collie",
                "1|border_collie|SERVICE|border_collie|border_collie|border_collie",
                "1|border_collie|WORKING|border_collie|border_collie|border_collie|border_collie",
                "2|all_american_dog|WORKING|husky|shetland_sheepdog|poodle|vizsla|BORN")) {
            assertTrue(DogInventoryAccess.canOpen(OWNER, OWNER, saved), saved);
        }
    }

    // Rule: dog-system.md (the owner opens it; "If saved items are unreadable, the menu stays closed").
    // Catches: a missing player or a missing or unusable saved profile opens the menu or throws.
    @Test
    void noPlayerAndNoUsableProfileKeepTheMenuClosed() {
        String bringIt = "1|border_collie|COMPANION|border_collie|border_collie";
        assertFalse(DogInventoryAccess.canOpen(OWNER, null, bringIt));
        assertFalse(DogInventoryAccess.canOpen(null, null, bringIt));
        assertFalse(DogInventoryAccess.canOpen(OWNER, OWNER, null));
        assertFalse(DogInventoryAccess.canOpen(OWNER, OWNER, ""));
        assertFalse(DogInventoryAccess.canOpen(OWNER, OWNER, "1|border_collie|COMPANION|border_collie"));
        assertFalse(DogInventoryAccess.canOpen(OWNER, OWNER, "9|border_collie|COMPANION|border_collie|border_collie"));
        assertFalse(DogInventoryAccess.hasBringIt(null));
    }

    // Rule: dog-system.md ("The dog carries two item slots").
    // Catches: the slot count changes without the rule.
    @Test
    void aDogHasTwoItemSlots() {
        assertEquals(2, DogInventoryAccess.SLOTS);
    }

    // Rule: dog-system.md (Inventory: raw data kept under doggo-transfer-backups/bring-it/, DOG-D-21).
    // Catches: wrong folder, wrong content, or a temporary file left behind.
    @Test
    void recoveryKeepsTheRawDataUnderTheBackupFolder(@TempDir Path world) throws IOException {
        byte[] data = {0, 1, 2, (byte) 255, 42};
        Path saved = new DogInventoryRecovery(world, WOLF, data, "test").save();

        assertEquals(world.resolve("doggo-transfer-backups").resolve("bring-it"), saved.getParent());
        assertTrue(saved.getFileName().toString().startsWith(WOLF.toString()));
        assertArrayEquals(data, Files.readAllBytes(saved));
        try (Stream<Path> files = Files.list(saved.getParent())) {
            assertEquals(List.of(saved), files.toList(), "Only the recovery file may remain");
        }
    }

    // Rule: dog-system.md ("nothing hidden or lost", DOG-D-22): a second recovery for the same wolf never overwrites the first.
    // Catches: the file name depends on the wolf only, so the second save replaces the first.
    @Test
    void aSecondRecoveryForTheSameWolfKeepsTheFirst(@TempDir Path world) throws IOException {
        Path first = new DogInventoryRecovery(world, WOLF, new byte[] {1}, "one").save();
        Path second = new DogInventoryRecovery(world, WOLF, new byte[] {2}, "two").save();

        assertNotEquals(first, second);
        assertArrayEquals(new byte[] {1}, Files.readAllBytes(first));
        assertArrayEquals(new byte[] {2}, Files.readAllBytes(second));
    }
}
