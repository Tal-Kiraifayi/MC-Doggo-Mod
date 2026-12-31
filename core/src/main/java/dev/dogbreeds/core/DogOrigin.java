package dev.dogbreeds.core;

public enum DogOrigin {
    UNKNOWN("Unknown"),
    TAMED("Tamed with Doggo"),
    BORN("Born with Doggo"),
    TAMED_BEFORE_DOGGO("Tamed before Doggo");

    private final String displayName;

    DogOrigin(String displayName) {
        this.displayName = displayName;
    }

    /** Whether Doggo sees it happen, so that the time and the place are saved. */
    public boolean hasMoment() {
        return this == TAMED || this == BORN;
    }

    public String displayName() {
        return displayName;
    }
}
