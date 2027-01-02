# The six quirks

- **Status:** Written, in two slices: first what all quirks share, with Commander at Arms, Small Prey Hunter and Snow Floofer, then Agility Marathoner, Stage 5 Clinger and Splash Zone. Its server checks passed on Paper and NeoForge ([run 53086860594](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53086860594), code cdd78f9c). What another review changed after that has not run yet: see [section 5](#5-the-server-checks-and-their-time). No person has played it; an AI agent played all six on Paper on 2027-01-01 (build `7f3b2d3`, much of it staged by console, sound and looks not judged; [results](../playtest.md#perks-and-quirks-on-paper-an-ai-agents-play-2027-01-01)). The Splash Zone fault it found is DOG-QUIRK-6, mended after it; NeoForge was not played.
- **Rules:** approved by the owner on 2026-12-31, all six. Names come from the [breed planner](Minecraft%20Dog%20Breed%20Planner%20-%20Companion%20Perks.xlsx), but for one: the quirk “Water Dog” is now “Splash Zone”. The perk “Water Dog” keeps its name, and the quirk keeps the ID `water_dog`. A save holds breeds and no names, so saved dogs keep working.
- **Platform facts** are read from the code of Minecraft 26.3, NeoForge 26.3.0.119 and Paper 26.3 build 273. The server checks ran those that they use, and no person has seen them (an AI agent played them on Paper, see above).

Quirks are only to see and hear. They give no advantage, do no harm, and touch no other creature and no block. Everything is server tier: a player without the mod gets all of it.

## 1. The rules for all six

- The owner is within 16 blocks, in the same world, alive and no spectator.
- The dog is not told to sit, fighting, angry, hurt (any health missing), leashed, riding or in love. At the start it stands on the ground, outside water.
- Both are asked again **in every tick** of a quirk. The first “no” ends it at once: an order to sit, a fight, a hit, a leash, a ride, an owner who is gone, an unloaded dog, a stopped plugin. A dog that was told to sit then sits. A dog in the middle of its pounce comes down where it is, unless somebody has just hit it: then the push stays.
- Waiting times count per dog, from the start. If several dogs of one owner are due, one starts, and the next waits 20 seconds.
- The dog stops one block away from its owner and from the chicken.
- **No quirk leads into danger.** The dog keeps one block away from every block that counts as a [danger](#what-counts-as-a-danger). Some blocks matter only to a dog that is in them or on them: it doesn't step on those, and may pass close by. Under each step is a floor. It doesn't go into water, nor down more than three blocks. If the way isn't safe, it stays where it is and the quirk ends; a lap ends there, and the rest of the quirk goes on. Where the dog stands at the start doesn't count, so it may always get away.
- The pounce leaves the spot only if each block up to the landing has a solid floor and free space, and is as far from danger, up to the dog's head at the top of the leap. Otherwise the dog leaps on the spot. If it gets no closer than three blocks within 5 seconds, it gives up and doesn't leap.
- Puppies do them too.

### What counts as a danger

Found by going through the game's list for walking (`PathType`, `WalkNodeEvaluator`) and every block that does something to whoever is in it, on it or falls on it (`entityInside`, `stepOn`, `fallOn`). **Keeps a block away** is for what burns, hurts, teleports, traps or lets fall, and for each block of which we are not sure. **No step** is for what matters only to a dog in it or on it, as a pressure plate by the door must not end a quirk.

| What it does to a dog | Keeps a block away | No step, but may pass close by |
|---|---|---|
| Hurts | Lava, lava cauldron, fire, campfire (lit or not), magma, cactus, berry bush, wither rose, pointed dripstone and sulfur spike | |
| Moves it | Nether portal, end portal and end gateway; pistons, with their heads, which push what is in front of them (not sure); potent sulfur, which throws up what is above it (not sure) | Slime; every ice, as a dog slides further than it leaps; rails, as a cart takes the dog along |
| Holds it | Powder snow; cobweb; honey, which holds at its sides too (not sure) | Every other cauldron, composter |
| Lets it fall | Open trapdoor: the game counts it as a floor. Big dripleaf, which tilts. Scaffolding, which breaks away (not sure). | |
| Is set off or broken by it | | Pressure plates, tripwire, sculk sensors, turtle eggs |

- **Thin blocks are no floor.** The game walks over a ladder, pane, bar, chain, fence or candle as over stone, and a dog falls past it. So a block is a floor only if a part of it is at least half a block wide both ways. Beside the way a thin block is no danger.
- **No danger, and why:** water, a bubble column and a lily pad are not entered, as water isn't. Soul sand only slows a dog. Farmland isn't trampled by an animal this small. Redstone ore only glows. A shrieker, a button and a crop answer to others. Hay softens a fall. A hopper is shallow enough to step out of. Vines hold nobody, as there has to be a floor under them. Closed trapdoors and doors are as solid as they look; when one opens, the dog stops (section 3).
- **Blocks of other mods** count by tag, fluid and shape only.

## 2. The quirks

| Quirk (ID) | Starts when | Seen and heard | Lasts about | At most | Check, and the planted fault it catches |
|---|---|---|---|---|---|
| Agility Marathoner (`agility_marathoner`) | You sprinted 200 blocks with the dog near, then stood still for 5 seconds. A rest of 5 seconds ends the run. Riding, flying, gliding and teleports don't count, and you don't stand still while you hover, ride or sleep: the 5 seconds start when you are on foot, so a rest in a boat or a bed doesn't end the run. If the dog loses you (you die, change worlds or watch as a spectator, or it is unloaded), the run starts anew. | Two laps around you, 3 blocks out, a small hop, panting three times | 8 s | Every 10 minutes | “runs two laps”: a sprint that isn't seen |
| Commander at Arms (`commander_at_arms`) | The clock says 12000 to 13000, and you have stood still for 5 seconds. Not in the Nether or the End. | It walks up, sits, looks at you, barks once, and gets up after 5 seconds | 7 s | Once per game day | “sits beside its owner at sunset”: no bark; “not told to sit”: the pose given as an order |
| Small Prey Hunter (`small_prey_hunter`) | The closest chicken is within 6 blocks, and the dog sees it | It freezes, creeps up, pounces, lands one block short, and sneezes | 5 s | Every 5 minutes | “lands one block short”: a pounce onto the chicken |
| Snow Floofer (`snow_floofer`) | For 10 seconds, snow was under its paws or fell on it. That counts also while the dog sits, or you are further away. | The game's own shake, with snowflakes | 2 s | Every 5 minutes | “shakes snowflakes off”: a shake without its sound |
| Stage 5 Clinger (`stage_5_clinger`) | You come near again after 5 minutes. The welcome is due for a minute. | It whines twice, runs one circle around you, shows three hearts, and sits one block away for 5 seconds | 10 s | Every 10 minutes | “whines, circles its owner”: one heart only |
| Splash Zone (`water_dog`) | It walks out of the water, in no rain, and you are not in the water | It trots up to you and shakes there: drops, the game's shake sound and a small splash | 4 s | Every 3 minutes, else the normal shake | “holds its shake”: the way is lost when following stops; “goes on over a rim”: the dog keeps its way out of the water |

All sounds have the volume of the game's own dogs, and the dog's own voice.

## 3. How it works

`DogQuirks` in the core holds every rule, the waits, and what each dog has noticed. `Quirks` says for each quirk when it is due and which steps follow: walk there, do that, done (`QuirkSteps`). `QuirkDog` is what a platform has to answer and do; `NeoForgeQuirkDog` and `PaperQuirkDog` are thin. A quirk is found by its trait ID, like a perk. No mixin is used.

| What | NeoForge | Paper |
|---|---|---|
| Hold follow, stroll and look | A goal with MOVE and LOOK at priority 5: `goalSelector.addGoal` | `Bukkit.getMobGoals().addGoal` |
| Walk | `PathNavigation.createPath`, `moveTo` | `Pathfinder.findPath`, `moveTo` |
| What a block is | Block, tags, fluid, collision shape | Material, tags, `getFluidData`, `isPassable`, `getCollisionShape` |
| Sit without an order | `setInSittingPose` | The same method by reflection (`PaperSittingPose`) |
| Shake | Entity event 8, and 56 to stop | `EntityEffect.WOLF_SHAKE`, `WOLF_SHAKE_STOP` |
| Falling snow | `Level.precipitationAt` | Storm, sky, height and temperature below 0.15 |
| Sunset | `getDefaultClockTime`, `hasFixedTime` | `getFullTime`, `isFixedTime` |
| Dog's voice | `WOLF_SOUND_VARIANT` | Sound by name from `getSoundVariant`; the classic one if there is none |

- **Safe ground** (`SafeGround` in the core) is one rule for every walk and for the pounce. The game's own search counts portals and open trapdoors as open, and goes past fire when every other way is longer. So the platform hands over the way that the game found, block by block, and says of each block only whether it is free, solid, thin, water, no step or a danger.
- **The way under way.** While the dog already walks to the same place, the game's search answers with that way from its beginning. So every walk is asked about from the last block that the dog has passed.
- **A block changes on the way.** Every second tick, the next two steps of a walking dog are asked about again. So it stops before a trapdoor that opens, and before a fire or a portal, of which the game tells no dog.
- **A block changes beside the way.** If its shape changes, the game looks for another way by itself, which nobody has asked about. The dog stops, within two ticks. A walk to its owner ends there, and the quirk with it. A lap goes on with the next corner, and a creeping dog asks anew, if the way is safe.
- **Priority 5** is weaker than sitting (2) and attacking from a leap (4), and stronger than following (6). A target ends the quirk anyway.
- **Sitting on Paper** goes by reflection: see [below](#sitting-on-paper). Other plugins are told of both, sitting down and getting up, and may refuse the first. If one refuses the second, the dog gets up all the same, as nobody else would take the pose back.
- **Two dogs with one UUID.** NeoForge tells of a dog before the game refuses it. So loaded dogs are told apart by the animal, not by its UUID. Which dog is gone and which is only skipped for now is asked of `NeoForgePlaces`, as for the perks.
- **Splash Zone** gets out of the water by the game alone, as it follows its owner. The quirk starts on the first tick on dry ground, and only its way from there has to be safe and dry. If it isn't, the dog shakes at the shore as ever. The quirk starts no shake. A wet dog of the game doesn't shake while it walks a path. So the quirk gives it a path to its owner in the same tick in which following ends, and the game shakes it when it stops. That path is a new one, as at the start of every walk of a quirk to the owner: the dog stops first, in the same tick. The game adds up the time of a walk over all its blocks, the swim included (`PathNavigation.doStuckDetection`), and allows for it only what the distance to the next block needs, three times over. A dog that comes down from a rim lands close to the middle of the next block, so the game gave up the old path there, and the dog shook 4 blocks from its owner (DOG-QUIRK-6). A dog that stands still at the shore shakes there, as ever.
- **Snow Floofer** shows water drops too: each player's own game adds them to the shake.

### Sitting on Paper

The Paper API has `setSitting(true)`, which also gives the order to sit. We weighed it, with the order taken back after the 5 seconds, against the game's own `setInSittingPose`, called by reflection. The table is read from the code. The chosen way also passed the server checks on Paper ([run 53081101411](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53081101411)): the dog sat, and was neither told to sit nor saved so. The other way was not tried.

| What happens | `setSitting(true)`, taken back | Pose by reflection (chosen) |
|---|---|---|
| The server stops in the middle | A clean stop turns plugins off before it saves, so the order can be taken back. A crash after an autosave, or a chunk that unloads in the middle, leaves the order in the save: the dog stays behind, sitting, until its owner notices. | A save holds the order and never the pose. The dog stands after the restart. |
| The owner clicks the dog in the middle | The click turns our order off, and the dog gets up. A second click gives a real order, which looks like ours, and we take it back: a quirk overrides an order. | The click gives the order. The quirk ends, and the dog stays sitting. Whoever wanted it to get up clicks once more. NeoForge does the same. |
| The owner is attacked in the middle | The dog doesn't defend them | The dog defends them, and the quirk ends |
| Paper renames the class or a method | Nothing: it is API | The log says so once, and dogs stand during the two quirks. The server check fails, so we hear of it before a release for that version. |

Reflection stays. Its failure costs a pose, and the log tells. The other way fails silently, and costs the owner an order or a dog. If a call fails later than at the start, the plugin also warns once and doesn't try again.

## 4. What it costs

| Work | How often |
|---|---|
| A look: where the owner is, and the quirk's own question | Once a second per loaded dog, at most 100 dogs in a tick. Above 1,000 dogs each waits longer. |
| Search for chickens, in a 13-block box | Once a second per Small Prey Hunter whose wait is over and whose owner is near. One line of sight, to the closest. |
| A dog in the middle of a quirk | Every tick, and a path about once a second, or for each corner of a lap. For each block of that path, 27 blocks are looked at, seldom more than 400 in all. While it walks, the next two steps again, every second tick: 58 blocks, so 29 per dog and tick. At most one start per owner in 20 seconds. |
| Snow under a Snow Floofer, or falling on it | Once a second, always: two blocks and the weather |
| A Splash Zone dog in the water | Two flags per tick |

What a dog has noticed stays in memory until the server stops, about 100 bytes per dog, for the 10,000 dogs that were loaded last. The dog itself is let go within about a second after the game has unloaded it. It is not saved. **Not measured for quirks** (DOG-QUIRK-2). The one load run ([results](../../tests/headless/load/README.md)) had 1,000 dogs that sit, so it timed the looks and the check and no quirk ever started: median tick +0.15 ms on NeoForge and -0.30 ms on Paper (no cost seen above a scatter of up to about 2 ms), against 50 ms a tick. The rows of the table above for a dog in the middle of a quirk, the chicken search, snow and water stay estimates.

## 5. The server checks, and their time

`tests/headless/perks/QuirkChecks.java`, `QuirkDangerChecks.java`, `QuirkFlightChecks.java` and `QuirkShoreChecks.java` have seventeen checks, in boot 1 of both platforms. A boot has 240 seconds. **Totals:** with the seven checks of the perk rulings, boot 1 of each platform expects 152 checks and boot 2 five (157; before 145 and 150). With the lifecycle checks of 2026-12-31 beside them, boot 1 expects 156 on each, and 157 with the rim of Splash Zone. That check failed on both platforms without the fix, as it should (Tested, 2027-01-01, [run 53125372962](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53125372962) at 3625b638); with the fix it passes on both (Tested, [run 53126270324](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53126270324) at 89359f77). Boot 2 expects fourteen on Paper and five on NeoForge.

| Part of boot 1 | Ticks | Seconds | Label |
|---|---|---|---|
| Start, the first 102 checks, stop | | 39 on NeoForge, 34 on Paper | Fact: logs of [run 53065167271](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53065167271) |
| The 27 checks added after that run | about 730 | 37 | Estimate: counted from the steps |
| The 7 checks of the perk rulings (2026-12-31): four extra waits of 26 ticks in the guard's checks, the rest beside existing checks | about 105 | 5 | Estimate: counted from the steps; they have run, and their share was not measured |
| **Left for the quirks** | | **about 159**, of which 60 % is 95 | Estimate |
| The checks, one after the other | about 8,900 | 445 at 20 ticks a second | Estimate: counted from the steps |
| The first fourteen checks | 6,253 on NeoForge, 6,254 on Paper | 16 on NeoForge, 11 on Paper, in a sprint | Fact: logs of [run 53078692241](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53078692241) |

- **Side by side:** Stage 5 Clinger misses its owner for 6,050 ticks in a corner, while the other checks run one after the other (about 2,400 ticks). The six checks beside dangers and a pressure plate take no time of their own. They run in other corners: lava, the plate and the trapdoor during Commander at Arms, a ladder shaft and a lava cauldron during Snow Floofer, a portal during the other welcome. Two owners fly while the one of Agility Marathoner runs. The rest share the clock, the floor and the place around the owner, so they can't overlap.
- **Sprint:** the five minutes can't be shorter, so the server sprints (`/tick sprint`) during these checks and doesn't wait between ticks. A tick then took less than 3 ms, and 60 % allows 15 ms. At 20 ticks a second the checks would not fit at all.
- **The log tells:** `FIXTURE NOTE … the quirks took … ticks, … ms`. It also says what the owner's game noticed of each shake, and whether it shows the dog at all.
- **The first run** ([run 53078692241](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53078692241), code 781f4364): on Paper all checks passed. On NeoForge three failed, all that need an entity event: the shake in the snow, its end, and the shake of Splash Zone. By the game's code the stand-in owner never saw the dog there, as it doesn't move as a client does; players always do. It now answers and moves.
- **The second run** ([run 53081101411](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53081101411), code 476aed27, only the tests changed): all checks passed on both platforms.
- **The checks can fail:** 16 faults were planted in the code of both platforms, in two runs ([set 1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53081583461), [set 2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53081976264)). On each platform exactly the expected checks failed.
- **The third run** ([run 53086860594](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53086860594), code cdd78f9c): all checks passed on both platforms, 145 on each. Before it, a review had led to five changes. An owner who flies is not on foot; snow is noticed at every look; a pounce that is cut short carries no further; the next steps are asked about again; what quirks remember holds the 10,000 dogs seen last. Two new server checks cover the owner who flies and the next steps.
- **The faults again**, on code 928e4767: 18 faults in two runs ([set 1](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53092641402) with 7, [set 2](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53093029585) with 11). On each platform exactly the expected checks failed: 10 and 13.
- **The fourth run** ([run 53100965206](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53100965206), code 4873888b): all checks passed on both platforms. Before it, more reviews had led to four small changes: a dog that is unloaded for a moment forgets the run too; the pounce also looks for dangers one block higher; the check of the owner who glides gives them a glider, and asks in each tick whether they still glide; and the owner's rest starts only when they are on foot.
- **Not checked:** of the list of dangers, servers check only lava, the lava cauldron, a ladder, a Nether portal and an open trapdoor, and of the blocks that are no step only the pressure plate. No server check cuts a pounce short, and none has an owner who rides or sleeps.

## 6. Standards

| Element | Standard | Disposition |
|---|---|---|
| Movement | The game's goals and pathfinding | Adopt |
| Dispatch by trait | `PerkHandlers` (Strategy) | Adopt |
| Core and thin adapters | Ports and adapters, as the perks have it | Adopt |
| Turns | `LookRound` (round robin) | Adopt, called every second tick |
| Steps of a quirk | Own small list of steps | Adapt: the game's goals differ per platform, and the rules should be tested once |
| Sitting on Paper | Paper API | Deviate: the API can't sit a dog without an order ([why not with one](#sitting-on-paper)). Revisit when it can. |
