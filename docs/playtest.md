# Playtest MC Doggo Mod

Use the **v0.4.0 prerelease for Minecraft Java Edition 26.3** with Java 25. This build assigns and saves a dog’s breed, role, quirk, and perk sources, including for wolves tamed before Doggo. The dog keeps its vanilla coat. The Bring It perk works; other perk effects and quirk behavior are still in development. [Release notes](release-notes/v0.4.0.md) · [Playtest results](playtest-results.md)

## Owner’s playtest list for v0.4.0

Only what needs eyes in the game. Each case is described in the section named. Times are estimates (about 2 hours in all, plus 30 minutes optional). Record each result in [playtest results](playtest-results.md) with the build, platform and what you saw. `verifiedOn` cannot be set until the first two pass on the exact build.

| # | Case | Steps in | Expect | About |
| --- | --- | --- | --- | --- |
| 1 | Paper: tame, breed, restart | [What to try](#what-to-try) | Breed and role on the action bar at the tame and at the puppy; the profile string matches after a restart | 20 min |
| 2 | NeoForge: the same (DOG-TEST-1) | [What to try](#what-to-try) | Same as case 1 | 20 min |
| 3 | Action bar, first litter and a wolf tamed before Doggo | [Announcement on the action bar](#announcement-on-the-action-bar) | Each tame and each puppy shows its own message; an already-tamed wolf shows `Origin: Tamed before Doggo` when its owner is online as it loads | 15 min (the tames and litters can be done during cases 1 and 2) |
| 4 | NeoForge old-save pass (F3) | [NeoForge old-save migration playtest](#neoforge-old-save-migration-playtest) | The good wolf keeps its name, coat and exact profile; the bad wolf keeps its unusable string and the log warns with its UUID | 40 min |
| 5 | NeoForge server, client without the mod | [Joining a NeoForge server without the mod](#joining-a-neoforge-server-without-the-mod) | Joins with no mod or version screen; the breed message shows; no raw translation keys | 15 min |
| 6 | Bring It screen | [Bring It](#bring-it) | Owner opens a hopper screen with two usable slots; a second player cannot; items survive leaving, rejoining and a restart | 15 min |
| 7 (optional) | Move a stopped world between Paper and NeoForge | [Moving a world](#moving-a-world-between-paper-and-neoforge) | Profile and Bring It items are the same on the other platform | 30 min |

If case 7 is not run, the release notes already say it has not been seen on screen.

## Choose your JAR

| Platform | Server and client versions |
| --- | --- |
| **Paper** | Paper 26.3 on the server. The build uses build 273’s API. Players join with a regular Minecraft Java 26.3 client. |
| **NeoForge** | NeoForge 26.3.0.119 or later in the 26.3.x series. Use the same NeoForge version and Doggo JAR on the server and on clients that have the mod. A client without the JAR is expected to join too, but nobody has tried it yet ([case 5](#joining-a-neoforge-server-without-the-mod)). |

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
3. **Check persistence.** Name one test dog `DoggoProbe` and stand near it. With operator permissions or cheats enabled, run the command below and find the saved profile string beginning with `1|`. Restart the server or reopen the world, then run the command again near the same dog. The string should match.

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
| _not run_ | | | | |

## NeoForge old-save migration playtest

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

## Joining a NeoForge server without the mod

Covers DOG-TEST-4 and the [design](design/neoforge-client-optional.md#3-the-on-screen-pass). Server: NeoForge 26.3.0.119 with the Doggo JAR as the only mod; the log says the mod loaded.

1. Join with the game's own launcher, 26.3, no loader (case A). Then join with NeoForge 26.3.0.119 without the Doggo JAR (case B). Both should join with no screen about missing mods or an incompatible server. If one is refused, copy the reason from the server log.
2. In each, tame a wild wolf with bones. The breed and role message shows above the hotbar and every text is readable (no raw key such as `mc_doggo_mod.something`).
3. Read the saved profile on the server with the command in [What to try](#what-to-try), once now, once after the player leaves and rejoins, once after a server restart. The string is the same each time.
4. The server log has no error from the mod.

## Bring It

Covers the on-screen pass for DOG-D-21. Tame wolves until one has Bring It (its Companion perk comes from a Border Collie, Shetland Sheepdog, Australian Cattle Dog or Australian Shepherd; an All American Dog can get it from any of them). Use two accounts and two differently named items.

1. As the owner, sneak and use the dog with an empty main hand. A hopper screen named “Bring It” opens. Put an item in a slot by picking it up and placing it (not shift-click); it goes only into the dog’s two slots.
2. A second player does the same on that dog: nothing opens, and nothing can be taken.
3. Leave the screen, leave the world and rejoin, then restart the server. The items are still there, in the same slots.
4. With the screen closed, kill the dog (`/kill`) with mob loot off (`/gamerule` for mob loot): the stored items still drop.
5. Record platform, build, what you saw and the log lines.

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
