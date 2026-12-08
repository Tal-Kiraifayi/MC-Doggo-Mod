# Known issues: bugs and technical debt

Everything known to be wrong or owed in MC Doggo Mod, in one place, so nothing is left behind unrecorded.

**Rule:** a bug, a failing or flaky check, an untested path, or a piece of technical debt is added here in the same change that finds it. It is closed here in the same change that fixes it, naming the fixing pull request or commit. A closed row stays, so the history is kept. Severity: High (wrong for the player, a legal or security exposure, or a check we can't trust), Medium (wrong in a rare case, or debt that slows each change), Low. Status: Open, Confirmed, Hypothesis, Tested, Verified, Closed.

Seeded 2026-12-08 from the owner's review of the repository (written against v0.2.0), re-checked against main at 60a8e8c, and from that day's v0.3.0 Paper playtest ([playtest results](playtest-results.md)). The team keeps it current from here.

## Bugs and untested behaviour

| ID | What is wrong or unknown | Severity | Status | Where it is handled |
|---|---|---|---|---|
| DOG-TEST-1 | NeoForge v0.3.0 has not been playtested: taming, puppy birth and restart persistence are passed on Paper only. | High | Open | [playtest-results.md](playtest-results.md), row `v0.3.0-main` |
| DOG-TEST-2 | The dev/26.4 preview (Paper 26.4 build 50 alpha, NeoForge 26.4.0.0-beta) has CI only, no playtest. | Medium | Open | Branch `dev/26.4` |
| DOG-Q-1 | A puppy's breed is rolled from the puppy's own coat pool, not from its parents: a Labrador Retriever and a Samoyed had an American Eskimo Dog and a Havanese. The code does this on purpose (`DogInitializer.roll` is shared by taming and birth). Whether puppies should inherit from their parents is a product decision. | Medium | Open, owner to rule | Breed model decision record |
| DOG-Q-2 | A Companion profile has 5 fields and a Service profile 6. | — | Closed: by design. Perk slots follow the role's tiers (`DogProfileCodec`, `DogRole.perkTiers`) | Closed 2026-12-08 |
| DOG-TEST-3 | The breed and role announcement is shown in the action bar only and is not logged, so a check can't read it; the first litter's announcement in the playtest was not captured. | Low | Open | — |

## Licensing and IP

| ID | Issue | Severity | Status |
|---|---|---|---|
| IP1 | 9 third-party screenshots (`docs/assets/vanilla-wolves/*.png`) are committed with no licence to do so. Replace them with the project's own screenshots or link to the source instead. Whether to purge them from history is the owner's call. | High | Open, owner to decide |
| D2 | The repository has no licence, so others have no right to use the code or textures. | High | Open, owner to decide |
| IP2 | No "not an official Minecraft product" disclaimer in the README. | Medium | Open |
| IP3 | The breed textures look original (no identical pixels against vanilla), but their origin is not recorded. | Low | Open |

## Release, repository and security

| ID | Issue | Severity | Status |
|---|---|---|---|
| SEC-1 | Secret scanning and push protection are off. | High | Open, owner to switch on |
| SEC-2 | `main` has no branch protection or ruleset; anything can be pushed to it directly. | Medium | Open, owner to decide |
| SEC-3 | Messages that start "Claude Code via Tal" are treated as approved by the owner. That trust rests on the prefix alone: anyone or anything that can type into the session can use it. Keep such messages to findings, results and relayed decisions, and never to secrets, approvals or releases. | Medium | Open (accepted working practice, written down) |
| D6 | Release v0.1.0 was uploaded by hand, has no build provenance, and its checksum differs from a local build. v0.3.0 and later are built and attested by CI. | Low | Open: mark v0.1.0 as untraceable in its notes, or withdraw it |
| D8 | The working copy lives in a cloud-synced folder, where git data and build tools can be left as online-only placeholders. | Medium | Open |

## Technical debt

From the review of v0.2.0, re-checked against main at 60a8e8c.

| ID | Debt | Severity | Status |
|---|---|---|---|
| R1 | Tests are thin: `DogInitializerTest` and `NeoForgeProfileUpgradeTest` only. No unit test for `DogProfileCodec` (round trip, wrong field count, unknown version), `BreedCatalog` loading, or the Paper adapter. | Medium | Open (was High: no tests at all) |
| R6 | Magic numbers in the roll: the 3% All American Dog chance and the 1 to 100 rolls are inline in `DogInitializer`. Name them, or move them into the breed table. | Low | Open |
| R2 | An unknown saved breed id silently cleared the breed. | — | Closed: the Paper adapter keeps any saved profile and never re-rolls it; `DogProfileCodec.decode` and `BreedCatalog.breed` fail loudly. Verified at 60a8e8c |
| R3 | Quirks split between enum data and branches in the mixin. | — | Closed: breeds, quirks and perks come from one table, `breeds.tsv`. Verified at 60a8e8c |
| R4 | The domain enum imported Minecraft types. | — | Closed: `core` has no game imports. Verified at 60a8e8c |
| R5 | A misleading `identityHash` parameter. | — | Closed: removed in the 26.3 retarget |
| R7 | Quirk facts copied in three places. | — | Closed: one table, `breeds.tsv` |
