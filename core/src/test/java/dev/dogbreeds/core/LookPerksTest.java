package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/** The rules of docs/dog-system.md for Sonic Bark and Cuddle Buddy, with the readings of docs/design/companion-perks.md. */
public final class LookPerksTest {
    private static final String SONIC_BARK = "1|husky|COMPANION|husky|husky";
    private static final String CUDDLE_BUDDY = "1|dalmatian|COMPANION|dalmatian|dalmatian";
    private static final long NOW = 10_000;
    private static final Bite.Place DOG = new Bite.Place(0, 64, 0);
    private static final PerkTargets.Facts UNSEEN = new PerkTargets.Facts(false, false, false, false, false);
    private static final PerkTargets.Facts NAMED = new PerkTargets.Facts(true, false, false, false, true);
    private static final PerkTargets.Facts LEASHED = new PerkTargets.Facts(false, true, false, false, true);
    private static final PerkTargets.Facts BEING_CURED = new PerkTargets.Facts(false, false, true, false, true);
    private static final PerkTargets.Facts CALM = new PerkTargets.Facts(false, false, false, true, true);

    // "When a hostile mob comes within four blocks and the perk is ready ... push the closest eligible hostile mob."
    @Test
    void theBarkPushesTheClosestHostileMobOnly() {
        var look = new FakeLook();
        var far = look.hostileAt(3, 64, 0);
        var near = look.hostileAt(0, 64, 2);
        LookPerks.look(SONIC_BARK, look);
        assertEquals(List.of(1.0), near.pushes);
        assertEquals(List.of(), far.pushes);
        assertEquals(1, look.barks);
    }

    @Test
    void fourBlocksIsADistanceInSpace() {
        var atTheEdge = new FakeLook();
        atTheEdge.hostileAt(0, 68, 0);
        LookPerks.look(SONIC_BARK, atTheEdge);
        assertEquals(1, atTheEdge.barks);

        for (Bite.Place tooFar : List.of(new Bite.Place(4.01, 64, 0), new Bite.Place(3, 66, 2))) {
            var look = new FakeLook();
            look.hostileAt(tooFar.x(), tooFar.y(), tooFar.z());
            LookPerks.look(SONIC_BARK, look);
            assertEquals(0, look.barks, tooFar.toString());
        }
    }

    // The owner's rulings of 2026-12-31 (docs/design/companion-perks.md, section 9). PerkTargetsTest has the rule itself.
    @Test
    void theBarkIgnoresAMobThatTheDogDoesNotSee() {
        assertEquals(List.of(1.0), pushesOfTheFartherOneWhenTheCloserOneIs(UNSEEN));
    }

    @Test
    void theBarkIgnoresANamedAMobOnALeadAndAZombieVillagerBeingCured() {
        for (var facts : List.of(NAMED, LEASHED, BEING_CURED)) {
            assertEquals(List.of(1.0), pushesOfTheFartherOneWhenTheCloserOneIs(facts), facts.toString());
        }
    }

    @Test
    void theBarkIgnoresACalmMobAndPushesOnceItIsNotCalm() {
        assertEquals(List.of(1.0), pushesOfTheFartherOneWhenTheCloserOneIs(CALM));
        var look = new FakeLook();
        var angry = look.hostileAt(0, 64, 2);
        LookPerks.look(SONIC_BARK, look);
        assertEquals(List.of(1.0), angry.pushes);
    }

    @Test
    void theBarkAsksWhetherTheDogSeesTheClosestMobFirstAndStopsAtTheFirstThatCounts() {
        var look = new FakeLook();
        var asked = new ArrayList<String>();
        look.hostileAt(0, 64, 3).facts = new PerkTargets.Facts(false, false, false, false, () -> asked.add("far") && true);
        look.hostileAt(0, 64, 2).facts = new PerkTargets.Facts(false, false, false, false, () -> asked.add("unseen") && false);
        look.hostileAt(0, 64, 1).facts = new PerkTargets.Facts(false, false, false, false, () -> asked.add("near") && true);
        LookPerks.look(SONIC_BARK, look);
        assertEquals(List.of("near"), asked);
    }

    @Test
    void theBarkAsksNoOneWhileItWaits() {
        var look = new FakeLook();
        look.lastBark = OptionalLong.of(NOW - 1);
        look.hostileAt(0, 64, 1).facts = new PerkTargets.Facts(false, false, false, false, () -> {
            throw new AssertionError("asked");
        });
        LookPerks.look(SONIC_BARK, look);
        assertEquals(0, look.barks);
    }

    @Test
    void theBarkWithNothingThatCountsKeepsItsWait() {
        var look = new FakeLook();
        look.hostileAt(0, 64, 2).facts = NAMED;
        LookPerks.look(SONIC_BARK, look);
        assertEquals(0, look.barks);
        assertEquals(OptionalLong.empty(), look.lastBark);
    }

    // "Use 600 game ticks."
    @Test
    void theBarkIsReadyAgainAfterSixHundredTicks() {
        assertEquals(0, barksWhenLastBarkWas(OptionalLong.of(NOW)));
        assertEquals(0, barksWhenLastBarkWas(OptionalLong.of(NOW - 599)));
        assertEquals(1, barksWhenLastBarkWas(OptionalLong.of(NOW - 600)));
    }

    // "Missing, unreadable, or later than now (a dog from another world): the bark is ready."
    @Test
    void theBarkIsReadyWithoutAUsableTime() {
        assertEquals(1, barksWhenLastBarkWas(OptionalLong.empty()));
        assertEquals(1, barksWhenLastBarkWas(OptionalLong.of(NOW + 1)));
        assertEquals(1, barksWhenLastBarkWas(OptionalLong.of(Long.MIN_VALUE)));
        assertEquals(1, barksWhenLastBarkWas(OptionalLong.of(Long.MAX_VALUE)));
    }

    // "Start the per-dog cooldown only when the perk fires."
    @Test
    void theWaitStartsWithTheBarkAndOnlyThen() {
        var quiet = new FakeLook();
        LookPerks.look(SONIC_BARK, quiet);
        assertEquals(OptionalLong.empty(), quiet.lastBark);

        var barking = new FakeLook();
        barking.hostileAt(1, 64, 0);
        LookPerks.look(SONIC_BARK, barking);
        assertEquals(OptionalLong.of(NOW), barking.lastBark);
    }

    // The search is the costly part: docs/design/companion-perks.md, section 5.
    @Test
    void aWaitingDogDoesNotSearch() {
        var look = new FakeLook();
        look.lastBark = OptionalLong.of(NOW - 1);
        LookPerks.look(SONIC_BARK, look);
        assertEquals(0, look.searches);
    }

    // "While the dog and owner are within four blocks ... provide Regeneration I to both."
    @Test
    void cuddlingStartsRegenerationForDogAndOwner() {
        var look = new FakeLook();
        look.owner = Optional.of(new Bite.Place(4, 64, 0));
        LookPerks.look(CUDDLE_BUDDY, look);
        for (FakePatient patient : look.both) {
            assertEquals(1, patient.level);
            assertEquals(50, patient.left);
        }
    }

    @Test
    void noCuddlingFurtherApartOrWithoutTheOwner() {
        for (Optional<Bite.Place> owner : List.of(Optional.of(new Bite.Place(4.01, 64, 0)),
                Optional.of(new Bite.Place(3, 66, 2)), Optional.<Bite.Place>empty())) {
            var look = new FakeLook();
            look.owner = owner;
            LookPerks.look(CUDDLE_BUDDY, look);
            look.both.forEach(patient -> assertEquals(0, patient.level, owner.toString()));
        }
    }

    // "Keep the effective cadence at Regeneration I with multiple dogs nearby." The game heals when the time left is a
    // multiple of 50, and then takes one tick off.
    @Test
    void anyNumberOfDogsHealsAtThePaceOfTheGame() {
        for (int dogs : new int[] {1, 2, 5}) {
            var look = new FakeLook();
            look.owner = Optional.of(DOG);
            var owner = look.both.getLast();
            int heals = 0;
            for (int tick = 0; tick < 1000; tick++) {
                for (int dog = 0; dog < dogs; dog++) {
                    if ((tick + 3 * dog) % 10 == 0) {
                        LookPerks.look(CUDDLE_BUDDY, look);
                    }
                }
                heals += owner.tickHeals() ? 1 : 0;
            }
            assertEquals(20, heals, dogs + " dogs");
        }
    }

    // "Let the effect expire when the dog and owner separate."
    @Test
    void theEffectIsNeverLongerThanAHundredTicks() {
        var look = new FakeLook();
        look.owner = Optional.of(DOG);
        var patient = look.both.getFirst();
        for (int left = 0; left <= 50; left++) {
            patient.level = 1;
            patient.left = left;
            LookPerks.look(CUDDLE_BUDDY, look);
            assertEquals(left + 50, patient.left);
        }
    }

    // "Leave stronger regeneration in control." The same for a longer one.
    @Test
    void aStrongerOrLongerRegenerationStays() {
        var look = new FakeLook();
        look.owner = Optional.of(DOG);
        var stronger = look.both.getFirst();
        stronger.level = 2;
        stronger.left = 10;
        var longer = look.both.getLast();
        longer.level = 1;
        longer.left = 51;
        LookPerks.look(CUDDLE_BUDDY, look);
        assertEquals(10, stronger.left);
        assertEquals(2, stronger.level);
        assertEquals(51, longer.left);
    }

    @Test
    void eachPerkDoesItsOwnWorkOnly() {
        var look = new FakeLook();
        look.owner = Optional.of(DOG);
        look.hostileAt(1, 64, 0);
        LookPerks.look(CUDDLE_BUDDY, look);
        assertEquals(0, look.barks);

        var other = new FakeLook();
        other.owner = Optional.of(DOG);
        other.hostileAt(1, 64, 0);
        LookPerks.look(SONIC_BARK, other);
        assertEquals(0, other.both.getFirst().level);
    }

    @Test
    void onlyDogsWithOneOfThesePerksNeedLooks() {
        assertTrue(LookPerks.needLooks(SONIC_BARK));
        assertTrue(LookPerks.needLooks(CUDDLE_BUDDY));
        assertTrue(LookPerks.needLooks("1|all_american_dog|WORKING|mastiff|husky|mastiff|mastiff"));
        for (String saved : Arrays.asList(null, "", "1|husky", "1|mastiff|COMPANION|mastiff|mastiff",
                "1|border_collie|COMPANION|border_collie|border_collie")) {
            assertFalse(LookPerks.needLooks(saved), "saved " + saved);
        }
    }

    /** The closer mob has these facts; the one three blocks away is an ordinary hostile mob. */
    private static List<Double> pushesOfTheFartherOneWhenTheCloserOneIs(PerkTargets.Facts facts) {
        var look = new FakeLook();
        look.hostileAt(0, 64, 1).facts = facts;
        var farther = look.hostileAt(3, 64, 0);
        LookPerks.look(SONIC_BARK, look);
        return farther.pushes;
    }

    private static int barksWhenLastBarkWas(OptionalLong last) {
        var look = new FakeLook();
        look.lastBark = last;
        look.hostileAt(1, 64, 0);
        LookPerks.look(SONIC_BARK, look);
        return look.barks;
    }

    private static final class FakeLook implements Look {
        private final List<FakeHostile> hostiles = new ArrayList<>();
        private final List<FakePatient> both = List.of(new FakePatient(), new FakePatient());
        private Optional<Bite.Place> owner = Optional.empty();
        private OptionalLong lastBark = OptionalLong.empty();
        private int barks;
        private int searches;

        private FakeHostile hostileAt(double x, double y, double z) {
            var hostile = new FakeHostile(new Bite.Place(x, y, z));
            hostiles.add(hostile);
            return hostile;
        }

        @Override
        public Bite.Place dog() {
            return DOG;
        }

        @Override
        public Optional<Bite.Place> owner() {
            return owner;
        }

        @Override
        public long gameTime() {
            return NOW;
        }

        @Override
        public OptionalLong lastBark() {
            return lastBark;
        }

        @Override
        public void saveBark(long gameTime) {
            lastBark = OptionalLong.of(gameTime);
        }

        /** All of them, as the contract allows. */
        @Override
        public List<Hostile> hostilesAround(double blocks) {
            searches++;
            return List.copyOf(hostiles);
        }

        @Override
        public void playBark() {
            barks++;
        }

        @Override
        public List<Patient> dogAndOwner() {
            return List.copyOf(both);
        }
    }

    private static final class FakeHostile implements Look.Hostile {
        private final Bite.Place place;
        private final List<Double> pushes = new ArrayList<>();
        private PerkTargets.Facts facts = PerkTargets.Facts.ORDINARY;

        private FakeHostile(Bite.Place place) {
            this.place = place;
        }

        @Override
        public Bite.Place place() {
            return place;
        }

        @Override
        public PerkTargets.Facts facts() {
            return facts;
        }

        @Override
        public void pushAwayFromDog(double strength) {
            pushes.add(strength);
        }
    }

    private static final class FakePatient implements Look.Patient {
        private int level;
        private int left;

        @Override
        public int regenerationLevel() {
            return level;
        }

        @Override
        public int regenerationTicksLeft() {
            return left;
        }

        @Override
        public void regenerate(int ticks) {
            level = 1;
            left = ticks;
        }

        /** One tick of the game's effect: MobEffectInstance.tickServer and RegenerationMobEffect. */
        private boolean tickHeals() {
            boolean heals = left > 0 && left % 50 == 0;
            left = Math.max(0, left - 1);
            level = left == 0 ? 0 : level;
            return heals;
        }
    }
}
