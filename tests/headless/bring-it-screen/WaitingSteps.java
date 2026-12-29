package doggofixture;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.BooleanSupplier;

/**
 * Runs actions in order, each one tick after the server is ready for it, so that the mod has seen the same tick. A fixed
 * number of ticks is not enough: a busy server needs longer to load a chunk, and a dying dog in it waits as well.
 */
final class WaitingSteps {
    /** After this wait the action runs anyway, and its checks say what is missing. */
    private static final int PATIENCE_TICKS = 400;

    private final Queue<Step> steps = new ArrayDeque<>();
    private int waited;
    private boolean ready;

    WaitingSteps then(BooleanSupplier ready, Action action) {
        steps.add(new Step(ready, action));
        return this;
    }

    /** Call this once in each server tick. */
    void tick() throws Exception {
        Step step = steps.peek();
        if (step == null) {
            return;
        }
        if (!ready && ++waited < PATIENCE_TICKS) {
            ready = step.ready.getAsBoolean();
            return;
        }
        steps.remove();
        waited = 0;
        ready = false;
        step.action.run();
    }

    interface Action {
        void run() throws Exception;
    }

    private record Step(BooleanSupplier ready, Action action) {}
}
