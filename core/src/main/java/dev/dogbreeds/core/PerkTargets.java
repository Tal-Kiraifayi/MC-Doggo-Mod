package dev.dogbreeds.core;

import java.util.Collection;
import java.util.List;
import java.util.function.Function;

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
     * @param seen the dog sees it: a clear line from the dog to the mob, not through a wall or a floor
     */
    public record Facts(boolean named, boolean leashed, boolean beingCured, boolean calm, boolean seen) {
        /** A hostile mob in the open, with nothing that the rulings leave alone. */
        public static final Facts ORDINARY = new Facts(false, false, false, false, true);
    }

    public static boolean counts(Facts mob) {
        return mob.seen() && !mob.named() && !mob.leashed() && !mob.beingCured() && !mob.calm();
    }

    public static <T> List<T> counting(Collection<T> mobs, Function<T, Facts> factsOf) {
        return mobs.stream().filter(mob -> counts(factsOf.apply(mob))).toList();
    }
}
