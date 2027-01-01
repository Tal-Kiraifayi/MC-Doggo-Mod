package dev.dogbreeds.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.stream.IntStream;

/** A dog on an endless flat floor at height 64. It walks straight to where it is sent and remembers what can be seen and heard of it. */
final class FakeQuirkDog implements QuirkDog {
    static final Bite.Place OWNER_STANDS = new Bite.Place(0, 64, 0);
    private static final double BLOCKS_PER_TICK = 0.25;
    private static final int JUMP_TICKS = 10;
    private static final double JUMP_CARRIES = 4.5;

    final List<String> seen = new ArrayList<>();
    final List<FakePrey> chickens = new ArrayList<>();
    /** What differs from the floor and the air above it. */
    final Map<Spot, Terrain> terrain = new HashMap<>();
    final List<Bite.Place> been = new ArrayList<>();
    final Object animal = new Object();
    UUID id = UUID.randomUUID();
    UUID ownerId = new UUID(0, 1);
    boolean isGone;
    boolean isAwake = true;
    boolean isFree = true;
    boolean isInSnow;
    boolean isInWater;
    boolean isInRain;
    boolean isOnGround = true;
    boolean wasJustHit;
    boolean knowsAWay = true;
    /** Instead of the straight one. */
    List<Spot> onlyWay;
    boolean ownerIsThere = true;
    boolean ownerSprints;
    boolean ownerIsOnFoot = true;
    boolean ownerIsInWater;
    Bite.Place ownerPlace = OWNER_STANDS;
    Bite.Place place = new Bite.Place(5, 64, 0);
    OptionalLong clock = OptionalLong.empty();
    double closestToOwner = Double.MAX_VALUE;
    double closestToChicken = Double.MAX_VALUE;
    double turnedAroundOwner;

    /** The game gives up a walk after so many ticks. Whoever sends the dog to the same place again gets no new time. */
    int ticksToWalk = Integer.MAX_VALUE;

    private Bite.Place goal;
    private double speed;
    private double jumpX;
    private double jumpZ;
    private int inTheAir;

    /** What the game does between two ticks of the quirks. */
    void move() {
        double before = angle();
        if (inTheAir > 0) {
            place = new Bite.Place(place.x() + jumpX, place.y(), place.z() + jumpZ);
            isOnGround = --inTheAir == 0;
        } else if (goal != null) {
            double left = place.distanceTo(goal);
            double share = Math.min(1, left == 0 ? 1 : speed * BLOCKS_PER_TICK / left);
            place = new Bite.Place(place.x() + (goal.x() - place.x()) * share, place.y(),
                    place.z() + (goal.z() - place.z()) * share);
            goal = share == 1 || --ticksToWalk <= 0 ? null : goal;
        }
        been.add(place);
        turnedAroundOwner += Math.IEEEremainder(angle() - before, 2 * Math.PI);
        closestToOwner = Math.min(closestToOwner, place.distanceTo(ownerPlace));
        chickens.forEach(chicken -> closestToChicken = Math.min(closestToChicken, place.distanceTo(chicken.place)));
        if (clock.isPresent()) {
            clock = OptionalLong.of(clock.getAsLong() + 1);
        }
    }

    private double angle() {
        return Math.atan2(place.z() - ownerPlace.z(), place.x() - ownerPlace.x());
    }

    FakePrey chickenAt(double x) {
        var chicken = new FakePrey(new Bite.Place(x, 64, 0));
        chickens.add(chicken);
        return chicken;
    }

    @Override
    public UUID id() {
        return id;
    }

    @Override
    public Object animal() {
        return animal;
    }

    @Override
    public boolean isGone() {
        return isGone;
    }

    @Override
    public boolean isAwake() {
        return isAwake;
    }

    @Override
    public boolean isFree() {
        return isFree;
    }

    @Override
    public Bite.Place place() {
        return place;
    }

    @Override
    public Optional<Owner> owner() {
        return ownerIsThere ? Optional.of(new Owner(ownerId, ownerPlace, ownerIsOnFoot, ownerSprints, ownerIsInWater))
                : Optional.empty();
    }

    @Override
    public OptionalLong sunClock() {
        return clock;
    }

    @Override
    public boolean isInSnow() {
        return isInSnow;
    }

    @Override
    public boolean isInWater() {
        return isInWater;
    }

    @Override
    public boolean isInRain() {
        return isInRain;
    }

    @Override
    public boolean isOnGround() {
        return isOnGround;
    }

    @Override
    public boolean wasJustHit() {
        return wasJustHit;
    }

    @Override
    public boolean isWalking() {
        return goal != null;
    }

    @Override
    public List<Prey> chickensAround(double blocks) {
        return List.copyOf(chickens);
    }

    @Override
    public void begin() {
        seen.add("begin");
    }

    @Override
    public void end() {
        goal = null;
        seen.add("end");
    }

    @Override
    public Optional<Way> wayTo(Bite.Place to) {
        return knowsAWay ? Optional.of(new StraightWay(to)) : Optional.empty();
    }

    @Override
    public Optional<Way> currentWay() {
        return Optional.ofNullable(goal).map(StraightWay::new);
    }

    void walkTo(Bite.Place to, double atSpeed) {
        if (!to.equals(goal)) {
            ticksToWalk = Integer.MAX_VALUE;
        }
        goal = to;
        speed = atSpeed;
    }

    @Override
    public Terrain terrainAt(Spot spot) {
        return terrain.getOrDefault(spot, spot.y() < OWNER_STANDS.y() ? Terrain.SOLID : Terrain.FREE);
    }

    @Override
    public void stop() {
        goal = null;
        jumpX = 0;
        jumpZ = 0;
    }

    @Override
    public void leap(double x, double up, double z) {
        jumpX = x * JUMP_CARRIES / JUMP_TICKS;
        jumpZ = z * JUMP_CARRIES / JUMP_TICKS;
        inTheAir = JUMP_TICKS;
        isOnGround = false;
        seen.add("leap");
    }

    @Override
    public void lookAt(Bite.Place there) {}

    @Override
    public void sit() {
        seen.add("sit");
    }

    @Override
    public void standUp() {
        seen.add("stand up");
    }

    @Override
    public void play(Noise noise) {
        seen.add(noise.name());
    }

    @Override
    public void shake() {
        seen.add("shake");
    }

    @Override
    public void stopShaking() {
        seen.add("stop shaking");
    }

    @Override
    public void dropSnowflakes() {
        seen.add("snowflakes");
    }

    @Override
    public void showThreeHearts() {
        seen.add("hearts");
    }

    private final class StraightWay implements Way {
        private final Bite.Place from = place;
        private final Bite.Place to;

        private StraightWay(Bite.Place to) {
            this.to = to;
        }

        @Override
        public List<Spot> spots() {
            if (onlyWay != null) {
                return onlyWay;
            }
            int pieces = 1 + (int) (4 * from.distanceTo(to));
            return IntStream.rangeClosed(0, pieces).mapToObj(piece -> spotAt((double) piece / pieces)).distinct().toList();
        }

        private Spot spotAt(double share) {
            return new Spot((int) Math.floor(from.x() + (to.x() - from.x()) * share), (int) from.y(),
                    (int) Math.floor(from.z() + (to.z() - from.z()) * share));
        }

        @Override
        public void walk(double atSpeed) {
            walkTo(to, atSpeed);
        }
    }

    static final class FakePrey implements Prey {
        Bite.Place place;
        boolean isThere = true;
        boolean isSeen = true;

        private FakePrey(Bite.Place place) {
            this.place = place;
        }

        @Override
        public Bite.Place place() {
            return place;
        }

        @Override
        public boolean isThere() {
            return isThere;
        }

        @Override
        public boolean isSeen() {
            return isSeen;
        }
    }
}
