# MC Doggo Mod

MC Doggo Mod assigns 25 breeds, three roles, and trait sources to vanilla wolves in Minecraft Java Edition 26.3. Paper and NeoForge use the same Java core and breed catalog. Wolves keep their vanilla coats.

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

<!-- verified-versions -->
**Verified on** · Minecraft 26.3, Paper build 273, NeoForge 26.3.0.119, Java 25 (2026-12-29)
<!-- verified-versions -->

- [Playtest guide](docs/playtest.md) covers installation, connecting to a server, what to try, and how to report problems.
- [Breed planner](docs/design/Minecraft%20Dog%20Breed%20Planner%20-%20Companion%20Perks.xlsx) is the editable table of coat pools, breed quirks, and perks.
- [Dog system specification](docs/dog-system.md) defines taming and puppy birth rolls, trait assignment, the six Companion perks, and the responsibilities of the shared core and platform adapters.
- [Vanilla wolf reference](VANILLA_WOLF_SPEC.md) documents the original 1.21.1 reference for wolf mechanics and coat variants.

Taming a wolf or breeding a tamed puppy triggers a one-time roll. An All American Dog has a 3% chance, and the independent role roll is 1–59 Companion, 60–90 Service, or 91–100 Working. AAD gets an independent breed source for the quirk and each eligible perk tier. The owning player sees the new breed and role, and the assignment is saved on the wolf.

Wolves tamed before Doggo are assigned on their next load and the announcement says `Origin: Tamed before Doggo`. This build assigns and stores traits, and the Bring It perk works: the owner of a dog that has it sneaks and uses the dog with an empty main hand to open two storage slots. A dog tag (name tag and ink sac) on your own dog shows everybody who it is. To read all of it, look at the dog, sneak and press the swap-hands key (F) with both hands empty; shears take the tag off. Anybody beside a tagged dog can read the coordinates where it was born or tamed. No player has tested the dog tag yet. The other five Companion perks (Ankle Biter, Sleeping Guardian, Sonic Bark, Cuddle Buddy and Water Dog) work by themselves, as the [dog system](docs/dog-system.md) describes them. Each dog also has one of six quirks, small scenes without any advantage ([what each does](docs/dog-system.md#quirks)). These five perks and the quirks are in builds from `main`, not in v0.4.0. They passed their server checks on both platforms. An AI agent played them on Paper on 2027-01-01, one step only partly, and one fault was found and mended; nobody has played them on NeoForge yet, and no person on either ([results](docs/playtest.md#perks-and-quirks-on-paper-an-ai-agents-play-2027-01-01)). Service and Working perk definitions are open.

## Install

Use Minecraft Java Edition 26.3 and Java 25. Download the v0.4.0 prerelease JAR for your platform. [Release notes](docs/release-notes/v0.4.0.md)

| Platform | JAR | Place it in |
| --- | --- | --- |
| Paper 26.3 (built against build 273) | [Paper JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.4.0/mc-doggo-mod-paper-0.4.0.jar) | Server `plugins/` |
| NeoForge 26.3.0.119 or later 26.3.x | [NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.4.0/mc-doggo-mod-neoforge-0.4.0.jar) | Instance or server `mods/` |

The core is included in each JAR. The 25-breed rules apply to new tames, puppy births and wolves tamed before Doggo. Existing profiles keep their data when upgraded, including NeoForge v0.2.0 profiles, and dogs keep their profile and Bring It items when a stopped world is moved between Paper and NeoForge ([how](docs/dog-system.md#platform-integration)). Back up the world first: going back to v0.3.0 has not been tested. Use a copy of your world when upgrading Minecraft. [v0.2.0 downloads for Minecraft 1.21.1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/tag/v0.2.0)

**Upgrading from Fabric v0.1.0 or v0.2.0?** Fabric Doggo data does not carry over to Paper or NeoForge. The vanilla wolves stay. [Save compatibility](docs/decisions/0005-save-format-and-migration.md#retired-fabric-builds)

MC Doggo Mod supports both server setups. There is no project-run public server. Choose [self-hosting on your computer](docs/playtest.md#self-host-on-your-computer) or [hosted multiplayer](docs/playtest.md#hosted-multiplayer).

## Build and check

Run `./gradlew build` on macOS/Linux or `.\gradlew.bat build` on Windows with Java 25. The installable JARs are in `paper/build/libs/` and `neoforge/build/libs/`. The project targets the shared Lab N version on `main`. [Version policy](docs/decisions/0002-minecraft-version.md)

For a check of just the Java core, run `./gradlew :core:test`. The core checks are JUnit 5 (Jupiter) tests, one method per case, each reported on its own; the build fails if a case fails or if no test is found. The expected number of cases is stated once, as `expectedCoreTests` in `core/build.gradle`; the build fails when fewer ran (a deleted case or deleted test source), so adding a case means raising it. `./gradlew build` also runs the same tests against the Paper JAR and the NeoForge JAR (`:core:testPaperJar`, `:core:testNeoForgeJar`), with only that JAR providing the core classes, so a class or resource missing from a shipped JAR fails; the release workflow runs both before it uploads. `core/build.sh` builds the core JAR with plain `javac` and does not run any tests. Each adapter uses the same entry point after confirming a successful tame or tamed puppy birth and checking for an existing saved profile.

```java
WolfCoat coat = WolfCoat.fromVanillaId("minecraft:pale");
DogProfile profile = new DogInitializer().roll(coat, RandomGenerator.getDefault());
```

The core types are in `dev.dogbreeds.core`. `DogProfileCodec` shares the saved profile format across adapters. Use `BreedCatalog.standard()` to resolve assigned traits. The bundled [breed catalog](core/src/main/resources/dev/dogbreeds/core/breeds.tsv) comes from the planner. A dash in a perk column represents an inactive slot with no perk defined yet.

### Dependency verification

Dependency verification is active ([issue #25](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/25)): `gradle/verification-metadata.xml` holds a SHA-256 for every downloaded artifact, and a mismatch fails the build. The workflow `.github/workflows/write-verification-metadata.yml` produces the file with `./gradlew --write-verification-metadata sha256 build` on clean GitHub runners with no dependency cache, and uploads it as an artifact. It runs two passes: a Linux pass, then a Windows pass that starts from the Linux file and adds the Windows-only artifacts (for example LWJGL natives) that a Windows build resolves; a Linux-only file would fail a Windows build. The Windows pass fails if it removes or alters any Linux entry, and lists the entries it adds. Commit the combined file as Gradle writes it, without converting line endings (the repository has no `.gitattributes` entry for `*.xml`).

A person reviews the file before it is committed: read the distinct group list the run prints, and compare it with the dependencies the build files declare (plugins, `paper-api`, `neoforge`, JUnit); investigate any group you cannot account for. When a dependency changes, rerun the workflow, review the diff to the file, and commit it with the change. Dependabot's Gradle pull requests will fail until the file is updated for them.

The `verify-strict` job runs on Ubuntu and Windows with an empty Gradle user home and no caches: `--dependency-verification strict --no-build-cache --rerun-tasks build :core:testPaperJar :core:testNeoForgeJar`. It fails unless both jar test tasks actually executed and the committed file is unchanged. That proves the committed file is complete and correct for a clean build on those two systems. It does not prove where each artifact came from: the file records what the repositories served on the day it was written. It does not cover Mojang files downloaded outside Gradle's dependency resolution, or macOS (the README names macOS as a build platform, but CI and release do not build on it; it would need a third pass).

The workflow is started by hand only (`workflow_dispatch`). While it was under review it also ran on pushes to its own branch; that trigger is removed, so the strict clean-machine jobs run only when someone starts the workflow. Every ordinary build, CI included, still verifies its downloads against the file.

## Licence

Code is under the [MIT licence](LICENSE). Documentation and data (the documents in `docs/`, the [breed catalog](core/src/main/resources/dev/dogbreeds/core/breeds.tsv) and the breed planner) are under [CC BY 4.0](LICENSE-docs). [ADR 0009](docs/decisions/0009-licence.md)

## Work tracking

Following [Project Hallonia](https://github.com/Tal-Kiraifayi/Project-Hallonia), track work as Version → Epic → Feature → User Story → Task, Test, or Bug.
