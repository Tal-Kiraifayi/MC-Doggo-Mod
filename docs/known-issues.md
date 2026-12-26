# Known issues: bugs and technical debt

Everything known to be wrong or owed in MC Doggo Mod, in one place, so nothing is left behind unrecorded.

**Rule:** a bug, a failing or flaky check, an untested path, or a piece of technical debt is added here in the same change that finds it. It is closed here in the same change that fixes it, naming the fixing pull request or commit. A closed row stays, so the history is kept. Severity: High (wrong for the player, a legal or security exposure, or a check we can't trust), Medium (wrong in a rare case, or debt that slows each change), Low. Status: Open, Confirmed, Hypothesis, Tested, Verified, Closed.

Seeded 2026-12-08 from the owner's review of the repository (written against v0.2.0), re-checked against main at 60a8e8c, and from that day's v0.3.0 Paper playtest ([playtest results](playtest-results.md)). The team keeps it current from here.

The NeoForge legacy load defect F3 was tracked in [issue #8](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/8), closed when its fix merged ([pull request #7](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/7)); its row below stays open until the on-screen old-save pass.

## Bugs and untested behaviour

| ID | What is wrong or unknown | Severity | Status | Where it is handled |
|---|---|---|---|---|
| [DOG-TEST-1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/9) | NeoForge v0.3.0 has not been playtested: taming, puppy birth and restart persistence are passed on Paper only. | High | Open | [playtest-results.md](playtest-results.md), row `v0.3.0-main` |
| [F1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/10) | v0.3.0 was published before the verification gate existed. | High | Prerelease marked on 2026-12-09 under F1 (owner, 2026-12-08, “A”). Restoring Latest awaits a NeoForge playtest pass with naturally spawned wolves (F4) and a recorded `verifiedOn` date. | [v0.3.0 prerelease](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/tag/v0.3.0) · [ADR 0003](decisions/0003-definition-of-verified.md) |
| [DOG-TEST-2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/11) | The dev/26.4 preview passed the Paper playtest. The NeoForge 26.4.0.0-beta playtest remains pending. | Medium | Open | [Paper 26.4 preview report](playtest-results.md#paper-264-preview-playtest) |
| DOG-Q-1 | Puppy breeds can differ from their parents. The puppy keeps the vanilla coat it has at birth and makes a fresh breed roll from that coat's pool on the normal breed path. | — | Closed by design: the owner defined one breed pool per coat ("I manually defined that so mark as c.", 2026-12-08). The breed numbers remain Proposed until playtesting. | [ADR 0007](decisions/0007-breed-model-as-data.md) · [Agreed taming and birth rules](dog-system.md#initialize-a-dog) |
| DOG-Q-2 | A Companion profile has 5 fields and a Service profile 6. | — | Closed: by design. Perk slots follow the role's tiers (`DogProfileCodec`, `DogRole.perkTiers`) | Closed 2026-12-08 |
| [DOG-TEST-3](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/12) | Breed and role announcements use the action bar. A headless log check cannot capture them, and the manual playtest did not capture the first litter's announcement. | Low | Open | [Paper playtest](playtest-results.md#v030-paper-playtest) |
| [DOG-SAVE-1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/13) | The adapters use profile presence to prevent a reroll. A saved profile that cannot be used (also [#47](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/47): NeoForge warned only on the first load after migration) is now reported by both adapters once per wolf per server run: `Wolf <uuid>: Unusable Doggo profile (stored value retained): <reason>`; the stored value is never changed. Not covered: on Paper a value under the profile key that is not a string stays silent; on NeoForge the warned set lives as long as the mod instance (no reset hook exists, none added), so an integrated server restarted in one client session warns once per session, not once per world load. Paper also checks tamed wolves at plugin enable and on every entity load, before the import filter, so a wolf loaded from disk with a malformed profile is reported. Still owed: a server boot showing the warning on each platform, including on Paper a wolf loaded from disk with a malformed profile (not run). A command that lists such dogs and an in-game message are not built. | Medium | Open | `UnusableProfileReporterTest` (core); `DogProfileCodec` validation is exercised by the tests. |
| DOG-SAVE-2 | Fabric v0.1.0 and v0.2.0 Doggo data does not carry over to Paper or NeoForge. The vanilla wolves stay. | — | Closed by owner decision DOG-D-15 on 2026-12-09. The README tells players. The next-release notice is tracked in DOG-REL-1. | [ADR 0005](decisions/0005-save-format-and-migration.md#retired-fabric-builds) |
| F3 | The NeoForge v0.2.0 migration Mixin discarded load diagnostics for the rewritten attachment. This could hide an unusable Doggo profile. | High | Fix merged under DOG-D-14 ([pull request #7](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/7)); it is in no release yet. The migration now reports the wolf UUID, attachment path, and reason, and retains the original profile value. The automated regression check covers the warning. Closure awaits the DOG-D-13 on-screen old-save pass. | [Old-save playtest](playtest.md#neoforge-old-save-migration-playtest) · [ADR 0005](decisions/0005-save-format-and-migration.md) |
| [DOG-TEST-4](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/26) | No client without the mod has been seen to join a NeoForge server, which DOG-D-6 allows. By the source of the mod and of NeoForge 26.3.0.119 it can ([design](design/neoforge-client-optional.md)); nobody has tried it. | Medium | Open | The on-screen pass in the design's section 3, under DOG-D-13 |

## Licensing and IP

| ID | Issue | Severity | Status |
|---|---|---|---|
| IP1 | Reuse permission was unrecorded for nine bundled third-party wolf screenshots. | High | Closed by [PR #3](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/3) under owner decision C (2026-12-08). The [wolf reference](../VANILLA_WOLF_SPEC.md#vanilla-coat-variants) links to Mojang and Beebom. Earlier commits retain the images. [ADR 0010](decisions/0010-third-party-images.md) |
| [D2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/14) | The repository has no recorded licence for the code. | High | Closed by [PR #52](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/52): decided 2026-12-08, owner: "License will be option A." MIT for code, CC BY 4.0 for docs and data (breeds.tsv, planner). `LICENSE`, `LICENSE-docs`, the NeoForge manifest licence and the README Licence section are in place ([ADR 0009](decisions/0009-licence.md)) |
| [IP2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/15) | No "not an official Minecraft product" disclaimer in the README. | Medium | Closed by [PR #52](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/52): the disclaimer, in the wording of the [Minecraft usage guidelines](https://www.minecraft.net/usage-guidelines), is in the README and in the NeoForge and Paper manifest descriptions |
| [IP3](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/16) | The first commit (9021e62) held 13 custom breed textures whose origin was not recorded. | Low | Closed 2026-12-25: they were removed in d2a505c (2026-12-08), and Doggo ships no textures; every breed uses a coat from the game. Owner, 2026-12-25: "The only thing I did was a table corresponding to the existing variants in the game." The 13 files remain in git history, and their origin is not known. |

## Release, repository and security

| ID | Issue | Severity | Status |
|---|---|---|---|
| [SEC-1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/32) | Secret scanning and push protection were disabled. | High | Closed. Both settings were confirmed enabled by the 2026-12-09 DOG-D-11 security check. |
| [SEC-2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/33) | `main` previously allowed direct pushes. | Medium | Closed. Ruleset 29042974 has been active since 2026-12-08. It requires a pull request and a passing `build` check, blocks deletion and force pushes, and has no bypass actors. Confirmed by the 2026-12-09 DOG-D-11 security check. |
| SEC-3 | Messages that start "Claude Code via Tal" are treated as approved by the owner. That trust rests on the prefix alone: anyone or anything that can type into the session can use it. Keep such messages to findings, results and relayed decisions, and never to secrets, approvals or releases. Working model (owner, 2026-12-08): "codex is driving dev on this and we are secondary as needed" [ADR 0011](decisions/0011-agent-working-model.md) | Medium | Open (accepted working practice, written down) |
| [DOG-REL-1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/17) | Add the Fabric compatibility notice to the next owner-approved release notes. Fabric v0.1.0 and v0.2.0 Doggo data does not carry over to Paper or NeoForge. The vanilla wolves stay. | Medium | Open under DOG-D-15. The README notice is in place. |
| [D6](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/18) | Release v0.1.0 was uploaded by hand, has no build provenance, and its checksum differs from a local build. v0.3.0 and later are built and attested by CI. | Low | Closed 2026-12-25: the v0.1.0 notes say the jar could not be traced to a CI build and was removed (2026-12-08). Owner, 2026-12-25, on a card: "Mark it untraceable (Recommended)". |
| D8 | The working copy lives in a cloud-synced folder, where git data and build tools can be left as online-only placeholders. | — | Closed 2026-12-08: decided, no move. Owner: "as long as it's in GitHub and we can pull it down, I'm okay with that for now." GitHub is the source of truth: push each finished change promptly; other machines clone fresh |

## Technical debt

From the review of v0.2.0, re-checked against main at 60a8e8c.

| ID | Debt | Severity | Status |
|---|---|---|---|
| [R1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/19) | The core tests cover coat pools, profile round trips and malformed saved profiles, and NeoForge has an attachment migration check. Still missing: automated Paper lifecycle checks, and tests of a malformed breed catalog, whose loader reads only the bundled `breeds.tsv`. | Medium | Open |
| [R6](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/20) | Magic numbers in the roll: the 3% All American Dog chance and the 1 to 100 rolls are inline in `DogInitializer`. Name them, or move them into the breed table. | Low | Closed: named in `RollThresholds`, read by `DogRole`, `DogInitializer` and the tests, which also state the owner's literal values (ADR 0007). Behaviour unchanged. |
| R2 | An unknown saved breed ID silently cleared the breed in the old implementation. | — | Closed by the v0.2.0 rewrite at `d2a505c`. Both adapters preserve existing profile data. See DOG-SAVE-1 for runtime diagnostics. |
| R3 | Quirks split between enum data and branches in the mixin. | — | Closed: breeds, quirks and perks come from one table, `breeds.tsv`. Verified at 60a8e8c |
| R4 | The domain enum imported Minecraft types. | — | Closed: `core` has no game imports. Verified at 60a8e8c |
| R5 | A misleading `identityHash` parameter. | — | Closed by the v0.2.0 rewrite at `d2a505c`. |
| R7 | Quirk facts copied in three places. | — | Closed: one table, `breeds.tsv` |
