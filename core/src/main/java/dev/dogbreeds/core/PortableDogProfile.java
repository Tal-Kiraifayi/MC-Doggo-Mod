package dev.dogbreeds.core;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Exchanges the saved profile through a namespaced tag that vanilla entity saves preserve. */
public final class PortableDogProfile {
    private static final String PREFIX = "mc_doggo_mod:profile=";

    private PortableDogProfile() {}

    /**
     * Copies a profile between the shared tag and native storage without replacing either on conflict.
     * Returns whether a profile or a profile marker already exists, even if the value is invalid.
     */
    public static boolean reconcile(Set<String> tags, boolean hasLocal, String local,
                                    Predicate<String> addTag, Consumer<String> saveLocal, Consumer<String> warn) {
        String portable = null;
        for (String tag : tags) {
            if (tag.startsWith(PREFIX)) {
                if (portable != null) {
                    warn.accept("Multiple portable Doggo profiles are present");
                    return true;
                }
                portable = tag.substring(PREFIX.length());
            }
        }
        if (portable == null && !hasLocal) {
            return false;
        }
        if ((hasLocal && local == null) || !valid(portable) || !valid(local)) {
            warn.accept("A saved Doggo profile is unreadable");
        } else if (portable == null) {
            if (!addTag.test(PREFIX + local)) {
                warn.accept("Could not add the portable Doggo profile tag");
            }
        } else if (!hasLocal) {
            saveLocal.accept(portable);
        } else if (!portable.equals(local)) {
            warn.accept("The native and portable Doggo profiles differ");
        }
        return true;
    }

    private static boolean valid(String profile) {
        if (profile == null) {
            return true;
        }
        try {
            DogProfileCodec.decode(profile);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
