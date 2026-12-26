# Proposed capability tier per plan item

These are proposals. No issue has been tagged yet. The plan's items are held as GitHub issues labelled `plan-item`, with no epic, feature or story label, so each row is one plan item. Tiers are those of [ADR 0012](decisions/0012-dog-tag-and-player-tiers.md) and requirement DOG-REQ-1 in [the dog system specification](dog-system.md#requirements): server tier (Paper and NeoForge) and client tier (the modded NeoForge client's dog tag). Items that are not about either tier say "neither (not a capability item)". "Unsure" means the tier does not follow plainly from the item's text; the owner or orchestrator confirms before any issue is tagged.

| # | Title | State | Proposed tier | Reason | Sure? |
| --- | --- | --- | --- | --- | --- |
| 10 | F1: return v0.3.0 to Latest once NeoForge passes and verifiedOn is set | Open | neither (not a capability item) | Release status after a playtest. | sure |
| 14 | D2: add licence files (MIT code, CC BY 4.0 docs and data) | Closed | neither (not a capability item) | Licence files and README section. | sure |
| 20 | R6: name the roll thresholds or move them into the breed table | Open | neither (not a capability item) | Refactor of inline roll values; the values stay as the owner set them. | unsure |
| 21 | Move the core checks to JUnit 5 | Open | neither (not a capability item) | Test tooling. | sure |
| 22 | Move the design spreadsheet into docs/design | Closed | neither (not a capability item) | Moves a file and fixes a link. | sure |
| 23 | SECURITY.md and .gitignore secret patterns | Open | neither (not a capability item) | Security files; "Record the project tier" in its text does not say which tier. | unsure |
| 24 | Dependabot version updates for Actions and Gradle | Open | neither (not a capability item) | Build tooling. | sure |
| 25 | Gradle dependency verification | Open | neither (not a capability item) | Build tooling. | sure |
| 26 | Make the NeoForge mod client-optional (DOG-D-6) | Open | server tier | "Players without the client mod may join a NeoForge server and get the server tier." | sure |
| 27 | Refuse vanilla name tags on Doggo dogs without the client mod (DOG-D-9) | Open | server tier | The server refuses the name tag; ADR 0012 requires this of the server for players without the client mod. | unsure |
| 28 | Dog tag screen on the NeoForge client (ADR 0012) | Open | client tier | "A NeoForge client screen showing owner, name, breed, type, quirk and traits with hover definitions, and origin." | sure |
| 29 | Server and client tiers in the spec and plan (DOG-D-5) | Open | neither (not a capability item) | Documents the two tiers themselves. | sure |
| 35 | Wolves tamed before Doggo become dogs on next load (DOG-D-18) | Closed | server tier | Rolls the dog from its coat on load, as for a new tame; the origin text is shown by the dog tag (#28). | unsure |
| 36 | Dogs keep their Doggo data across Paper and NeoForge (DOG-D-20) | Closed | server tier | Both platforms read the same saved data; ADR 0012 puts the server tier on both. | unsure |
| 37 | Owner-only inventory slots (DOG-D-21) | Closed | server tier | Built through each platform's inventory API; ADR 0012 does not say which tier it belongs to, and its text does not mention the client mod. | unsure |
| 38 | Builder ADR: combat damage timing (desk ruling) | Closed | server tier | Applies the perk multiplier at the platform damage hook; ADR 0012 puts behavior and perks in the server tier. | sure |

## Counts

| Tier | Items | Numbers |
| --- | --- | --- |
| server tier | 6 | 26, 27, 35, 36, 37, 38 |
| client tier | 1 | 28 |
| neither (not a capability item) | 9 | 10, 14, 20, 21, 22, 23, 24, 25, 29 |

Unsure: 20, 23, 27, 35, 36, 37 (6 of 16).
