# The six quirks

- **Status:** Written in two slices, and this is the first: what all quirks share, with Commander at Arms, Small Prey Hunter and Snow Floofer. Agility Marathoner, Stage 5 Clinger and Splash Zone follow. It is a hypothesis until the core tests and the server checks have run on GitHub. Nobody has played it yet.
- **Rules:** approved by the owner on 2026-12-31, all six. Names come from the [breed planner](Minecraft%20Dog%20Breed%20Planner%20-%20Companion%20Perks.xlsx), but for one: the quirk “Water Dog” is now “Splash Zone”. The perk “Water Dog” keeps its name, and the quirk keeps the ID `water_dog`. A save holds breeds and no names, so saved dogs keep working.
- **Platform facts** are read from the code of Minecraft 26.3, NeoForge 26.3.0.119 and Paper 26.3 build 273. They are not seen in a running game.

Quirks are only to see and hear. They give no advantage, do no harm, and touch no other creature and no block. Everything is server tier: a player without the mod gets all of it.

## 1. The rules for all six

- The owner is within 16 blocks, in the same world, alive and no spectator.
- The dog is not told to sit, fighting, angry, hurt (any health missing), leashed, riding or in love. At the start it stands on the ground, outside water.
- Both are asked again **in every tick** of a quirk. The first “no” ends it at once: an order to sit, a fight, a hit, a leash, a ride, an owner who is gone, an unloaded dog, a stopped plugin. A dog that was told to sit then sits.
- Waiting times count per dog, from the start. If several dogs of one owner are due, one starts, and the next waits 20 seconds.
- The dog stops one block away from its owner and from the chicken.
- Puppies do them too.

## 2. The quirks

| Quirk (ID) | Starts when | Seen and heard | Lasts about | At most | Check, and the planted fault it catches |
|---|---|---|---|---|---|
| Agility Marathoner (`agility_marathoner`) | You sprinted 200 blocks with the dog near, then stood still for 5 seconds. A rest of 5 seconds ends the run. Riding, flying and teleports don't count. | Two laps around you, 3 blocks out, a small hop, panting three times | 8 s | Every 10 minutes | “runs two laps”: a sprint that isn't seen |
| Commander at Arms (`commander_at_arms`) | The clock says 12000 to 13000, and you have stood still for 5 seconds. Not in the Nether or the End. | It walks up, sits, looks at you, barks once, and gets up after 5 seconds | 7 s | Once per game day | “sits beside its owner at sunset”: no bark; “not told to sit”: the pose given as an order |
| Small Prey Hunter (`small_prey_hunter`) | The closest chicken is within 6 blocks, and the dog sees it | It freezes, creeps up, pounces, lands one block short, and sneezes | 5 s | Every 5 minutes | “lands one block short”: a pounce onto the chicken |
| Snow Floofer (`snow_floofer`) | For 10 seconds, snow was under its paws or fell on it | The game's own shake, with snowflakes | 2 s | Every 5 minutes | “shakes snowflakes off”: a shake without its sound |
| Stage 5 Clinger (`stage_5_clinger`) | You come near again after 5 minutes. The welcome is due for a minute. | It whines twice, runs one circle around you, shows three hearts, and sits one block away for 5 seconds | 10 s | Every 10 minutes | “whines, circles its owner”: one heart only |
| Splash Zone (`water_dog`) | It walks out of the water, in no rain, and you are not in the water | It trots up to you and shakes there: drops, the game's shake sound and a small splash | 4 s | Every 3 minutes, else the normal shake | “holds its shake”: the way is lost when following stops |

All sounds have the volume of the game's own dogs, and the dog's own voice.

## 3. How it works

`DogQuirks` in the core holds every rule, the waits, and what each dog has noticed. `Quirks` says for each quirk when it is due and which steps follow: walk there, do that, done (`QuirkSteps`). `QuirkDog` is what a platform has to answer and do; `NeoForgeQuirkDog` and `PaperQuirkDog` are thin. A quirk is found by its trait ID, like a perk. No mixin is used.

| What | NeoForge | Paper |
|---|---|---|
| Hold follow, stroll and look | A goal with MOVE and LOOK at priority 5: `goalSelector.addGoal` | `Bukkit.getMobGoals().addGoal` |
| Walk | `PathNavigation.moveTo` | `Pathfinder.findPath`, `moveTo` |
| Sit without an order | `setInSittingPose` | The same method by reflection (`PaperSittingPose`) |
| Shake | Entity event 8, and 56 to stop | `EntityEffect.WOLF_SHAKE`, `WOLF_SHAKE_STOP` |
| Falling snow | `Level.precipitationAt` | Storm, sky, height and temperature below 0.15 |
| Sunset | `getDefaultClockTime`, `hasFixedTime` | `getFullTime`, `isFixedTime` |
| Dog's voice | `WOLF_SOUND_VARIANT` | Sound by name from `getSoundVariant`; the classic one if there is none |

- **Priority 5** is weaker than sitting (2) and attacking from a leap (4), and stronger than following (6). A target ends the quirk anyway.
- **Sitting on Paper.** `setSitting(true)` also gives the order to sit. Then the dog would not defend its owner, and a save would keep it sitting. Where the server has no such method, the dog stands, and the log says so once.
- **Splash Zone** starts no shake. A wet dog of the game doesn't shake while it walks a path. So the quirk gives it a path to its owner in the same tick in which following ends, and the game shakes it when it stops. A dog that stands still at the shore shakes there, as ever.
- **Snow Floofer** shows water drops too: each player's own game adds them to the shake.

## 4. What it costs

| Work | How often |
|---|---|
| A look: where the owner is, and the quirk's own question | Once a second per loaded dog, at most 100 dogs in a tick. Above 1,000 dogs each waits longer. |
| Search for chickens, in a 13-block box | Once a second per Small Prey Hunter whose wait is over and whose owner is near. One line of sight, to the closest. |
| A dog in the middle of a quirk | Every tick, and a path about once a second, or for each corner of a lap. At most one start per owner in 20 seconds. |
| A Splash Zone dog in the water | Two flags per tick |

What a dog has noticed stays in memory until the server stops, about 100 bytes per dog. It is not saved. Not measured yet (DOG-QUIRK-2).

## 5. Standards

| Element | Standard | Disposition |
|---|---|---|
| Movement | The game's goals and pathfinding | Adopt |
| Dispatch by trait | `PerkHandlers` (Strategy) | Adopt |
| Core and thin adapters | Ports and adapters, as the perks have it | Adopt |
| Turns | `LookRound` (round robin) | Adopt, called every second tick |
| Steps of a quirk | Own small list of steps | Adapt: the game's goals differ per platform, and the rules should be tested once |
| Sitting on Paper | Paper API | Deviate: the API can't sit a dog without an order. Revisit when it can. |
