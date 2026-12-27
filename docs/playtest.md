# Playtest MC Doggo Mod

Use the **v0.4.0 prerelease for Minecraft Java Edition 26.3** with Java 25. This build assigns and saves a dog’s breed, role, quirk, and perk sources, including for wolves tamed before Doggo. The dog keeps its vanilla coat. The Bring It perk works; other perk effects and quirk behavior are still in development. [Release notes](release-notes/v0.4.0.md) · [Playtest results](playtest-results.md)

## Owner’s playtest list for v0.4.0

Only what needs eyes in the game, as two sittings, one path through the game each. Times are estimates. Record each result in [playtest results](playtest-results.md) with the build, platform and what you saw. `verifiedOn` cannot be set until both sittings pass on the exact build.

**Not on this list, because a server already proves it:** profile strings after a restart (the unusable-profile and import checks, runs 52029499895 and 52036400474, and the release workflow before it publishes); stored items kept over a restart, chunk unload and death, including with mob loot off and a cancelled death (the Bring It headless fixtures, `tests/headless/run-paper.sh` and `run-neoforge.sh`, run on both platforms during #45; they fill and read the two slot containers directly, with no player and no screen, and the release workflow does not run them); the log warning for an unusable profile. What those fixtures did **not** cover is what is on the list: the sneak-and-use opening, the screen itself, clicking items in, and who may open it.

**Sitting 1: Paper (about 20 minutes).** Start the server **without** the Doggo JAR.
1. Tame one wolf (call it Old) and stop the server. Add the Paper JAR, start, join. When Old loads, the action bar says `Dog breed <breed> (<role>)` with `Origin: Tamed before Doggo`. If it does not show, leave and rejoin near Old once.
2. Tame a new wolf with bones: the same message, without the origin, above the hotbar. The coat does not change.
3. Breed two tamed adults (raw beef). The first litter’s puppy shows its own message. Do a second litter.
4. Get a dog with Bring It (below). Sneak and use it with an empty main hand: a hopper screen named “Bring It” opens. Place an item in each of two slots by picking up and placing (also try shift-click out). Leave and rejoin: the items are there. If a second account is at hand, it should not be able to open the screen (the rule is a core test; the adapter’s use of it has not been seen).

**Sitting 2: NeoForge (about 30 minutes).** Server: NeoForge 26.3.0.119 with the Doggo JAR as the only mod.
1. Join with the Doggo JAR. Do steps 2 to 4 of sitting 1 (tame, first litter and a second, Bring It screen).
2. Join with a client that has no Doggo JAR: NeoForge 26.3.0.119 without it, then, if time allows, the game’s own launcher with no loader. It joins with no mod or version screen. Tame a wolf: the message shows with no raw translation key. If a client is refused, copy the reason from the server log.

**Getting a dog with Bring It quickly.** Its Companion perk comes from a Border Collie, Shetland Sheepdog, Australian Cattle Dog or Australian Shepherd. Border Collie takes the coats woods, rusty, spotted and striped, so tame a wolf of one of those coats and read the message; repeat until it names one of the four. Faster (not tried): after taming a Companion wolf, overwrite its profile by command. On Paper: `/data modify entity @e[type=minecraft:wolf,name=DoggoProbe,limit=1,sort=nearest] BukkitValues."mcdoggomod:profile" set value "2|border_collie|COMPANION|border_collie|border_collie|TAMED"`. On NeoForge use the path in the old-save section, ending `."mc_doggo_mod:profile".value`. If the command is refused, use the coats.

**Separate rows**
| Case | State |
| --- | --- |
| Moving a stopped world between Paper and NeoForge, [steps](#moving-a-world-between-paper-and-neoforge), 30 minutes | Optional. If not run, the release notes already say it has not been seen on screen. |

## Choose your JAR

| Platform | Server and client versions |
| --- | --- |
| **Paper** | Paper 26.3 on the server. The build uses build 273’s API. Players join with a regular Minecraft Java 26.3 client. |
| **NeoForge** | NeoForge 26.3.0.119 or later in the 26.3.x series. Use the same NeoForge version and Doggo JAR on the server and on clients that have the mod. A client without the JAR is expected to join too, but nobody has tried it yet ([sitting 2](#owners-playtest-list-for-v040)). |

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

The manual way. For v0.4.0 the owner chose an automatic test instead (card, 2026-12-26: “Yes, it replaces it (Recommended)”): it is the workflow `old-save-migration.yml` (Doggo #71), which makes a world with the published v0.2.0 and opens it twice on a real NeoForge 26.3 server. It is started by hand.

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
