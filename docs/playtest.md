# Playtest MC Doggo Mod

Use the **v0.3.0 prerelease for Minecraft Java Edition 26.3** with Java 25. This build assigns and saves a dog’s breed, role, quirk, and perk sources. The dog keeps its vanilla coat. Quirk behavior and perk effects are still in development. [Playtest results](playtest-results.md)

## Choose your JAR

| Platform | Server and client versions |
| --- | --- |
| **Paper** | Paper 26.3 on the server. The build uses build 273’s API. Players join with a regular Minecraft Java 26.3 client. |
| **NeoForge** | NeoForge 26.3.0.119 or later in the 26.3.x series. Use the same NeoForge version and Doggo JAR on the server and participating clients. |

[Download the Paper JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.3.0/mc-doggo-mod-paper-0.3.0.jar) · [Download the NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.3.0/mc-doggo-mod-neoforge-0.3.0.jar)

Start with a fresh test world or a copy of an existing one. If you are testing an upgrade from v0.2.0, record a dog’s profile before upgrading the world and compare it after the upgrade on the same platform. Test new assignment logic on a new tame or puppy.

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
3. Save and exit 1.21.1. Copy the world into a separate Minecraft 26.3 instance with Java 25, NeoForge 26.3.0.119, and a NeoForge JAR built from `main`: the fix is merged and in no release yet, and each successful CI build on `main` uploads the JARs as the artifact `mc-doggo-mod-platform-jars` (on GitHub, the Actions tab, the latest green CI run on `main`; signed in). Open the copy and run the last two commands below. The good wolf should retain its name, coat, and exact profile string. The bad wolf should still exist with the original unusable string retained in the new attachment shape. Look for a warning giving its UUID, the Doggo attachment key, and `Unknown dog profile format`.
4. Save, restart in 26.3, and recheck both stored strings and the wolves. Record the versions, artifact head, before and after values, and the relevant warning in the review.

```mcfunction
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyGood,limit=1] "neoforge:attachments"."mc_doggo_mod:profile"
/data modify entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] "neoforge:attachments"."mc_doggo_mod:profile" set value "9|husky|COMPANION|husky|husky"
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] UUID
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyGood,limit=1] "neoforge:attachments"."mc_doggo_mod:profile".value
/data get entity @e[type=minecraft:wolf,name=DoggoLegacyBad,limit=1] "neoforge:attachments"."mc_doggo_mod:profile".value
```

## Report a problem

Include your platform, Minecraft and loader or server version, Doggo version or commit, steps to reproduce, and what you saw. For a profile issue, include the saved profile if you can retrieve it. Share only the relevant log excerpt.

[Open a GitHub issue](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/new)

## Experimental breed skins

A Minecraft 26.3 probe verified that a datapack-defined wolf variant can carry custom texture IDs to the vanilla client. A separate Paper playtest needs to verify rendering, puppy births, and save/restart with a server resource pack. Use vanilla coats for this release. [Technical notes](dog-system.md#breed-appearance-experiment)
