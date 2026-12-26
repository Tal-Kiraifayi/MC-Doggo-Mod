package dev.dogbreeds.core;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Pins the text the adapters show on the action bar when a dog is assigned (DOG-TEST-3).
 * docs/dog-system.md (section "Initialize a dog") specifies only the origin line, `Origin: Tamed before Doggo`.
 * It does not state the base wording ("Dog breed <breed> (<role>)") or the separator, so those
 * pin today's behaviour, not specified. Delivery to the action bar is a manual playtest case.
 */
public final class AssignmentMessageTest {
    private static final String ORIGIN_SEPARATOR = " \u00b7 Origin: ";

    private final DogInitializer initializer = new DogInitializer();

    @Test
    void ordinaryBreedNamesTheBreedAndRole() {
        equal("Dog breed Husky (Companion)", initializer.assignmentMessage(profile("husky", DogRole.COMPANION)));
    }

    @Test
    void allAmericanDogIsNamedInPlaceOfABreed() {
        DogProfile dog = new DogProfile(DogProfile.ALL_AMERICAN_DOG_ID, DogRole.SERVICE, "poodle",
                Map.of(PerkTier.COMPANION, "husky", PerkTier.SERVICE, "border_collie"));
        equal("Dog breed All American Dog (Service)", initializer.assignmentMessage(dog));
    }

    @Test
    void everyRoleHasItsExpectedText() {
        var expected = new EnumMap<DogRole, String>(DogRole.class);
        expected.put(DogRole.COMPANION, "Dog breed Husky (Companion)");
        expected.put(DogRole.SERVICE, "Dog breed Husky (Service)");
        expected.put(DogRole.WORKING, "Dog breed Husky (Working)");

        equal(EnumSet.allOf(DogRole.class), expected.keySet());
        for (DogRole role : DogRole.values()) {
            equal(expected.get(role), initializer.assignmentMessage(profile("husky", role)));
        }
    }

    @Test
    // "Origin: Tamed before Doggo" comes from the spec (docs/dog-system.md, section "Initialize a dog");
    // the base text and the " \u00b7 " separator are today's behaviour.
    void originSuffixFollowsTheBreedAndRoleOnlyForDogsTamedBeforeDoggo() {
        DogProfile dog = profile("border_collie", DogRole.WORKING);
        equal("Dog breed Border Collie (Working)" + ORIGIN_SEPARATOR + "Tamed before Doggo",
                initializer.assignmentMessage(dog.withOrigin(DogOrigin.TAMED_BEFORE_DOGGO)));
        for (DogOrigin origin : new DogOrigin[] {DogOrigin.UNKNOWN, DogOrigin.TAMED, DogOrigin.BORN}) {
            equal("Dog breed Border Collie (Working)", initializer.assignmentMessage(dog.withOrigin(origin)));
        }
    }

    private static DogProfile profile(String breedId, DogRole role) {
        var perkSources = new EnumMap<PerkTier, String>(PerkTier.class);
        for (PerkTier tier : role.perkTiers()) {
            perkSources.put(tier, breedId);
        }
        return new DogProfile(breedId, role, breedId, perkSources);
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
