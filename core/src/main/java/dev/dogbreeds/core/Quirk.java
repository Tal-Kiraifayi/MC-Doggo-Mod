package dev.dogbreeds.core;

import java.util.Optional;

/**
 * @param waitTicks the least time between two starts
 * @param startsAtTheShore asked when the dog comes out of the water, and not at each look
 * @param countsSnow the dog notices at each look whether it is in snow, also when it can't start
 */
record Quirk(long waitTicks, boolean startsAtTheShore, boolean countsSnow, Trigger trigger) {
    interface Trigger {
        /** What the dog does now. Empty when the quirk is not due. */
        Optional<QuirkAct> due(QuirkDog dog, QuirkDog.Owner owner, QuirkMemory memory, long now);
    }
}
