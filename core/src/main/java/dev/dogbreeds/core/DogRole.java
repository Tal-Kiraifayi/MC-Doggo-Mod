package dev.dogbreeds.core;

import java.util.List;
import java.util.Locale;

public enum DogRole {
    COMPANION(PerkTier.COMPANION),
    SERVICE(PerkTier.COMPANION, PerkTier.SERVICE),
    WORKING(PerkTier.COMPANION, PerkTier.SERVICE, PerkTier.WORKING);

    private final List<PerkTier> perkTiers;

    DogRole(PerkTier... perkTiers) {
        this.perkTiers = List.of(perkTiers);
    }

    public List<PerkTier> perkTiers() {
        return perkTiers;
    }

    public String displayName() {
        return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
    }

    static DogRole fromRoll(int roll) {
        if (roll < RollThresholds.SERVICE_MIN_ROLL) {
            return COMPANION;
        }
        if (roll < RollThresholds.WORKING_MIN_ROLL) {
            return SERVICE;
        }
        return WORKING;
    }
}
