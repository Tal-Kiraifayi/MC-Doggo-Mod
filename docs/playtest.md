# Playtest MC Doggo Mod

Use the **v0.4.0 prerelease for Minecraft Java Edition 26.3** with Java 25. This build assigns and saves a dog’s breed, role, quirk, and perk sources, including for wolves tamed before Doggo. The dog keeps its vanilla coat. In v0.4.0 the Bring It perk works; other perk effects and the quirks are still in development. Builds from `main` also have [Ankle Biter and Sleeping Guardian](#ankle-biter-and-sleeping-guardian), and [Sonic Bark, Cuddle Buddy and Water Dog](#sonic-bark-cuddle-buddy-and-water-dog). The [quirks](#quirks) are written. Their server checks passed on both platforms with code 476aed27, and nobody has played them yet. [Release notes](release-notes/v0.4.0.md) · [Playtest results](playtest-results.md)

## Owner’s playtest list for v0.4.0

Only what needs eyes in the game, as two sittings, one path through the game each. Times are estimates (Paper about 25 minutes, NeoForge about 30). Record each result in [playtest results](playtest-results.md) with the build, platform and what you saw. `verifiedOn` cannot be set until both sittings pass on the exact build.

**Where the build to test comes from.** The v0.4.0 download links work only after the release is published. Before that, take the JARs from CI, one download for both platforms: open the CI run linked in the pull request for the commit to be released (GitHub, signed in), scroll to **Artifacts**, download `mc-doggo-mod-platform-jars`, and unzip it. It holds `mc-doggo-mod-paper-0.4.0.jar` and `mc-doggo-mod-neoforge-0.4.0.jar`. Write the commit in the results row. After the release is published, use the download links in [Choose your JAR](#choose-your-jar).

**Sitting 1: Paper (about 25 minutes).** You need a Paper 26.3 server and a 26.3 client; cheats on. Command used below: `/data get entity @e[type=minecraft:wolf,limit=1,sort=nearest]` (stand next to the wolf).
1. Start the server **without** the Doggo JAR. Join. Tame a wild wolf with bones, name it Old with a name tag. A newly tamed 26.3 wolf stays standing, with or without Doggo: right-click it so that it sits. Check that it sits before you leave.
2. Go at least 300 blocks away from Old and from the world spawn (fly or `/tp`). Press F3 at Old before you leave and write down its X and Z. Check that you are not near spawn or Old.
3. Leave the game, stop the server, put the Paper JAR in `plugins/`, start the server. Expect: the console shows `Enabling MCDoggoMod v0.4.0` (Paper’s own line for every plugin; Doggo prints no line of its own), and `/plugins` lists MCDoggoMod. Failure: an error from the mod, or it is not listed.
4. Join. You are still far from Old. Expect: nothing on the action bar.
5. Fly or walk to Old’s coordinates; do not `/tp` onto it (a teleport can load its chunks before you count as online and the message is lost). Expect: on the action bar above the hotbar, `Dog breed <breed> (<role>)` with `Origin: Tamed before Doggo`. Failure: no message and no profile on Old (the data command shows no `mcdoggomod:profile`). Not a failure: Old already has a profile because it loaded while nobody was on, so the string ends with `|TAMED_BEFORE_DOGGO`. A profile without a message you saw says nothing about the message: write “inconclusive, repeat with a new wolf”, neither pass nor failure. Then repeat steps 1 to 5 with a new wolf, and tame that wolf **without** the Doggo JAR again (stop the server, remove the JAR, start, tame, and so on); with the mod loaded a new tame gets the ordinary origin at once.
6. Tame a new wild wolf with bones. Expect: the message above the hotbar without the origin, and the coat unchanged.
7. Tame a second wolf. Make sure both adults are standing, then feed both raw beef. Expect: a puppy with its own message, as soon as it appears. Do a second litter. Failure: a litter with no message.
8. Get a dog with Bring It (below). Sneak and use it with an empty main hand. Expect: a hopper screen named “Bring It”. Failure: nothing opens, or a different screen.
9. Pick up two different items and place one in each of the dog’s two slots (the first two). Expect: they stay there. Failure: an item goes into another slot.
10. Pick up a third item and click it on slot 3, then 4, then 5 (the three to the right of the dog’s). Expect: each refuses it and it stays on your cursor. Then try to drag it over all three, and press a number key over one with an item in that hotbar slot. Expect: the three stay empty. With an item in the off hand, press the swap key (F) over slot 3, then over slot 4. Expect: the off hand is still drawn, with the screen open, after closing it, and in your own inventory screen; the item is still there. Close the screen. Expect: you still have every item. Failure: a slot takes an item, or an item is gone.
11. Open the screen again. Shift-click one item out. Expect: it comes to your inventory. Put it back into the same slot by hand (a shift-click into the dog does nothing).
12. Leave the game and join again. Open the screen. Expect: both items in the same slots.
13. If a second account is at hand, let it sneak and use the same dog. Expect: nothing opens. (The rule is a core test; its use by the adapter has not been seen.)

**Sitting 2: NeoForge (about 30 minutes).** NeoForge 26.3.0.119 server with the Doggo JAR in `mods/` as the only mod, and a NeoForge client with the same JAR.
1. Start the server. Expect: the server log’s list of loaded mods includes MC Doggo Mod (`mc_doggo_mod`) 0.4.0; `/neoforge mods` should list it too. Doggo prints no line of its own. Failure: an error from the mod, or it is missing. Join. Tame a wild wolf with bones. Expect: the message above the hotbar, coat unchanged.
2. Do steps 7 to 12 of sitting 1 (both adults standing; two litters, Bring It screen, two items, the three spare slots, shift-click out and back, rejoin). The failures are the same.
3. Leave. Start a client **without** the Doggo JAR (NeoForge 26.3.0.119 with no mods). Join the same server. Expect: it joins with no screen about missing mods or versions. Failure: it is refused; copy the reason from the server log.
4. Tame a wild wolf. Expect: the message above the hotbar, with readable text, no raw key such as `mc_doggo_mod.…`.
5. Get a dog with Bring It and click an item on slots 3, 4 and 5 of its screen, as in step 10 of sitting 1. Expect: the same refusal without the mod on the client.
6. Optional, if time: the game’s own launcher with no loader, steps 3 to 5 again.

Total about 55 minutes. Write each result, the commit and what you saw in [playtest results](playtest-results.md). In all cases, copy the server log lines around any failure.

**Not on this list, because a server already proves it:** profile strings after a restart (the unusable-profile and import checks, runs 52029499895 and 52036400474, and the release workflow before it publishes); stored items kept over a restart, chunk unload and death, including with mob loot off and a cancelled death (the Bring It headless fixtures, `tests/headless/run-paper.sh` and `run-neoforge.sh`, run on both platforms during #45; they fill and read the two slot containers directly); the log warning for an unusable profile. What those runs did **not** cover is what is on the list: the sneak-and-use opening, the screen itself, clicking items in, and who may open it. Since [#73](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/73) the same fixtures also open the screen with the game’s mock player, click items into all five slots, and end it by the close button, a quit, a kick, the owner’s death, the owner and dog dying together, the owner changing world, the dog’s death, the dog changing hands, the owner going out of reach with the dog’s chunk unloading after it, and a server stop. The run that passed is named in [known issues](known-issues.md), DOG-INV-1; the release workflow runs them again before it publishes. They cannot show what a real client draws, or how a real connection ends.

**Getting a dog with Bring It quickly.** Its Companion perk comes from a Border Collie, Shetland Sheepdog, Australian Cattle Dog or Australian Shepherd. Border Collie takes the coats woods, rusty, spotted and striped, so tame a wolf of one of those coats and read the message; repeat until it names one of the four. Faster (not tried): after taming a Companion wolf, overwrite its profile by command. On Paper: `/data modify entity @e[type=minecraft:wolf,name=DoggoProbe,limit=1,sort=nearest] BukkitValues."mcdoggomod:profile" set value "2|border_collie|COMPANION|border_collie|border_collie|TAMED"`. On NeoForge use the path in the old-save section, ending `."mc_doggo_mod:profile".value`. If the command is refused, use the coats.

**Separate rows**
| Case | State |
| --- | --- |
| Moving a stopped world between Paper and NeoForge, [steps](#moving-a-world-between-paper-and-neoforge), 30 minutes | Optional. Not played in the v0.4.0 playtest; the release notes say so. |

## Choose your JAR

| Platform | Server and client versions |
| --- | --- |
| **Paper** | Paper 26.3 on the server. The build uses build 273’s API. Players join with a regular Minecraft Java 26.3 client. |
| **NeoForge** | NeoForge 26.3.0.119 or later in the 26.3.x series. Use the same NeoForge version and Doggo JAR on the server and on clients that have the mod. A client without the JAR joined in the AI agent's playtest ([results](playtest-results.md#v040-playtest)); no person has tried it ([sitting 2](#owners-playtest-list-for-v040)). |

[Download the Paper JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.4.0/mc-doggo-mod-paper-0.4.0.jar) · [Download the NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.4.0/mc-doggo-mod-neoforge-0.4.0.jar)

Start with a fresh test world or a copy of an existing one. Back up the world first; going back to v0.3.0 has not been tested. If you are testing an upgrade from v0.2.0 or v0.3.0, record a dog’s profile before upgrading the world and compare it after the upgrade on the same platform. A wolf that was tamed before Doggo and has no profile is assigned the next time it loads. Test new assignment logic on a new tame or puppy.

## Self-host on your computer

1. Create a Minecraft 26.3 server folder using Paper or the NeoForge server installer. Start the server once to generate its folders, then stop it before adding Doggo.
2. Put the **Paper** JAR in the server’s `plugins/` folder or the **NeoForge** JAR in its `mods/` folder. Create the platform’s folder if needed and start the server again.
3. Open Minecraft Java 26.3 on the same computer. Select **Multiplayer → Direct Connection** and enter `localhost:25565`. Replace `25565` if you configured a different server port.

For NeoForge single-player, put the Doggo mod JAR in the launcher instance’s `mods/` folder and open a **Singleplayer** world.

[Paper server setup](https://docs.papermc.io/paper/getting-started/) · [NeoForge server setup](https://docs.neoforged.net/user/docs/server/)

## Hosted multiplayer

Use these steps for a server you or your group rents or operates. The project does not run a public playtest server.

1. In your hosting panel, select **Minecraft Java 26.3** and set the server type to **Paper** or **NeoForge**. Stop the server while you upload the JAR.
2. Use the host’s file manager or file transfer to upload the **Paper** JAR to `plugins/` or the **NeoForge** JAR to `mods/`. Start the server and confirm Doggo loads in the console.
3. Copy the **Minecraft server address** from the hosting panel and share it with testers, including the port if the host lists one. If you use an allowlist, add each tester’s Minecraft username.
4. Players use **Multiplayer → Direct Connection** in the matching client and enter the address from the host. Keep the hostname and port together, for example `play.example.com:25565`.

## What to try

1. **Tame a wild wolf with bones.** Look for a breed and role above the hotbar. Its coat should stay the same.
2. **Breed two tamed adult wolves.** Feed each a vanilla breeding food, such as raw beef. The puppy should get its own breed and role announcement. It can happen to roll the same breed as a parent.
3. **Check persistence.** Name one test dog `DoggoProbe` and stand near it. With operator permissions or cheats enabled, run the command below and find the saved profile string beginning with `2|` (`1|` on a dog saved before v0.4.0). Restart the server or reopen the world, then run the command again near the same dog. The string should match.

```mcfunction
/data get entity @e[type=minecraft:wolf,name=DoggoProbe,distance=..8,limit=1,sort=nearest]
```

All American Dog has a 3% chance at each tame or birth. A small playtest can easily produce none. If one appears, include its profile so each trait slot’s source can be compared with the breed catalog.

## Announcement on the action bar

Covers DOG-TEST-3. The announcement text is pinned by a core test; this case checks that it reaches the player. A headless log check cannot capture the action bar, so a person has to look.

1. Tame a wild wolf with bones. Watch the action bar above the hotbar. It should read `Dog breed <breed> (<role>)`, for example `Dog breed Husky (Companion)`, or `Dog breed All American Dog (<role>)`.
2. Breed two tamed adult wolves and stay within sight of the first litter. When the puppy appears, the action bar should show its own announcement. The first litter is the case the earlier playtest missed, so do not skip it. Repeat for a second litter.
3. Record the platform, the build, what the action bar showed for each tame and each puppy, and whether any announcement was missing.

| Platform and build | Tame announcement | First litter's puppy | Second litter's puppy | Result |
|---|---|---|---|---|
| Paper 26.3 and NeoForge 26.3.0.119, v0.4.0, played by an AI agent, not a person ([results](playtest-results.md#v040-playtest)) | Shown on both | Shown on both (Paper: All American Dog, Service; NeoForge: Dachshund, Service) | Shown on both (Paper: Border Collie, Service; NeoForge: Labrador Retriever, Service) | Passed |

## Players without the mod on NeoForge

Covers DOG-TEST-4 and [requirement DOG-REQ-1](dog-system.md#requirements): a player without the mod may join a NeoForge server and gets the server tier. On Paper every player is without the mod, so [sitting 1](#owners-playtest-list-for-v040) covers it. This case is steps 3 to 6 of sitting 2 in full; play it once with each client.

- **Server:** NeoForge 26.3.0.119 with the Doggo JAR as the only mod.
- **Client A:** the game's own launcher, 26.3, with no loader.
- **Client B:** NeoForge 26.3.0.119 with an empty `mods/` folder.

1. Join the server. Expect: you are in the world, with no screen about missing mods or an incompatible server. Failure: you are refused; copy the reason from the server log.
2. Tame a wild wolf with bones. Expect: `Dog breed <breed> (<role>)` above the hotbar, and the coat unchanged. Failure: no message, or a raw key such as `mc_doggo_mod.…`.
3. Stand next to the dog and run the command below, with operator permissions. Write down the profile and the UUID.
4. Get [a dog with Bring It](#owners-playtest-list-for-v040). Sneak and use it with an empty main hand. Expect: a hopper screen named “Bring It”. Put an item in one of the first two slots, then click another item on slots 3, 4 and 5. Expect: the first stays, the other three slots refuse, and no item is lost.
5. Leave and join again, then restart the server and join once more. Expect, both times: the same profile and UUID as in step 3, and the item still in its slot.
6. Look through the server log. Expect: no error from the mod.

```mcfunction
/data get entity @e[type=minecraft:wolf,limit=1,sort=nearest] "neoforge:attachments"."mc_doggo_mod:profile".value
/data get entity @e[type=minecraft:wolf,limit=1,sort=nearest] UUID
```

The game's name tag names a Doggo dog as it names any wolf, with or without the mod on the client. If it is refused, that is a failure.

| Client and build | Joins | Message at a tame | Bring It screen | Same after rejoin and restart | Result |
|---|---|---|---|---|---|
| A, commit `7112e50`, played by an AI agent, not a person ([results](playtest-results.md#v040-playtest)) | Yes | Shown | Not recorded | Not recorded | Steps 1 and 2 passed |
| B, commit `7112e50`, played by an AI agent, not a person ([results](playtest-results.md#v040-playtest)) | Yes | Shown | Title readable; the rest not recorded | Not recorded | Steps 1 and 2 passed |
| A, played by a person | | | | | pending |
| B, played by a person | | | | | pending |

## NeoForge old-save migration playtest

The manual way. For v0.4.0 the owner chose an automatic test instead (card, 2026-12-26: “Yes, it replaces it (Recommended)”): it is the workflow `old-save-migration.yml` (Doggo #71), which makes a world with the published v0.2.0 and opens it twice on a real NeoForge 26.3 server. It is started by hand. ADR 0005 itself still requires this manual pass until the owner approves its proposed amendment; if that is not approved, this section is required again.

Use two test wolves in a disposable Minecraft 1.21.1 world. This exercises both a valid old profile and an unusable profile that must produce a warning. Never open the original test world in the newer version.

1. Start Minecraft 1.21.1 with Java 21, NeoForge 21.1.268, and the [Doggo v0.2.0 NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.2.0/mc-doggo-mod-neoforge-0.2.0.jar). Tame two naturally spawned wolves with bones. Name them `DoggoLegacyGood` and `DoggoLegacyBad` using name tags. Enable cheats or use an operator account.
2. Run the first command below to record the good wolf's scalar profile string. Run the second to give only the bad wolf an intentionally unsupported profile version. Run the third to record that wolf's UUID. Keep both wolves near the saved player position so their chunk loads after upgrading.
3. Save and exit 1.21.1. Copy the world into a separate Minecraft 26.3 instance with Java 25, NeoForge 26.3.0.119, and the v0.4.0 NeoForge JAR (or, before the release is published, the JAR that CI builds from the release commit: on GitHub, the Actions tab, the green CI run for that commit, artifact `mc-doggo-mod-platform-jars`; signed in). Open the copy and run the last two commands below. The good wolf should retain its name, coat, and exact profile string. The bad wolf should still exist with the original unusable string retained in the new attachment shape. Look for a warning giving its UUID, the Doggo attachment key, and `Unknown dog profile format`.
4. Save, restart in 26.3, and recheck both stored strings and the wolves. Record the versions, artifact head, before and after values, and the relevant warning in the review.

```mcfunction
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyGood,limit=1] "neoforge:attachments"."mc_doggo_mod:profile"
/data modify entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] "neoforge:attachments"."mc_doggo_mod:profile" set value "9|husky|COMPANION|husky|husky"
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] UUID
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyGood,limit=1] "neoforge:attachments"."mc_doggo_mod:profile".value
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] "neoforge:attachments"."mc_doggo_mod:profile".value
```

## Dog tag

Covers DOG-TEST-6 ([design](design/dog-tag-item.md)). Play it on Paper and on NeoForge; on NeoForge once with a client that doesn't have the mod. You need a second player for step 5. The server checks in `tests/headless/dog-tag` cover the rules; these steps are about what a person sees.

1. Put a name tag and an ink sac in a crafting grid. Expect: one “Dog Tag” that looks like a name tag, with “Use it on your own dog” under its name. Failure: no result, or a compass or a missing picture.
2. Tame a wolf, note the place, and use the dog tag on it. Expect: one dog tag is used up, and the dog doesn't sit or stand up.
3. Look at the dog from a few blocks away. Expect: `<breed> · Owner: <you>` above the hotbar, steady, and it fits on the screen at your GUI scale. Look away: it fades.
4. Look at the dog, sneak, and press the swap-hands key (F) with both hands empty. Expect: a window “Dog Tag” with one line each for name, owner, breed, role, quirk and each perk level, then `Tamed: Day …` with the place you noted. The day is the one on the debug screen (F3). OK or Escape closes it. Failure: the dog sits or stands up, or Bring It opens.
5. Let the second player do steps 3 and 4. Expect: the same. Let them use a dog tag on the dog, and on a dog of yours without one. Expect: `Only this dog's owner can put a dog tag on it.`, and they keep the item. Their shears leave the tag on.
6. Use a second dog tag on your tagged dog. Expect: `This dog already wears a dog tag.`, and you keep the item.
7. Use a named name tag of the game on the tagged dog. Expect: the dog has the name, and the line starts with it.
8. Breed two dogs and put a dog tag on the puppy. Expect: `Born: …` in its window, not `Tamed`.
9. Tame another dog and look at the tagged one at once. Expect: the breed and role message stays until it fades, then the line comes.
10. You need a world with a dog of yours from v0.4.0 or earlier. Stop the game or server, open a copy of that world with this build, put a dog tag on the dog and open its window. Expect: `Born or tamed: unknown`. No such world: write “not tried”.
11. Restart the server or reopen the world. Expect: the same name, tag and window text.
12. Use shears on the tagged dog, once with wolf armor on it and once without. Expect: first the armor comes off, then the tag. The tag is a normal “Dog Tag” and works again.
13. On a dog you can lose: note its window, then let it die, best in the Nether. Expect: one “Dog Tag Memorial” with gray text and a gray piece of metal as its picture, the same lines as the window, and `Died: …` with the place and `in the Nether`.
14. Use the memorial on a dog, and put it in an anvil and type a name. Expect: it doesn't go on, and the anvil gives no result.

| Platform, client and build | Steps passed | What was different | Result |
|---|---|---|---|
| Paper 26.3 | | | pending |
| NeoForge 26.3.0.119, client with the mod | | | pending |
| NeoForge 26.3.0.119, client without the mod | | | pending |

## Ankle Biter and Sleeping Guardian

Covers DOG-PERK-1 ([design](design/companion-perks.md)). **Not in the v0.4.0 release:** take the JARs from the CI run of the newest commit on `main`, as described [above](#owners-playtest-list-for-v040), and write that commit in the results row. Play it on Paper and on NeoForge. Chihuahua, Pomeranian, Dachshund and Terrier have Ankle Biter; Belgian Malinois, German Shepherd, Mastiff and Great Pyrenees have Sleeping Guardian. You need one of each, and a dog with another perk. The server checks in `tests/headless/perks` measure the damage; these steps are about what a person sees. Use normal difficulty, and, except in steps 4 to 6, hit each mob once yourself with an empty hand so that the dog joins in. Use one dog and a fresh mob each time, and keep the other dogs sitting far away, so that every bite you count is from the dog you test.

1. Take the dog with Ankle Biter to a spider. Expect: dead after 2 bites (16 health, 12 a bite). The dog with another perk needs 4.
2. The same with a baby zombie. Expect: 2 bites.
3. The same with a grown zombie. Expect: no faster than with the other dog, 5 or 6 bites.
4. Let a spider hurt you, don't hit it yourself, and let the dog with Ankle Biter kill it. Expect: experience drops, as after any kill by your dog.
5. Stand the dog with Sleeping Guardian up about five blocks from a bed in the open, at night, with a second player who stays awake. Lie down when the game lets you, and let the second player lead a zombie without armor to the bed. Hit nothing. Expect: once the zombie is within two blocks of the bed, the dog runs to it by itself, bites, and kills it in 3 bites. Then the same with the dog with another perk and a fresh zombie. Expect: it stays. No server check covers that the dog gets there and bites. If you don't get that far, write “not tried”.
6. The same with the Sleeping Guardian told to sit. Expect: it stays sitting, and the zombie wakes you.
7. The same, with the dog standing, and a fresh zombie each time. Expect: the dog stays for a zombie with a name (name tag), for one on a lead (the game doesn't let you lead a hostile mob: only a plugin, a mod or a command does), for a zombie villager that you are curing (Weakness and a golden apple), for a calm enderman and for a calm zombified piglin. Then anger the enderman (look at it) or hit the piglin yourself before you lie down. Expect: the dog goes for it once you sleep and it is within two blocks of the bed. Rulings 7 and 8 of [section 9](design/companion-perks.md#9-what-the-owner-decided). Write “not tried” for what you could not set up.
8. The same as step 5, and wake up while the dog is running at the zombie, without killing it. Do it twice: once before the zombie has touched the dog, and once after it has bitten the dog. Expect both times: the dog lets go at once and comes back to you by itself, and does not chase the zombie on. Then let the zombie hit the dog or you again, after you woke. Expect: the dog defends itself, as any dog does. Ruling 9. No server check covers the walk back.

| Platform and build | Steps passed | What was different | Result |
|---|---|---|---|
| Paper 26.3 | | | pending |
| NeoForge 26.3.0.119 | | | pending |

## Sonic Bark, Cuddle Buddy and Water Dog

Covers DOG-PERK-1 ([design](design/companion-perks.md#4-sonic-bark-cuddle-buddy-water-dog)). **Not in the v0.4.0 release:** take the JARs from the CI run of the newest commit on `main`, as described [above](#owners-playtest-list-for-v040), and write that commit in the results row. Play it on Paper and on NeoForge, and once with a client without the mod. Husky, Malamute, American Eskimo Dog and Samoyed have Sonic Bark; Bernese Mountain Dog, Dalmatian, Vizsla and Havanese have Cuddle Buddy; Golden Retriever, Newfoundland, Labrador Retriever and Poodle have the perk Water Dog.

1. Let the dog with Sonic Bark sit on flat ground at night and stand behind it. Let a zombie come. Expect: at about four blocks you hear one deep, loud bark, the zombie flies back about five blocks, and the dog stays sitting. Say whether you would know that bark from an ordinary one.
2. Let the zombie come again. Expect: no second bark for 30 seconds, then another.
3. Walk past the same dog with a cow or another player. Expect: no bark.
4. Lose some health, stand within four blocks of the dog with Cuddle Buddy, and have an empty stomach so that food doesn't heal you. Expect: the Regeneration icon, and half a heart about every two and a half seconds. With two such dogs: no faster.
5. Walk away. Expect: the icon is gone within five seconds.
6. Dive with the dog with the perk Water Dog for longer than 15 seconds while you have Water Breathing. Expect: the dog takes no damage.
7. Dive with it without any effect and go up for air in time. Expect: the dog takes no damage before you would.
8. Stay out of the water while the dog is held under it. Expect: it drowns as any wolf does.
9. Let the dog with Sonic Bark sit, and let a zombie stand behind a wall of two blocks' depth, a floor or a closed door, within four blocks of the dog. Expect: no bark, no push. Open the wall, or let the zombie walk round it. Expect: the bark at once. Ruling 6.
10. Let the dog with Sonic Bark sit with, within four blocks and in the open, one after the other: a zombie with a name (name tag), a zombie on a lead (only a plugin, a mod or a command can do that; otherwise “not tried”), a zombie villager that you are curing (Weakness and a golden apple). Expect: no bark for any. Then a fresh plain zombie. Expect: the bark. Ruling 7.
11. The same with a calm enderman (do not look at its eyes) and a calm zombified piglin. Expect: no bark. Then anger the enderman by looking at it, or hit the piglin. Expect: the bark once it is angry at you or at the dog. Ruling 8.

| Platform and build | Steps passed | What was different | Result |
|---|---|---|---|
| Paper 26.3 | | | pending |
| NeoForge 26.3.0.119 | | | pending |

## Quirks

Covers DOG-QUIRK-1 ([design](design/quirks.md)). **Not in the v0.4.0 release:** take the JARs from the CI run of the newest commit on `main`, as described [above](#owners-playtest-list-for-v040), and write that commit in the results row. Play it on Paper and on NeoForge, and once with a client without the mod. Use one dog at a time: the next dog waits 20 seconds. The dog must be standing and in full health. Breeds: Border Collie (1), Mastiff (2), Terrier (3), Husky (4), Dalmatian (5), Poodle (6), or any breed whose tag shows the quirk.

1. **Agility Marathoner.** Sprint 200 blocks with the dog, then stand still on open ground. Expect: after five to six seconds the dog runs two laps about three blocks out, hops once and pants. It doesn't push you.
2. **Commander at Arms.** Stand still and use `/time set 12000`. Expect: within seven seconds the dog comes, sits one block away, looks at you, barks once and gets up after five seconds. Nothing more until the next sunset.
3. **Small Prey Hunter.** Stand near a loose chicken with the dog within six blocks of it. Expect: the dog freezes, creeps, pounces, lands short and sneezes. The chicken is unhurt and doesn't run.
4. **Snow Floofer.** Stay in the snow with the dog for ten seconds. Expect: the dog shakes itself with snowflakes. Say whether the water drops of the game's own shake look wrong.
5. **Stage 5 Clinger.** Tell the dog to sit, or it follows you. Go more than 100 blocks away for over five minutes, without leaving the server, and walk back. Within a minute of coming near, let it stand up. Expect, a second or so later: whining, one circle around you, three hearts, and the dog sits one block away for five seconds.
6. **Splash Zone.** Let the dog swim for some seconds, then walk about 12 blocks away on land. Expect: it comes out without shaking, trots to you and shakes there, with a splash. Within the next three minutes it shakes at the shore, as any dog does.
7. **Danger.** Expect each time: the dog stays out of it. Take a fresh dog for each repeat, or wait: step 3 works again after five minutes, step 5 after ten.
   - Repeat step 5 with the dog's circle leading through a lit Nether portal. Expect: it turns back or stops before the portal.
   - Repeat step 3 with the chicken less than three blocks from the dog, and lava, a hole, an open trapdoor or a ladder shaft between them. Expect: it leaps on the spot and sneezes.
   - Repeat step 3 with the chicken four to six blocks away, and a row of lava or open trapdoors between them that the dog can't walk around. Expect: it freezes for a second and stays there. It doesn't creep, leap or sneeze.
   - Repeat step 2 with `/time set 36000`, the sunset of the next day, as a Commander does this once a day (for another try: 60000). Have a closed trapdoor in the floor between the dog and you, and open it while the dog walks up. Expect: it stops before the trapdoor, and doesn't sit or bark.
8. During any of these, tell the dog to sit, then repeat and hit a zombie. Expect: it sits and stays, or fights, at once.

| Platform and build | Steps passed | What was different | Result |
|---|---|---|---|
| Paper 26.3 | | | pending |
| NeoForge 26.3.0.119 | | | pending |

## Moving a world between Paper and NeoForge

Optional. Stop both servers and work on a copy. Use the same Minecraft version. Copy the world including `doggo-transfer-backups/`. Moving from Paper to NeoForge also needs six world files moved first: see [Moving a world from Paper 26.3 back to NeoForge](dog-system.md#platform-integration).

1. On the source, have a dog with Bring It and an item in each slot, plus a dog without it. Record both profile strings and the item stacks. Stop the server.
2. Start the other platform on the copy. Join, find both dogs, and read their profile strings again: they match. Open Bring It: both stacks are in the same slots with the same names.
3. Restart and check once more. Do the other direction as well if you have time.

## Report a problem

Include your platform, Minecraft and loader or server version, Doggo version or commit, steps to reproduce, and what you saw. For a profile issue, include the saved profile if you can retrieve it. Share only the relevant log excerpt.

[Open a GitHub issue](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/new)

## Experimental breed skins

A Minecraft 26.3 probe verified that a datapack-defined wolf variant can carry custom texture IDs to the vanilla client. A separate Paper playtest needs to verify rendering, puppy births, and save/restart with a server resource pack. Use vanilla coats for this release. [Technical notes](dog-system.md#breed-appearance-experiment)
