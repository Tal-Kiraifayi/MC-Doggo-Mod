# Playtest results

Record the exact build tested and link the evidence for taming, puppy birth, and profile persistence across restart. Use `pending`, `passed`, or `failed` for each platform.

| ID | Minecraft | Paper API | Server build | NeoForge | ModDev | Java | Paper | NeoForge result | Date | Evidence |
| --- | --- | --- | ---: | --- | --- | ---: | --- | --- | --- | --- |
| v0.3.0-main | 26.3 | 26.3.build.273-stable | 273 | 26.3.0.119 | 2.0.148 | 25 | passed | pending | 2026-12-08 | [Paper playtest report](#v030-paper-playtest) |
| v0.4.0-main | 26.3 | 26.3.build.273-stable | 273 | 26.3.0.119 | 2.0.148 | 25 | passed | passed | 2026-12-29 | [v0.4.0 playtest](#v040-playtest) |
| dev-26.4 | 26.4 | 26.4.build.50-alpha | 50 | 26.4.0.0-beta | 2.0.150 | 25 | passed | pending | 2026-12-08 | [Paper 26.4 preview report](#paper-264-preview-playtest) |
| dev-26.4.1 | 26.4.1 | 26.4.1.build.83-alpha | 83 | 26.4.1.5-beta | 2.0.150 | 25 | pending | pending | | |

## Perks and quirks on Paper, 2027-01-01

The six Companion perks and the six quirks were played on Paper 26.3 build 273 at code `7f3b2d3` by an AI agent at the
screen, with much staged by console. No person has seen them; sound and looks were not judged; NeoForge was not played.
Steps, results and what is open: [playtest.md](playtest.md#perks-and-quirks-on-paper-an-ai-agents-play-2027-01-01). This
is not a `verifiedOn` playtest.

## v0.3.0 Paper playtest

**Passed 3/3.** Tested with Paper 26.3 build 273, Java 25, and a Minecraft 26.3 client on a local copy of the Hallonia test world. The tester confirmed the release JAR digest `sha256:b5f08a1f59ab937a723eb0bde624a3991a83e00a0826508aa022c8ff7060e334`. The server console showed no errors or exceptions across both runs. [Tested release](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/tag/v0.3.0)

| Check | Evidence |
| --- | --- |
| Taming | Two tames showed breed and role announcements and saved profiles. The Labrador’s Pale coat stayed the same. |
| Puppy birth | Both litters produced a baby with a Pale coat and an assigned profile. The second announcement was observed on-screen. |
| Restart | All three rechecked profiles matched exactly after a clean restart. The coats matched and the rechecked puppy remained a baby. |

Profiles recorded during the session

```text
1|labrador_retriever|SERVICE|labrador_retriever|labrador_retriever|labrador_retriever
1|samoyed|COMPANION|samoyed|samoyed
1|american_eskimo_dog|SERVICE|american_eskimo_dog|american_eskimo_dog|american_eskimo_dog
1|havanese|SERVICE|havanese|havanese|havanese
```

The local server used offline mode. Wolves were summoned, then tamed with bones. The breeding cooldown was cleared for the second litter.

## Paper 26.4 preview playtest

**Passed 3/3.** Tested MC Doggo Mod `0.4.0-dev.1` on Paper 26.4 build 50 alpha with Java 25 and a 26.4 client. The tester used a fresh lab-world copy upgraded from 26.3. [Tested CI run at `5b75032`](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/48120966346)

| Check | Evidence |
| --- | --- |
| Taming | A Husky and an American Eskimo Dog both received Companion profiles and kept their Pale coats. |
| Puppy birth | The Labrador Retriever puppy received a Companion profile, had a Pale coat, and had a negative age. |
| Restart | The three profiles and coats matched exactly after a clean restart. The puppy remained a baby. |

The local server ran in offline mode. The wolves were summoned, then tamed with bones. Breeding used the regular cooldown. Neither run had Doggo errors or exceptions. Each run logged one Paper data-converter warning from the 26.3 to 26.4 world upgrade. NeoForge 26.4 is pending.

## v0.4.0 playtest

**An AI agent (Claude) played this build through screenshots and synthetic keyboard and mouse input, on the owner's word. No person looked at the screen.** Every row that was played passed in the end on Paper and NeoForge, after two defects were found, fixed and replayed; a fourth run on the final commit covered a server restart and naturally spawned wolves. One row of [the list](playtest.md) was not played: a second account opening someone else's dog (step 1.12). The agent played four runs on 2026-12-29, all on one machine with one account, in local test worlds. In run 4 the wolves were spawned by the game.

**What `verifiedOn` rests on.** [playtest.md](playtest.md) asks for both sittings on the exact build. Here the sittings were played on `7112e50`, and run 4 repeated taming, puppy birth, messages and the restart on the final commit `bf648ab`; [the table below](#rows-played-on-an-earlier-commit-than-the-final-one) says what later commits could affect. Step 1.12 is covered by a core test only.

| Run | Commit | CI run | Paper JAR SHA-256 | NeoForge JAR SHA-256 |
| --- | --- | --- | --- | --- |
| 1: both owner sittings | `7112e50` | [52081407020](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/52081407020) | `138a76d5a7373fb17b6cb2deb5436369ac269fb5ebeaa56b5d08ee3740ddd3c1` | `806be65136c12216241b156426cee8672a90efaa4e75882fd01cd9ff81ce3ac4` |
| 2: Bring It screen after PR 74 | `193571f` | [52589209245](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/52589209245) | `265f361098074b712f9cdf880c5476c2f1f962507809ad6259833323eb86298b` | `6dc0de22d3c3bc349c69f0abb6276f6459f88a68cd0000e0dc86d51d9d299820` |
| 3: off hand after PR 75 (final commit) | `bf648ab` | [52595341078](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/52595341078) | `265f361098074b712f9cdf880c5476c2f1f962507809ad6259833323eb86298b` (same file as run 2: PR 75 changed no Paper code) | `bfd11e0b800fa2c718383fb2a48c42fe220d903bf05f8036454f8342f6ba0ab2` |

| 4: restart, and wolves that spawned by themselves | `bf648ab` | [52595341078](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/52595341078) | `265f361098074b712f9cdf880c5476c2f1f962507809ad6259833323eb86298b` | `bfd11e0b800fa2c718383fb2a48c42fe220d903bf05f8036454f8342f6ba0ab2` |

All runs: Paper 26.3 build 273, NeoForge 26.3.0.119, Java 25. Full commit IDs (`7112e50eaa2ab7c88693c5c9308b39087c67147f`, `193571fae3e72ef515bd0ba327faec0ae355a36a`, `bf648abf9cbeecee1cb7184ec7704ab8f07c2af9`).

### Paper (run 1, commit 7112e50, except where noted)

| Check | Result | What was seen |
| --- | --- | --- |
| Taming | passed | A wolf tamed without the mod and then loaded with it got `Dog breed Husky (Companion) · Origin: Tamed before Doggo` on the action bar, about 160 blocks before reaching it; nothing showed while far away. A new tame showed `Dog breed Shetland Sheepdog (Working)` without an origin, and its coat stayed the same. |
| Puppy birth | passed | Two adults fed raw beef, two litters, each puppy with its own action bar message (`All American Dog (Service)`, `Border Collie (Service)`), each matching the saved profile. The breeding cooldown was reset by command before litter 2. |
| Restart | passed (run 4) | Three dogs (two tamed adults and their puppy) were read, the server was stopped (exit code 0) and started again on the same world, and all data was read again: every field the same, including profile string, coat, owner and age (adults 5529 and 5529, puppy -23530 both times). After joining: same profile, coat and owner; the puppy still a baby. No error or mod warning in the log. Earlier: the server was also restarted once with the JAR added (`Enabling MCDoggoMod v0.4.0`), and Bring It items were in the same slots after a client rejoin. |
| Naturally spawned wolves | passed (run 4) | Pack of three, ashen coat, in a snowy taiga in a new world; Paper's own mark `NATURAL` on both used; no summon in the log. Tamed with bones: `Dog breed Husky (Service)` and `Dog breed Dachshund (Companion)`, saved profiles match, coat unchanged. Natural breeding: puppy `Dog breed Malamute (Service)`, profile ends BORN, ashen. |
| Bring It screen | passed | Sneak and use with an empty hand opened a five-slot hopper screen named Bring It; two items stayed in slots 1 and 2; shift-click took one out; both were there after a rejoin. Run 2 (commit 193571f) replayed slots 3 to 5, number keys, drag, double-click, close with an item on the cursor and rejoin: 5 of 5 passed, nothing lost. Run 3 (commit bf648ab) replayed the swap key, 2 of 2 passed. |
| Message on the action bar | passed | Seen for every tame and every puppy above. |

### NeoForge (run 1 on 7112e50 for taming, births and the clients; runs 2 and 3 for the Bring It screen)

| Check | Result | What was seen |
| --- | --- | --- |
| Taming | passed | The server listed mc_doggo_mod 0.4.0 as the only added mod. A tame showed `Dog breed Mastiff (Companion)`, coat unchanged. |
| Puppy birth | passed | Two litters, `Dachshund (Service)` and `Labrador Retriever (Service)`, each matching the saved profile. |
| Restart | passed (run 4) | The same three-dog restart as on Paper: all fields the same, including profile string, coat, owner and age (adults 4980 and 4980, puppy -22981 both times). Only the order of entries in the game's own attribute list changed, not the values. After joining: same profile, coat and owner; puppy still a baby. No error or mod warning. Earlier: left and joined again, items in slots 1 and 2. |
| Naturally spawned wolves | passed (run 4) | Pack of four, pale coat, in a taiga in a new world; the game's own mark `CHUNK_GENERATION` on both used; no summon in the log. Tamed with bones: `Dog breed American Eskimo Dog (Service)` and `Dog breed Great Pyrenees (Companion)`, saved profiles match, coat unchanged. Natural breeding: puppy `Dog breed Dachshund (Companion)`, profile ends BORN, pale. |
| Bring It screen | passed after two fixes | Opening, two items, shift-click out and back and rejoin passed in run 1. Run 1 also failed (defect 1). Run 2 passed 11 of 12 rows and failed one (defect 2). Run 3 passed 6 of 6. |
| Message on the action bar | passed | Seen for every tame and puppy above. |
| Client without the mod | passed | A NeoForge 26.3.0.119 client with no mods joined with no missing-mods screen. A tame showed `Dog breed Bernese Mountain Dog (Companion)` in readable text; the Bring It title was readable. Optional: the launcher's own client with no loader joined and a tame showed `Dog breed Samoyed (Companion)`. |

### Defects found and fixed

1. **Items destroyed in slots 3 to 5 (NeoForge, High).** Run 1: an item clicked into a spare slot of the Bring It screen was destroyed when the screen closed (tried in slots 3 and 5; slot 4 assumed). Fixed in [pull request 74](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/74) (issue 73, [DOG-INV-1](known-issues.md)). Replayed in run 2 on NeoForge: the slots took nothing by click, right-click, shift-click, number key, drag, double-click or drop key. On Paper: click, shift-click, number key, drag and double-click; right-click and the drop key were not tried there. No item was lost or gained in any count on either platform.
2. **Off hand not drawn after F (NeoForge, display only).** Run 2: with an item in the off hand, F over slot 3 or 4 left it drawn empty, also in the own inventory, until a rejoin. The server kept the item. Fixed in [pull request 75](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/pull/75) ([DOG-INV-5](known-issues.md)). Replayed in run 3: after F over slots 3, 4 and 5 the off hand stayed drawn, with the screen open, after closing and in the own inventory; F over slots 1 and 2 still swaps. Paper was right in runs 2 and 3.

### Rows played on an earlier commit than the final one

The final commit is `bf648ab`. By `git diff`, the commits after `7112e50` change only the Bring It code (`DogInventoryAccess`, `BringItMenu`, `NeoForgeDogInventory`, `PaperDogInventory`), tests, workflows and documents; the core change adds two Bring It lines (`SCREEN_SLOTS`, `isSpareSlot`). Nothing that assigns, rolls, saves or announces a breed changed.

| Rows | Played on | Could later commits affect them |
| --- | --- | --- |
| Taming, puppy birth, action bar messages, Paper start, NeoForge start, clients without the mod (both platforms) | `7112e50` | Not by the diff. Taming, birth, messages and restart were replayed on `bf648ab` in run 4 (natural wolves). The clients without the mod were not. |
| Paper Bring It: opening, two items, shift-click, rejoin | `7112e50` | Paper Bring It code changed in PR 74. Run 2 (`193571f`) replayed the spare slots, shift-click, close and rejoin. Opening and the two real slots by hand were not replayed on `193571f` beyond rejoin. |
| Paper Bring It after the last commit | `193571f` | PR 75 changed no Paper code (same JAR). |
| NeoForge Bring It: spare slots, shift-click, number keys, drag, close, rejoin | `193571f` | PR 75 only adds a `clicked` override for the swap key over a spare slot. By the diff it cannot touch the other rows; they were not replayed on `bf648ab`. |
| NeoForge swap key and off hand | `bf648ab` | Final commit. |

### Not played or not judged

- One account only: the check that a second account cannot open the dog's screen was not run. The rule is a core test.
- Moving a world between Paper and NeoForge: not played.
- Only run 4 used naturally spawned wolves. A wolf that appears later in terrain that already exists was not tried. In run 4, survival mode, bones, beef, weather and difficulty were set by command; taming and feeding were real clicks; no breeding cooldown was touched.
- A difference between the platforms, not a loss: a double-click collects equal items on NeoForge, also out of the dog's slots; on Paper it doesn't.
- Run 4's logs held no error and no warning from the mod. Warnings from elsewhere: NeoForge once "Can't keep up" while many chunks were made at once, and twice "Skipping Entity" for a drowned on peaceful; Paper two time-outs of its own profiler and a notice about administrator rights; both a notice about a Windows registry value.
- Restart: one clean stop (exit code 0) per platform with the player connected. A crash or a kill was not tried.
- A dog that rolled Bring It by itself: not tried. The dogs were made with a data command on a tamed Companion wolf.
- Flicker of the off hand between the key and the server's answer: not looked at (pictures are single moments, about 0.6 s after the key).
- A slow connection: not tried; server and client ran on one machine.
- Paper, run 2: drop key, shift-click out and items in and out by key were not tried.
- The wolf stays standing after taming (the playtest list notes this for 26.3 with or without Doggo); a control run without the JAR was not played.
- Chat lines were masked in the screenshots because the player name can show there. Screenshots are not kept in this repository.
- Unexplained input: three input events that were not the agent's, in run 1 sitting 1, at 10:19, 10:25 and 10:30 CT; source not found, play resumed only after idle time passed 5 minutes. A firewall prompt for a program the agent did not start appeared at 10:35 CT; nothing was clicked.
