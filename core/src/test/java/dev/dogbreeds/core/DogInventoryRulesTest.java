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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bring It access and recovery rules from docs/dog-system.md (Bring It; Inventory, DOG-D-21).
 */
public final class DogInventoryRulesTest {
    private static final UUID OWNER = UUID.fromString("4eef7a22-177f-4d56-a60a-f85809442b7c");
    private static final UUID WOLF = UUID.fromString("ee480404-d6af-479a-a9bd-7382957e9c34");

    // Rule: dog-system.md ("Every role gets its Companion slot"; Bring It is the Companion perk of its breeds).
    // Catches: access reads another tier, so a Working or Service dog cannot open (profile access only; unreadable stored items are an adapter case).
    @Test
    void theOwnerOpensWhenTheCompanionPerkIsBringItInEveryRole() {
        for (String saved : List.of(
                "1|border_collie|COMPANION|border_collie|border_collie",
                "1|border_collie|SERVICE|border_collie|border_collie|border_collie",
                "1|border_collie|WORKING|border_collie|border_collie|border_collie|border_collie",
                "2|all_american_dog|WORKING|husky|shetland_sheepdog|poodle|vizsla|BORN")) {
            assertTrue(DogInventoryAccess.canOpen(OWNER, OWNER, saved), saved);
        }
    }

    // Rule: dog-system.md ("The dog carries two item slots").
    // Catches: the slot count changes without the rule.
    @Test
    void aDogHasTwoItemSlots() {
        assertEquals(2, DogInventoryAccess.SLOTS);
    }

    // Rule: dog-system.md (Inventory: "The dog's slots are the first two of the screen's five").
    // Catches: the wrong two slots, or a number that is no slot of the dog taken for one.
    @Test
    void theDogsSlotsAreTheFirstTwoOfTheScreen() {
        assertTrue(DogInventoryAccess.isDogSlot(0));
        assertTrue(DogInventoryAccess.isDogSlot(1));
        for (int other : List.of(-999, -1, 2, 3, 4, 5, 40)) {
            assertFalse(DogInventoryAccess.isDogSlot(other), "slot " + other);
        }
    }

    // Rule: dog-system.md (Inventory: "The other three are spare: they take nothing").
    // Catches: a slot of the screen that is neither the dog's nor spare (issue #73), or the player's own slots
    // (5 and up) or a click beside the slots (-999, -1) treated as spare.
    @Test
    void theOtherThreeSlotsOfTheScreenAreSpare() {
        for (int spare : List.of(2, 3, 4)) {
            assertTrue(DogInventoryAccess.isSpareSlot(spare), "slot " + spare);
        }
        for (int other : List.of(-999, -1, 0, 1, 5, 40)) {
            assertFalse(DogInventoryAccess.isSpareSlot(other), "slot " + other);
        }
    }

    // Rule: dog-system.md (Inventory: raw data kept under doggo-transfer-backups/bring-it/, DOG-D-21).
    // Catches: wrong folder, or the bytes not kept as given.
    @Test
    void recoveryKeepsTheRawDataUnderTheBackupFolder(@TempDir Path world) throws IOException {
        byte[] data = {0, 1, 2, (byte) 255, 42};
        byte[] independentCopy = {0, 1, 2, (byte) 255, 42};
        Path saved = new DogInventoryRecovery(world, WOLF, data, "test").save();

        assertEquals(world.resolve("doggo-transfer-backups").resolve("bring-it"), saved.getParent());
        assertArrayEquals(independentCopy, Files.readAllBytes(saved));
    }

    // Rule: ADR 0005 (DOG-D-14: "a dog is never silently lost"): a second recovery for the same wolf must not destroy the first. Separate files are the design choice (DOG-D-22 itself covers transfer).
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
