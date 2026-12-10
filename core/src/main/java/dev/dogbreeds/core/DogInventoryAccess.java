package dev.dogbreeds.core;

import java.util.UUID;

public final class DogInventoryAccess {
    public static final int SLOTS = 2;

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
}
