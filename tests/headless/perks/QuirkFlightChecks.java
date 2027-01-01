package doggofixture;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Flying doesn't count as running: docs/design/quirks.md, section 2. Two owners circle in the air, as fast as a third one
 * runs below them, and land when that one rests. So these checks take no time of their own.
 */
final class QuirkFlightChecks {
    private static final double RADIUS = 4;
    private static final double MIDDLE = 3;
    private static final double UP = 3;
    /** Less than the hop at the end of the laps. */
    private static final double STAYS = 0.3;

    private final PerkStage stage;
    private final List<Flight> flights = new ArrayList<>();

    QuirkFlightChecks(PerkStage stage) {
        this.stage = stage;
    }

    void takeOff() {
        flights.add(new Flight("quirk_flies", -1, flyer -> flyer.getAbilities().flying = true,
                flyer -> flyer.getAbilities().flying = false));
        flights.add(new Flight("quirk_glides", 1, Player::startFallFlying, Player::stopFallFlying));
    }

    /** @param blocks since the last call with 0 */
    void fly(double blocks) {
        flights.forEach(flight -> flight.fly(blocks));
    }

    void land() {
        flights.forEach(Flight::land);
    }

    /** Call this in each tick after the landing. */
    void follow() {
        flights.forEach(Flight::follow);
    }

    /** Call this when a dog whose owner ran has run its laps. */
    void end() {
        stage.check(flights.size() == 2 && flights.stream().allMatch(Flight::endsWithoutLaps),
                "Agility Marathoner runs no laps after its owner flew or glided as far");
        flights.clear();
    }

    /** Above the corner where the dog waits, and never so far away that it follows. */
    private final class Flight {
        private final String name;
        private final int side;
        private final ServerPlayer owner;
        private final Consumer<ServerPlayer> folds;
        private final Wolf dog;
        private final Vec3 stood;
        private double farthest;

        private Flight(String name, int side, Consumer<ServerPlayer> spreads, Consumer<ServerPlayer> folds) {
            this.name = name;
            this.side = side;
            this.folds = folds;
            owner = stage.join(name);
            dog = QuirkChecks.lively(stage, owner, QuirkChecks.MARATHONER, side * QuirkChecks.CORNER,
                    QuirkChecks.CORNER);
            stood = dog.position();
            spreads.accept(owner);
            owner.setSprinting(true);
            fly(0);
        }

        private void fly(double blocks) {
            double angle = blocks / RADIUS;
            PerkStage.stand(owner, side * MIDDLE + RADIUS * Math.cos(angle), MIDDLE + RADIUS * Math.sin(angle));
            owner.setPos(owner.position().add(0, UP, 0));
        }

        private void land() {
            folds.accept(owner);
            owner.setSprinting(false);
            PerkStage.stand(owner, side * QuirkChecks.CORNER, QuirkChecks.CORNER - 2);
        }

        private void follow() {
            farthest = Math.max(farthest, dog.position().distanceTo(stood));
        }

        private boolean endsWithoutLaps() {
            stage.note(name + ": the dog moved " + farthest + " blocks after the landing");
            dog.discard();
            PerkStage.stand(owner, QuirkChecks.REACH, QuirkChecks.REACH);
            return farthest < STAYS;
        }
    }
}
