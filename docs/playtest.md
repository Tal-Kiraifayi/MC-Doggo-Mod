# Playtest MC Doggo Mod

The current download is **v0.2.0 for Minecraft Java Edition 1.21.1**. Use Java 21. This build assigns and saves a dog’s breed, role, quirk, and perk sources. The dog keeps its vanilla coat. Quirk behavior and perk effects are still in development.

## Choose your JAR

| Platform | Server and client versions |
| --- | --- |
| **Paper** | Paper 1.21.1 on the server. Players join with a regular Minecraft Java 1.21.1 client. |
| **NeoForge** | NeoForge 21.1.268 or later in the 21.1.x series. Use the same NeoForge version and Doggo JAR on the server and participating clients. |

[Download the Paper JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.2.0/mc-doggo-mod-paper-0.2.0.jar) · [Download the NeoForge JAR](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.2.0/mc-doggo-mod-neoforge-0.2.0.jar)

Start with a fresh test world or a copy of an existing one. Dogs already tamed before installation retain their vanilla behavior. Test the new assignment logic on a new tame or puppy.

## Self-host on your computer

1. Create a Minecraft 1.21.1 server folder using Paper or the NeoForge server installer. Start the server once to generate its folders, then stop it before adding Doggo.
2. Put the **Paper** JAR in the server’s `plugins/` folder or the **NeoForge** JAR in its `mods/` folder. Create the platform’s folder if needed and start the server again.
3. Open Minecraft Java 1.21.1 on the same computer. Select **Multiplayer → Direct Connection** and enter `localhost:25565`. Replace `25565` if you configured a different server port.

For NeoForge single-player, put the Doggo mod JAR in the launcher instance’s `mods/` folder and open a **Singleplayer** world.

[Paper server setup](https://docs.papermc.io/paper/getting-started/) · [NeoForge server setup](https://docs.neoforged.net/user/docs/server/)

## Hosted multiplayer

Use these steps for a server you or your group rents or operates. The project does not run a public playtest server.

1. In your hosting panel, select **Minecraft Java 1.21.1** and set the server type to **Paper** or **NeoForge**. Stop the server while you upload the JAR.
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

## Report a problem

Include your platform, Minecraft and loader or server version, Doggo version or commit, steps to reproduce, and what you saw. For a profile issue, include the saved profile if you can retrieve it. Share only the relevant log excerpt.

[Open a GitHub issue](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/new)

## Experimental breed skins

A Minecraft 26.3 probe verified that a datapack-defined wolf variant can carry custom texture IDs to the vanilla client. A Paper playtest with a server resource pack still needs to verify rendering, puppy births, and save/restart. The current 1.21.1 playtest does not require a resource pack. [Technical notes](dog-system.md#breed-appearance-experiment)
