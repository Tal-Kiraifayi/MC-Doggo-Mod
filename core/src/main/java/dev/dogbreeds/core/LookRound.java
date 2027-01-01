package dev.dogbreeds.core;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Whose turn it is in this tick, so that each dog gets a look about every ten ticks and never more than a fixed number in
 * one tick. With more dogs than that each waits longer.
 * <p>
 * Not thread-safe. Each platform calls it from its server thread only.
 */
public final class LookRound<T> {
    static final int INTERVAL_TICKS = 10;
    static final int MOST_PER_TICK = 100;

    /** The one that has waited longest comes first. */
    private final Set<T> waiting = new LinkedHashSet<>();
    private int carriedOver;

    public void add(T dog) {
        waiting.add(dog);
    }

    public void remove(T dog) {
        waiting.remove(dog);
    }

    /** Call this once in each tick. */
    public List<T> next() {
        int due = carriedOver + waiting.size();
        carriedOver = due % INTERVAL_TICKS;
        var turn = waiting.stream().limit(Math.min(due / INTERVAL_TICKS, MOST_PER_TICK)).toList();
        turn.forEach(waiting::remove);
        waiting.addAll(turn);
        return turn;
    }
}
