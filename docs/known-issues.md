# Known issues: bugs and technical debt

Everything known to be wrong or owed in MC Doggo Mod, in one place, so nothing is left behind unrecorded.

**Rule:** a bug, a failing or flaky check, an untested path, or a piece of technical debt is added here in the same change that finds it. It is closed here in the same change that fixes it, naming the fixing pull request or commit. A closed row stays, so the history is kept. Severity: High (wrong for the player, a legal or security exposure, or a check we can't trust), Medium (wrong in a rare case, or debt that slows each change), Low. Status: Open, Confirmed, Hypothesis, Tested, Verified, Closed.

Seeded 2026-12-08 from the owner's review of the repository (written against v0.2.0), re-checked against main at 60a8e8c, and from that day's v0.3.0 Paper playtest ([playtest results](playtest-results.md)). The team keeps it current from here.

## Bugs and untested behaviour

| ID | What is wrong or unknown | Severity | Status | Where it is handled |
|---|---|---|---|---|
| DOG-TEST-1 | NeoForge v0.3.0 has not been playtested: taming, puppy birth and restart persistence are passed on Paper only. | High | Open | [playtest-results.md](playtest-results.md), row `v0.3.0-main` |
| F1 | v0.3.0 was published before the verification gate existed, and `verifiedOn` is still unset, yet it is offered as the current download. | High | Decided 2026-12-08, owner: "A": v0.3.0 is a pre-release until the NeoForge playtest passes (on naturally spawned wolves, review F4) and `verifiedOn` is set, then back to Latest. Open until done | Release ADR 0003 |
| DOG-TEST-2 | The dev/26.4 preview (Paper 26.4 build 50 alpha, NeoForge 26.4.0.0-beta) has CI only, no playtest. | Medium | Open | Branch `dev/26.4` |
| DOG-Q-1 | Puppy breeds can differ from their parents. The puppy keeps the vanilla coat it has at birth and makes a fresh breed roll from that coat's pool on the normal breed path. | — | Closed by design: the owner defined one breed pool per coat ("I manually defined that so mark as c.", 2026-12-08). The breed numbers stay Draft until playtesting | ADR 0007 (Draft); [Agreed taming and birth rules](dog-system.md#initialize-a-dog) |
| DOG-Q-2 | A Companion profile has 5 fields and a Service profile 6. | — | Closed: by design. Perk slots follow the role's tiers (`DogProfileCodec`, `DogRole.perkTiers`) | Closed 2026-12-08 |
| DOG-TEST-3 | Breed and role announcements use the action bar. A headless log check cannot capture them, and the manual playtest did not capture the first litter's announcement. | Low | Open | [Paper playtest](playtest-results.md#v030-paper-playtest) |
| DOG-SAVE-1 | The adapters use profile presence to prevent a reroll. Invalid or unknown saved profiles have no runtime diagnostic yet. | Medium | Open | `DogProfileCodec` validation is exercised by the tests. |
| DOG-SAVE-2 | Breed assignments from v0.1.0 have no migration path. The v0.2.0 profile migration covers the 26.3 upgrade on NeoForge. | Medium | Open, owner to decide | [Identity and storage](dog-system.md#platform-integration) |

## Licensing and IP

| ID | Issue | Severity | Status |
|---|---|---|---|
| IP1 | The project has no recorded reuse permission for the nine third-party screenshots in `docs/assets/vanilla-wolves/`. | High | Decided 2026-12-08, owner: "C": replace them with links to their source pages; history is left as is. Open until done (ADR 0010) |
| D2 | The repository has no recorded licence for the code. | High | Decided 2026-12-08, owner: "License will be option A.": MIT for code, CC BY 4.0 for docs and data (breeds.tsv, planner). Open until the licence files and the NeoForge manifest licence are in (ADR 0009) |
| IP2 | No "not an official Minecraft product" disclaimer in the README. | Medium | Open |
| IP3 | The breed textures look original (no identical pixels against vanilla), but their origin is not recorded. | Low | Open |

## Release, repository and security

| ID | Issue | Severity | Status |
|---|---|---|---|
| SEC-1 | Secret scanning and push protection are off. | High | Open: not decided yet; the steps are prepared, and switching them on waits for the owner's go |
| SEC-2 | `main` has no branch protection or ruleset; anything can be pushed to it directly. | Medium | Open, owner to decide |
| SEC-3 | Messages that start "Claude Code via Tal" are treated as approved by the owner. That trust rests on the prefix alone: anyone or anything that can type into the session can use it. Keep such messages to findings, results and relayed decisions, and never to secrets, approvals or releases. Working model (owner, 2026-12-08): "codex is driving dev on this and we are secondary as needed" (ADR 0011). | Medium | Open (accepted working practice, written down) |
| D6 | Release v0.1.0 was uploaded by hand, has no build provenance, and its checksum differs from a local build. v0.3.0 and later are built and attested by CI. | Low | Open: mark v0.1.0 as untraceable in its notes, or withdraw it |
| D8 | The working copy lives in a cloud-synced folder, where git data and build tools can be left as online-only placeholders. | — | Closed 2026-12-08: decided, no move. Owner: "as long as it's in GitHub and we can pull it down, I'm okay with that for now." GitHub is the source of truth: push each finished change promptly; other machines clone fresh |

## Technical debt

From the review of v0.2.0, re-checked against main at 60a8e8c.

| ID | Debt | Severity | Status |
|---|---|---|---|
| R1 | The core tests exercise coat pools and profile round trips, and NeoForge has an attachment migration check. Coverage is still missing for malformed profiles, malformed breed catalogs, and automated Paper lifecycle checks. | Medium | Open |
| R6 | Magic numbers in the roll: the 3% All American Dog chance and the 1 to 100 rolls are inline in `DogInitializer`. Name them, or move them into the breed table. | Low | Open |
| R2 | An unknown saved breed ID silently cleared the breed in the old implementation. | — | Closed by the v0.2.0 rewrite at `d2a505c`. Both adapters preserve existing profile data. See DOG-SAVE-1 for runtime diagnostics. |
| R3 | Quirks split between enum data and branches in the mixin. | — | Closed: breeds, quirks and perks come from one table, `breeds.tsv`. Verified at 60a8e8c |
| R4 | The domain enum imported Minecraft types. | — | Closed: `core` has no game imports. Verified at 60a8e8c |
| R5 | A misleading `identityHash` parameter. | — | Closed by the v0.2.0 rewrite at `d2a505c`. |
| R7 | Quirk facts copied in three places. | — | Closed: one table, `breeds.tsv` |
