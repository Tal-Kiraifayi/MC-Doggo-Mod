package dev.dogbreeds.core;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

/** The steps of one quirk, once: walk there, do that, done. */
final class QuirkAct {
    private final Queue<QuirkStep> steps;
    private int age;

    QuirkAct(QuirkStep... steps) {
        this.steps = new ArrayDeque<>(List.of(steps));
    }

    /** Call this once in each tick, until it returns false: then nothing is left to do. */
    boolean goOn(QuirkDog dog, QuirkDog.Owner owner) {
        while (!steps.isEmpty()) {
            switch (steps.element().tick(dog, owner, age++)) {
                case GOES_ON -> {
                    return true;
                }
                case GIVES_UP -> {
                    return false;
                }
                case DONE -> {
                    steps.remove();
                    age = 0;
                }
            }
        }
        return false;
    }

    /** For an act that ends before its last step. */
    void cutShort(QuirkDog dog) {
        if (!steps.isEmpty()) {
            steps.element().cutShort(dog);
        }
    }
}
