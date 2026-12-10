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

    public String displayName() {
        return displayName;
    }
}
