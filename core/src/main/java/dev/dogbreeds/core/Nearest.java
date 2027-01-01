package dev.dogbreeds.core;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

final class Nearest {
    private Nearest() {}

    /** The closest one that is no further away than this many blocks, in a straight line. */
    static <T> Optional<T> within(double blocks, Bite.Place from, Collection<T> candidates, Function<T, Bite.Place> placeOf) {
        return within(blocks, from, candidates, placeOf, candidate -> true);
    }

    /**
     * The closest one that is no further away than this many blocks and that is accepted. It asks the closest first and
     * stops at the first yes, so a costly question is not asked of the ones beyond.
     */
    static <T> Optional<T> within(double blocks, Bite.Place from, Collection<T> candidates, Function<T, Bite.Place> placeOf,
                                  Predicate<T> accepts) {
        return candidates.stream()
                .filter(candidate -> placeOf.apply(candidate).distanceTo(from) <= blocks)
                .sorted(Comparator.comparingDouble(candidate -> placeOf.apply(candidate).distanceTo(from)))
                .filter(accepts)
                .findFirst();
    }
}
