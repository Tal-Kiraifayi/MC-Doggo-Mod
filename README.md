# MC Doggo Mod

MC Doggo Mod assigns 25 breeds, three roles, and trait sources to vanilla wolves in Minecraft Java Edition 1.21.1. Paper and NeoForge use the same Java core and breed catalog. Wolves keep their vanilla coats.

- [Playtest guide](docs/playtest.md) covers installation, connecting to a server, what to try, and how to report problems.
- [Breed planner](Minecraft%20Dog%20Breed%20Planner%20-%20Companion%20Perks.xlsx) is the editable table of coat pools, breed quirks, and perks.
- [Dog system specification](docs/dog-system.md) defines taming and puppy birth rolls, trait assignment, the six Companion perks, and the responsibilities of the shared core and platform adapters.
- [Vanilla wolf reference](VANILLA_WOLF_SPEC.md) documents Minecraft’s wolf mechanics and coat variants.

Taming a wolf or breeding a tamed puppy triggers a one-time roll. An All American Dog has a 3% chance, and the independent role roll is 1–59 Companion, 60–90 Service, or 91–100 Working. AAD gets an independent breed source for the quirk and each eligible perk tier. The owning player sees the new breed and role, and the assignment is saved on the wolf.

This build assigns and stores traits. Companion perk effects and quirk behavior are pending implementation. Service and Working perk definitions are open.

## Install

Use Minecraft Java Edition 1.21.1 and Java 21. Download the v0.2.0 JAR for your platform.

| Platform | JAR | Place it in |
| --- | --- | --- |
| Paper 1.21.1 | [Paper JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.2.0/mc-doggo-mod-paper-0.2.0.jar) | Server `plugins/` |
| NeoForge 21.1.268 or newer 21.1.x | [NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.2.0/mc-doggo-mod-neoforge-0.2.0.jar) | Instance or server `mods/` |

The core is included in each JAR. The 25-breed rules apply to new tames and puppy births. Earlier breed data has no migration into the new profile format.

MC Doggo Mod supports both server setups. There is no project-run public server. Choose [self-hosting on your computer](docs/playtest.md#self-host-on-your-computer) or [hosted multiplayer](docs/playtest.md#hosted-multiplayer).

## Build and check

Run `./gradlew build` on macOS/Linux or `.\gradlew.bat build` on Windows with Java 21. The installable JARs are in `paper/build/libs/` and `neoforge/build/libs/`.

For a check of just the Java core, run `./gradlew :core:check`. Each adapter uses the same entry point after confirming a successful tame or tamed puppy birth and checking for an existing saved profile.

```java
WolfCoat coat = WolfCoat.fromVanillaId("minecraft:pale");
DogProfile profile = new DogInitializer().roll(coat, RandomGenerator.getDefault());
```

The core types are in `dev.dogbreeds.core`. `DogProfileCodec` shares the saved profile format across adapters. Use `BreedCatalog.standard()` to resolve assigned traits. The bundled [breed catalog](core/src/main/resources/dev/dogbreeds/core/breeds.tsv) comes from the planner. A dash in a perk column represents an inactive slot with no perk defined yet.

## Work tracking

Following [Project Hallonia](https://github.com/Tal-Kiraifayi/Project-Hallonia), track work as Version → Epic → Feature → User Story → Task, Test, or Bug.
