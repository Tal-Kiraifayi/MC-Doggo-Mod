package dev.dogbreeds.core;

import java.util.Optional;

/** @param waitTicks the least time between two starts */
record Quirk(long waitTicks, Trigger trigger) {
    interface Trigger {
        /** What the dog does now. Empty when the quirk is not due. */
        Optional<QuirkAct> due(QuirkDog dog, QuirkDog.Owner owner, QuirkMemory memory, long now);
    }
}
