package dev.dogbreeds.core;

/** What a platform knows of a dog that wears a tag. Each part can be null, and the saved texts can be unreadable. */
public record DogTagFacts(String dogName, String ownerName, String savedProfile, String savedOriginMoment) {}
