# Doggo Breeds

A Minecraft Java Edition 1.21.1 mod for Fabric.

**[Download Doggo Breeds v0.1.0 (.jar)](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/download/v0.1.0/doggo-breeds-0.1.0.jar)**

## Quick install

1. Set up Fabric Loader 0.16.14 or newer for Minecraft Java Edition 1.21.1 with Java 21. [Fabric installation guide](https://docs.fabricmc.net/players/installing-fabric/)
2. Place `doggo-breeds-0.1.0.jar` in your Fabric instance's `mods` folder. Create the folder if it doesn't exist.
3. Select the Fabric profile in the Minecraft Launcher and click **Play**.

For multiplayer, install the same JAR in the server's `mods` folder and on each player's client.

## Playing

- Tame a wolf with bones. Each new dog has an equal chance of becoming any of the 13 breeds. The taming message names the breed and its quirk.
- Stand two adult tamed dogs up, bring them close together, and feed both a vanilla wolf breeding food such as raw beef until hearts appear. Feed injured dogs enough to heal them first. Each puppy gets either parent's breed with a 50/50 chance, along with that breed's coat, size, and quirk. Two parents of the same breed always have that breed of puppy.
- Puppies grow normally. The three toy-sized breeds stay small as adults. Existing tamed wolves receive a stable breed the first time the mod loads them from a save.

| Breed | Adult scale | Quirk |
| --- | ---: | --- |
| Husky | 1.00× | Takes 75% less freezing damage |
| Golden Retriever | 1.05× | Heals half a heart every five seconds while sitting within four blocks of its owner |
| German Shepherd | 1.10× | Gains 3 armor points |
| Samoyed | 1.00× | Retains more movement speed on slowing blocks like soul sand |
| Bernese Mountain Dog | 1.19× | Resists 45% of knockback |
| Newfoundland | 1.25× | Moves more easily through water |
| Dalmatian | 1.00× | Gains 0.045 movement speed |
| Alaskan Malamute | 1.14× | Steps up full blocks |
| Belgian Malinois | 1.02× | Deals 2 extra attack damage |
| Mastiff | 1.30× | Gains 4 extra hearts |
| Pomeranian | 0.58× | Growls when it first spots a hostile mob within six blocks while sitting |
| Chihuahua | 0.50× | Can fall two extra blocks before taking damage |
| Terrier | 0.68× | Adds 0.75 knockback to bites |

## Building

Run `./gradlew build` on macOS or Linux or `.\gradlew.bat build` on Windows with Java 21. The mod JAR goes in `build/libs`. To launch a local development client, use the `runClient` task.
