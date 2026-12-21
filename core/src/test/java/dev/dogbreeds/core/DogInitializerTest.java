package dev.dogbreeds.core;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.random.RandomGenerator;

public final class DogInitializerTest {
    private final BreedCatalog catalog = BreedCatalog.standard();
    private final DogInitializer initializer = new DogInitializer();

    public static void main(String[] args) {
        var tests = new DogInitializerTest();
        tests.everyCoatUsesItsOwnPool();
        tests.allPercentileRollsFollowTheSpecifiedRanges();
        tests.workingAadDrawsEachTraitIndependentlyFromAllBreeds();
        tests.aadCanDrawTheSameBreedAgain();
        tests.customCoatsHaveNoPool();
        tests.keepsSavedProfilesFromVersion020();
        tests.assignsPreviouslyTamedWolvesOnce();
        System.out.println("Dog core checks passed.");
    }

    private void everyCoatUsesItsOwnPool() {
        equal(24, catalog.sourceBreeds().size());
        for (WolfCoat coat : WolfCoat.values()) {
            equal(coat, WolfCoat.fromVanillaId(coat.vanillaId()));
            List<BreedCatalog.Breed> pool = catalog.poolFor(coat);
            for (int index = 1; index <= pool.size(); index++) {
                BreedCatalog.Breed expected = pool.get(index - 1);
                DogProfile dog = roll(coat, percent(4), percent(60), draw(pool, index));
                equal(false, dog.isAllAmericanDog());
                equal(expected.id(), dog.breedId());
                equal(expected.id(), dog.quirkSourceBreedId());
                equal(Map.of(PerkTier.COMPANION, expected.id(), PerkTier.SERVICE, expected.id()),
                        dog.perkSourceBreedIds());
                equal(expected.quirkId(), catalog.quirkId(dog));
                equal(expected.perkIds().get(PerkTier.COMPANION),
                        catalog.perkId(dog, PerkTier.COMPANION).orElseThrow());
                equal(true, catalog.perkId(dog, PerkTier.SERVICE).isEmpty());
            }
        }
    }

    private void allPercentileRollsFollowTheSpecifiedRanges() {
        List<BreedCatalog.Breed> sources = catalog.sourceBreeds();
        List<BreedCatalog.Breed> palePool = catalog.poolFor(WolfCoat.PALE);
        for (int aadRoll = 1; aadRoll <= 100; aadRoll++) {
            boolean aad = aadRoll <= 3;
            for (int roleRoll = 1; roleRoll <= 100; roleRoll++) {
                DogRole role = roleRoll < 60 ? DogRole.COMPANION
                        : roleRoll < 91 ? DogRole.SERVICE : DogRole.WORKING;
                Queue<Draw> expected = new ArrayDeque<>();
                expected.add(percent(aadRoll));
                expected.add(percent(roleRoll));
                expected.add(draw(aad ? sources : palePool, 1));
                if (aad) {
                    for (PerkTier tier : role.perkTiers()) {
                        expected.add(draw(sources, 1));
                    }
                }
                DogProfile dog = roll(WolfCoat.PALE, expected.toArray(Draw[]::new));
                equal(aad, dog.isAllAmericanDog());
                equal(role, dog.role());
                equal(role.perkTiers().size(), dog.perkSourceBreedIds().size());
            }
        }
    }

    private void workingAadDrawsEachTraitIndependentlyFromAllBreeds() {
        List<BreedCatalog.Breed> sources = catalog.sourceBreeds();
        DogProfile dog = roll(WolfCoat.SNOWY, percent(2), percent(96),
                draw(sources, indexOf("border_collie")), draw(sources, indexOf("poodle")),
                draw(sources, indexOf("husky")), draw(sources, indexOf("bernese_mountain_dog")));

        equal(DogProfile.ALL_AMERICAN_DOG_ID, dog.breedId());
        equal("border_collie", dog.quirkSourceBreedId());
        equal("agility_marathoner", catalog.quirkId(dog));
        equal(Map.of(PerkTier.COMPANION, "poodle", PerkTier.SERVICE, "husky",
                PerkTier.WORKING, "bernese_mountain_dog"), dog.perkSourceBreedIds());
        equal("water_breathing", catalog.perkId(dog, PerkTier.COMPANION).orElseThrow());
        equal(true, catalog.perkId(dog, PerkTier.SERVICE).isEmpty());
        equal(true, catalog.perkId(dog, PerkTier.WORKING).isEmpty());
        equal(dog, DogProfileCodec.decode(DogProfileCodec.encode(dog)));
    }

    private void aadCanDrawTheSameBreedAgain() {
        List<BreedCatalog.Breed> sources = catalog.sourceBreeds();
        Draw last = draw(sources, sources.size());
        DogProfile dog = roll(WolfCoat.SPOTTED, percent(3), percent(3), last, last);
        equal("great_pyrenees", dog.quirkSourceBreedId());
        equal(Map.of(PerkTier.COMPANION, "great_pyrenees"), dog.perkSourceBreedIds());
        equal("sleeping_guardian", catalog.perkId(dog, PerkTier.COMPANION).orElseThrow());
    }

    private void customCoatsHaveNoPool() {
        var random = new ScriptedRandom(percent(4), percent(59), draw(catalog.poolFor(WolfCoat.PALE), 1));
        equal(true, initializer.rollVanillaCoat("othermod:pale", random).isEmpty());
        DogProfile dog = initializer.rollVanillaCoat("minecraft:pale", random).orElseThrow();
        equal(true, random.draws.isEmpty());
        equal(dog, DogProfileCodec.decode(DogProfileCodec.encode(dog)));
    }

    private void keepsSavedProfilesFromVersion020() {
        String saved = "1|all_american_dog|WORKING|border_collie|poodle|husky|bernese_mountain_dog";
        DogProfile dog = DogProfileCodec.decode(saved);

        equal(DogProfile.ALL_AMERICAN_DOG_ID, dog.breedId());
        equal(DogRole.WORKING, dog.role());
        equal("border_collie", dog.quirkSourceBreedId());
        equal(Map.of(PerkTier.COMPANION, "poodle", PerkTier.SERVICE, "husky",
                PerkTier.WORKING, "bernese_mountain_dog"), dog.perkSourceBreedIds());
        equal(DogOrigin.UNKNOWN, dog.origin());
        equal(saved, DogProfileCodec.encode(dog));
    }

    private void assignsPreviouslyTamedWolvesOnce() {
        String coat = WolfCoat.PALE.vanillaId();
        var origin = DogOrigin.TAMED_BEFORE_DOGGO;
        var random = new ScriptedRandom(percent(4), percent(59), draw(catalog.poolFor(WolfCoat.PALE), 1));
        equal(true, initializer.initialize(coat, origin, false, false, random).isEmpty());
        equal(true, initializer.initialize(coat, origin, true, true, random).isEmpty());
        equal(true, initializer.initialize("othermod:pale", origin, true, false, random).isEmpty());
        DogProfile profile = initializer.initialize(coat, origin, true, false, random).orElseThrow();
        equal(catalog.poolFor(WolfCoat.PALE).getFirst().id(), profile.breedId());
        equal(origin, profile.origin());
        equal(true, initializer.assignmentMessage(profile).endsWith("Origin: Tamed before Doggo"));
        equal(true, random.draws.isEmpty());
        String saved = DogProfileCodec.encode(profile);
        equal(true, saved.startsWith("2|") && saved.endsWith("|TAMED_BEFORE_DOGGO"));
        equal(profile, DogProfileCodec.decode(saved));
        equal(true, initializer.initialize(coat, origin, true, !saved.isEmpty(), random).isEmpty());

        for (DogOrigin eventOrigin : List.of(DogOrigin.TAMED, DogOrigin.BORN)) {
            DogProfile eventProfile = profile.withOrigin(eventOrigin);
            equal(eventProfile, DogProfileCodec.decode(DogProfileCodec.encode(eventProfile)));
        }
    }

    private int indexOf(String breedId) {
        return catalog.sourceBreeds().indexOf(catalog.breed(breedId)) + 1;
    }

    private DogProfile roll(WolfCoat coat, Draw... draws) {
        var random = new ScriptedRandom(draws);
        DogProfile dog = initializer.roll(coat, random);
        equal(true, random.draws.isEmpty());
        return dog;
    }

    private static Draw percent(int value) {
        return new Draw(1, 101, value);
    }

    private static Draw draw(List<?> pool, int index) {
        return new Draw(1, pool.size() + 1, index);
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }

    private record Draw(int origin, int bound, int value) {}

    private static final class ScriptedRandom implements RandomGenerator {
        private final Queue<Draw> draws;

        private ScriptedRandom(Draw... draws) {
            this.draws = new ArrayDeque<>(List.of(draws));
        }

        @Override
        public int nextInt(int origin, int bound) {
            Draw draw = draws.remove();
            equal(draw.origin(), origin);
            equal(draw.bound(), bound);
            return draw.value();
        }

        @Override
        public long nextLong() {
            throw new AssertionError("Expected a bounded draw");
        }
    }
}
