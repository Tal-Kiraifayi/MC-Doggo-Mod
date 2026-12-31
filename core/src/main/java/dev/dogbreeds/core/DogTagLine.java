package dev.dogbreeds.core;

/** The two lines that take turns while a player looks at a dog with a tag. Together they are too wide for one. */
public enum DogTagLine {
    NAME_AND_OWNER, BREED_AND_TRAITS;

    DogTagLine other() {
        return this == NAME_AND_OWNER ? BREED_AND_TRAITS : NAME_AND_OWNER;
    }
}
