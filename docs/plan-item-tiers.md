# Proposed capability tier per plan item

Owner, 2026-12-26 (button card): the sorting is confirmed for the six items that were unsure (#20, #23, #27, #35, #36, #37). The other ten followed plainly from their text. No issue has been tagged yet: the template's Tier field is free text, and no tier label exists. The plan's items are held as GitHub issues labelled `plan-item`, with no epic, feature or story label, so each row is one plan item. Tiers are those of [ADR 0012](decisions/0012-dog-tag-and-player-tiers.md) and requirement DOG-REQ-1 in [the dog system specification](dog-system.md#requirements): server tier (Paper and NeoForge) and client tier (the modded NeoForge client's dog tag). Items that are not about either tier say "neither (not a capability item)".

| # | Title | State | Proposed tier | Reason | Basis |
| --- | --- | --- | --- | --- | --- |
| 10 | F1: return v0.3.0 to Latest once NeoForge passes and verifiedOn is set | Open | neither (not a capability item) | Release status after a playtest. | text |
| 14 | D2: add licence files (MIT code, CC BY 4.0 docs and data) | Closed | neither (not a capability item) | Licence files and README section. | text |
| 20 | R6: name the roll thresholds or move them into the breed table | Closed | neither (not a capability item) | Refactor of inline roll values; the values stay as the owner set them. | owner 2026-12-26 |
| 21 | Move the core checks to JUnit 5 | Closed | neither (not a capability item) | Test tooling. | text |
| 22 | Move the design spreadsheet into docs/design | Closed | neither (not a capability item) | Moves a file and fixes a link. | text |
| 23 | SECURITY.md and .gitignore secret patterns | Open | neither (not a capability item) | Security files; "Record the project tier" in its text does not say which tier. | owner 2026-12-26 |
| 24 | Dependabot version updates for Actions and Gradle | Open | neither (not a capability item) | Build tooling. | text |
| 25 | Gradle dependency verification | Open | neither (not a capability item) | Build tooling. | text |
| 26 | Make the NeoForge mod client-optional (DOG-D-6) | Open | server tier | "Players without the client mod may join a NeoForge server and get the server tier." | text |
| 27 | Refuse vanilla name tags on Doggo dogs without the client mod (DOG-D-9) | Overtaken: a vanilla name tag is never refused (owner, 2026-12-30) | server tier | Doggo gets a dog tag item of its own instead, worn beside the name. | owner 2026-12-30 |
| 28 | Dog tag screen on the NeoForge client (ADR 0012) | Open | client tier | "A NeoForge client screen showing owner, name, breed, type, quirk and traits with hover definitions, and origin." | text |
| 29 | Server and client tiers in the spec and plan (DOG-D-5) | Open | neither (not a capability item) | Documents the two tiers themselves. | text |
| 35 | Wolves tamed before Doggo become dogs on next load (DOG-D-18) | Closed | server tier | Rolls the dog from its coat on load, as for a new tame; the origin text is shown by the dog tag (#28). | owner 2026-12-26 |
| 36 | Dogs keep their Doggo data across Paper and NeoForge (DOG-D-20) | Closed | server tier | Both platforms read the same saved data; ADR 0012 puts the server tier on both. | owner 2026-12-26 |
| 37 | Owner-only inventory slots (DOG-D-21) | Closed | server tier | Built through each platform's inventory API; ADR 0012 does not say which tier it belongs to, and its text does not mention the client mod. | owner 2026-12-26 |
| 38 | Builder ADR: combat damage timing (desk ruling) | Closed | server tier | Applies the perk multiplier at the platform damage hook; ADR 0012 puts behavior and perks in the server tier. | text |

## Counts

| Tier | Items | Numbers |
| --- | --- | --- |
| server tier | 5 | 26, 35, 36, 37, 38 |
| client tier | 1 | 28 |
| neither (not a capability item) | 9 | 10, 14, 20, 21, 22, 23, 24, 25, 29 |
| overtaken, no longer counted in a tier | 1 | 27 |

Unsure: none. The six formerly unsure rows (20, 23, 27, 35, 36, 37) were confirmed by the owner on 2026-12-26. States checked against GitHub on 2026-12-26.
