package dev.dogbreeds.core;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Reports a saved profile that {@link DogProfileCodec#decode} rejects, once per wolf for the life of
 * this instance. It only reads: the stored value is never changed, removed or rerolled.
 * <p>
 * Not thread-safe. Each platform calls it from its server thread only (Paper's main thread, NeoForge's
 * server thread), so the set of already reported wolves needs no synchronization.
 */
public final class UnusableProfileReporter {
    private final Set<UUID> reported = new HashSet<>();

    /**
     * Warns through {@code warn} when {@code storedProfile} cannot be decoded and this wolf was not reported yet.
     * A null {@code storedProfile} means the wolf has no saved profile: nothing to check, no warning.
     */
    public void checkSavedProfile(UUID wolfId, String storedProfile, Consumer<String> warn) {
        if (storedProfile == null || reported.contains(wolfId)) {
            return;
        }
        try {
            DogProfileCodec.decode(storedProfile);
        } catch (IllegalArgumentException exception) {
            reported.add(wolfId);
            warn.accept("Wolf " + wolfId + ": Unusable Doggo profile (stored value retained): "
                    + exception.getMessage());
        }
    }
}
