package dev.dogbreeds.core;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The quirks of all loaded dogs of one running server: docs/design/quirks.md. A dog gets a look about once a second. Only a
 * dog that is in the middle of its quirk, or swims and may start one at the shore, costs something in every tick.
 * <p>
 * Not thread-safe. Each platform calls it from its server thread only.
 */
public final class DogQuirks {
    private static final double OWNER_RANGE = 16;
    /** Between the starts of two dogs of one owner. */
    private static final int NEXT_DOG_TICKS = 400;
    /** With the interval of {@link LookRound}, one look at each dog in 20 ticks. */
    private static final int ROUND_TICKS = 2;
    /** Between two looks at the next steps of a dog that walks. */
    private static final int STEP_TICKS = 2;
    /** About a megabyte or two. Players can breed dogs without end. */
    static final int MOST_MEMORIES = 10_000;

    private final LookRound<Performer> round = new LookRound<>();
    /** By {@link QuirkDog#animal}, and not by ID: a dog that the game refuses must not push out the one it has. */
    private final Map<Object, Performer> loaded = new HashMap<>();
    /** Kept when a dog is unloaded: its owner goes away and comes back. The dog that came longest ago makes room. */
    private final Map<UUID, QuirkMemory> memories = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, QuirkMemory> eldest) {
            return size() > MOST_MEMORIES;
        }
    };
    private final Map<UUID, Long> lastStartByOwner = new HashMap<>();
    private final Set<Performer> swimmers = new LinkedHashSet<>();
    private final Map<Performer, QuirkAct> acts = new LinkedHashMap<>();
    private long now;

    /**
     * Call this for every dog that comes into the world or gets its profile.
     *
     * @param savedProfile may be missing or unreadable: then the dog has no quirk
     */
    public void add(String savedProfile, QuirkDog dog) {
        KnownProfile.read(savedProfile).map(DogTraits::idsOf).map(Quirks.ALL::of).orElse(List.of()).forEach(quirk -> {
            var memory = memories.computeIfAbsent(dog.id(), unused -> new QuirkMemory(now));
            var performer = new Performer(dog, quirk, memory, now);
            var former = loaded.put(dog.animal(), performer);
            if (former != null) {
                leave(former);
            }
            round.add(performer);
        });
    }

    /** Call this once in each tick. */
    public void tick() {
        now++;
        List.copyOf(acts.keySet()).forEach(this::goOn);
        List.copyOf(swimmers).forEach(this::lookForTheShore);
        if (now % ROUND_TICKS == 0) {
            round.next().forEach(this::look);
        }
    }

    /** Ends what the dogs are doing, for a server or plugin that stops. */
    public void stop() {
        List.copyOf(acts.keySet()).forEach(this::endEarly);
    }

    private void goOn(Performer performer) {
        var dog = performer.dog();
        var owner = dog.isGone() || !dog.isAwake() || !dog.isFree() ? Optional.<QuirkDog.Owner>empty() : ownerNear(dog);
        if (owner.isEmpty()) {
            endEarly(performer);
            return;
        }
        if (now % STEP_TICKS == 0) {
            SafeGround.stopBeforeNewDanger(dog);
        }
        if (!acts.get(performer).goOn(dog, owner.get())) {
            acts.remove(performer);
            dog.end();
        }
    }

    private void endEarly(Performer performer) {
        var act = acts.remove(performer);
        if (act != null) {
            act.cutShort(performer.dog());
            performer.dog().end();
        }
    }

    private static Optional<QuirkDog.Owner> ownerNear(QuirkDog dog) {
        return dog.owner().filter(owner -> isNear(dog, owner));
    }

    private static boolean isNear(QuirkDog dog, QuirkDog.Owner owner) {
        return owner.place().distanceTo(dog.place()) <= OWNER_RANGE;
    }

    private void lookForTheShore(Performer performer) {
        var dog = performer.dog();
        if (dog.isGone() || !dog.isAwake()) {
            swimmers.remove(performer);
        } else if (!dog.isInWater() && dog.isOnGround()) {
            swimmers.remove(performer);
            ownerNear(dog).ifPresent(owner -> startIfDue(performer, owner));
        }
    }

    private void look(Performer performer) {
        var dog = performer.dog();
        if (dog.isGone()) {
            leave(performer);
            loaded.remove(dog.animal(), performer);
            return;
        }
        if (!dog.isAwake()) {
            performer.memory().loseOwner();
            return;
        }
        if (performer.memory().isOlderThan(performer.cameAt())) {
            performer.memory().loseOwner();
        }
        var owner = dog.owner();
        boolean isNear = owner.filter(there -> isNear(dog, there)).isPresent();
        performer.memory().notice(owner, isNear, now);
        if (performer.quirk().countsSnow()) {
            performer.memory().noticeSnow(dog.isInSnow(), now);
        }
        if (!isNear || acts.containsKey(performer)) {
            return;
        }
        if (!performer.quirk().startsAtTheShore()) {
            startIfDue(performer, owner.get());
        } else if (dog.isInWater() && performer.hasWaited(now)) {
            swimmers.add(performer);
        }
    }

    private void leave(Performer performer) {
        endEarly(performer);
        swimmers.remove(performer);
        round.remove(performer);
    }

    private void startIfDue(Performer performer, QuirkDog.Owner owner) {
        var dog = performer.dog();
        if (!performer.hasWaited(now) || !dog.isFree() || dog.isInWater() || !dog.isOnGround()) {
            return;
        }
        performer.quirk().trigger().due(dog, owner, performer.memory(), now)
                .filter(act -> now - lastStartByOwner.getOrDefault(owner.id(), QuirkMemory.NEVER) >= NEXT_DOG_TICKS)
                .ifPresent(act -> {
                    lastStartByOwner.put(owner.id(), now);
                    performer.memory().start(dog.sunClock(), now);
                    acts.put(performer, act);
                    dog.begin();
                    goOn(performer);
                });
    }

    /** @param cameAt when this dog was loaded or got its profile. Its memory may be older. */
    private record Performer(QuirkDog dog, Quirk quirk, QuirkMemory memory, long cameAt) {
        private boolean hasWaited(long now) {
            return memory.sinceLastStart(now) >= quirk.waitTicks();
        }
    }
}
