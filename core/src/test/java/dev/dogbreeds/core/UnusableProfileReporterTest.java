package dev.dogbreeds.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

public final class UnusableProfileReporterTest {
    private static final String USABLE = "1|a|COMPANION|a|a";
    private final UnusableProfileReporter reporter = new UnusableProfileReporter();
    private final List<String> warnings = new ArrayList<>();
    private final UUID wolf = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static String expected(UUID id, String reason) {
        return "Wolf " + id + ": Unusable Doggo profile (stored value retained): " + reason;
    }

    @Test
    void unknownVersionWarnsWithUuidAndReason() {
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        assertEquals(List.of(expected(wolf, "Unknown dog profile format")), warnings);
    }

    @Test
    void wrongSlotCountWarnsWithUuidAndReason() {
        reporter.checkSavedProfile(wolf, "1|a|COMPANION|a", warnings::add);
        assertEquals(List.of(expected(wolf, "Dog profile slots do not match its role")), warnings);
    }

    @Test
    void malformedRoleFieldWarnsWithUuidAndCodecReason() {
        String stored = "1|a|NOT_A_ROLE|a|a";
        String reason = rejectionReason(stored);
        reporter.checkSavedProfile(wolf, stored, warnings::add);
        assertEquals(List.of(expected(wolf, reason)), warnings);
    }

    // Rule: DOG-SAVE-1 (a stored value that cannot be used is reported, once per wolf per run, on the same line).
    // Catches: a non-text value under the profile key stays silent, or is reported more than once.
    @Test
    void nonTextProfileWarnsOnceWithTheSameLineFormat() {
        reporter.checkNonTextProfile(wolf, warnings::add);
        reporter.checkNonTextProfile(wolf, warnings::add);
        assertEquals(List.of(expected(wolf, "Saved profile is not text")), warnings);
    }

    @Test
    void aWolfAlreadyReportedAsUnusableIsNotReportedAgainAsNonText() {
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        reporter.checkNonTextProfile(wolf, warnings::add);
        assertEquals(1, warnings.size());
    }

    @Test
    void usableProfileGivesNoWarning() {
        reporter.checkSavedProfile(wolf, USABLE, warnings::add);
        assertEquals(List.of(), warnings);
    }

    @Test
    void sameWolfIsReportedOnlyOncePerRun() {
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        assertEquals(1, warnings.size());
    }

    @Test
    void differentWolfWithBadProfileWarnsAgain() {
        UUID other = UUID.fromString("00000000-0000-0000-0000-000000000002");
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        reporter.checkSavedProfile(other, "9|a|COMPANION|a|a", warnings::add);
        assertEquals(List.of(expected(wolf, "Unknown dog profile format"),
                expected(other, "Unknown dog profile format")), warnings);
    }

    @Test
    void nullStoredProfileMeansNoSavedProfileAndGivesNoWarning() {
        reporter.checkSavedProfile(wolf, null, warnings::add);
        assertEquals(List.of(), warnings);
    }

    @Test
    void newReporterForANewRunWarnsAgainForTheSameWolf() {
        reporter.checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        new UnusableProfileReporter().checkSavedProfile(wolf, "9|a|COMPANION|a|a", warnings::add);
        assertEquals(2, warnings.size());
    }

    @Test
    void checkOnlyReadsTheStoredStringAndDoesNotRepairIt() {
        // A String is immutable and the method returns nothing, so the only effects it can have are the
        // warning and its own set. What can be pinned: the stored text still decodes to the same rejection.
        String stored = "9|a|COMPANION|a|a";
        reporter.checkSavedProfile(wolf, stored, warnings::add);
        assertEquals("9|a|COMPANION|a|a", stored);
        assertEquals("Unknown dog profile format", rejectionReason(stored));
        assertEquals(1, warnings.size());
    }

    private static String rejectionReason(String stored) {
        try {
            DogProfileCodec.decode(stored);
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }
        throw new AssertionError("Expected the codec to reject " + stored);
    }
}
