package dev.dogbreeds.core;

import java.util.function.BooleanSupplier;

/**
 * Which hostile mob Sonic Bark and Sleeping Guardian act on: the owner's rulings of 2026-12-31, docs/design/companion-perks.md,
 * section 9. The one place that decides it. The platforms only report the facts.
 */
public final class PerkTargets {
    private PerkTargets() {}

    /**
     * @param named has a name, as from a name tag
     * @param leashed is on a lead
     * @param beingCured is a zombie villager that is being cured
     * @param calm is an enderman or a zombified piglin that is not set on the owner or on the dog
     * @param seen the dog sees it: a clear line from the dog to the mob, not through a wall or a floor. Asked last, as it
     *             costs the most.
     */
    public record Facts(boolean named, boolean leashed, boolean beingCured, boolean calm, BooleanSupplier seen) {
        /** A hostile mob in the open, with nothing that the rulings leave alone. */
        public static final Facts ORDINARY = new Facts(false, false, false, false, true);

        public Facts(boolean named, boolean leashed, boolean beingCured, boolean calm, boolean seen) {
            this(named, leashed, beingCured, calm, () -> seen);
        }
    }

    /** Asks the cheap facts first, and whether the dog sees the mob only when nothing else leaves it alone. */
    public static boolean counts(Facts mob) {
        return !mob.named() && !mob.leashed() && !mob.beingCured() && !mob.calm() && mob.seen().getAsBoolean();
    }
}
