package dev.dogbreeds.core;

import java.util.UUID;

public final class DogInventoryAccess {
    public static final int SLOTS = 2;
    /** The vanilla hopper screen that shows the dog's slots has five. */
    public static final int SCREEN_SLOTS = 5;

    private DogInventoryAccess() {}

    public static boolean canOpen(UUID owner, UUID player, String savedProfile) {
        return owner != null && owner.equals(player) && hasBringIt(savedProfile);
    }

    public static boolean hasBringIt(String savedProfile) {
        if (savedProfile == null) {
            return false;
        }
        try {
            var profile = DogProfileCodec.decode(savedProfile);
            return BreedCatalog.standard().perkId(profile, PerkTier.COMPANION).filter("bring_it"::equals).isPresent();
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static boolean isDogSlot(int index) {
        return index >= 0 && index < SLOTS;
    }

    /** A slot that the screen shows and the dog does not have. It takes nothing. */
    public static boolean isSpareSlot(int index) {
        return index >= SLOTS && index < SCREEN_SLOTS;
    }
}
