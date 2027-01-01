package dev.dogbreeds.core;

import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Function;

final class Nearest {
    private Nearest() {}

    /** The closest one that is no further away than this many blocks, in a straight line. */
    static <T> Optional<T> within(double blocks, Bite.Place from, Collection<T> candidates, Function<T, Bite.Place> placeOf) {
        return candidates.stream()
                .filter(candidate -> placeOf.apply(candidate).distanceTo(from) <= blocks)
                .min(Comparator.comparingDouble(candidate -> placeOf.apply(candidate).distanceTo(from)));
    }
}
