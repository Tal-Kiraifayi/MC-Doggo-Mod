package dev.dogbreeds.core;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What the traits of a dog do at one kind of moment, by trait ID. A new perk or quirk is a handler and its line in the map;
 * a trait without a handler does nothing at that moment.
 */
final class PerkHandlers<H> {
    private final Map<String, H> byTrait;

    PerkHandlers(Map<String, H> byTrait) {
        byTrait.keySet().forEach(DogTraits::nameOf);
        this.byTrait = Map.copyOf(byTrait);
    }

    List<H> of(List<String> traitIds) {
        return traitIds.stream().map(byTrait::get).filter(Objects::nonNull).toList();
    }
}
