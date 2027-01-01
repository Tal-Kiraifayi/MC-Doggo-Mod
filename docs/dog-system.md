# Dog system specification

The [breed planner](design/Minecraft%20Dog%20Breed%20Planner%20-%20Companion%20Perks.xlsx) is the editable source for coat eligibility, breed quirks, and perk assignments. This document defines how the system applies those entries. **Draft** marks proposed behavior. A shared Java core supplies the rules to Paper and NeoForge.

## Requirements

**DOG-REQ-1. Two capability tiers.** Doggo has a server tier and a client tier. The server tier runs on Paper and NeoForge and includes breeds, roles, behavior, perks, and the tame-time announcement. A modded NeoForge client adds a dog tag with owner, name, breed, role, quirk, traits, hover definitions, and origin. There is no full dog-info feature for unmodded clients. Owner, DT-1, 2026-12-08: “C, that way if they want to get in, they mod and have real support”. Owner, DT-2, 2026-12-08: “A I think it matches the spirit in the similar vein of the NeoForge. We want people to use this and enjoy it if we host it on the server to enjoy an enhanced dog experience. But if they truly want the dog owner experience, that's when they're going to want to just move to NeoForge then and have the full experience.” Traced to: DT-1, DT-2, [ADR 0012](decisions/0012-dog-tag-and-player-tiers.md); recorded as owner decision DOG-D-5 ([issue #29](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/29)). Each plan item names its tier, and the server tier must work with an unmodded client ([proposed tiers](plan-item-tiers.md)).

Reading (orchestrator, not yet confirmed by the owner): requirement numbering starts here with the prefix DOG-REQ; existing rules stay unnumbered until they are next changed; the owner may choose another scheme.

**Amended 2026-12-30 ([ADR 0014](decisions/0014-dog-tag-item.md)).** The server tier also has a dog tag item. A dog that wears one shows its name, owner, breed, role and traits to every player, without the mod too. Below, “dog tag” means that item; the client tier's screen (#28) needs another name. A vanilla name tag is never refused.

**DOG-REQ-2. Dog tag item.** Made from a name tag and an ink sac. Only the dog's owner can put it on; a dog can wear it and have a name. A look shows a short line; a window shows name, owner, breed, role, quirk, each perk slot, and when and where the dog was born or tamed. The owner takes it off with shears. When the dog dies it drops as a memorial. It is saved beside the profile. Rules, texts and storage: [design](design/dog-tag-item.md). Owner, 2026-12-30.

## Initialize a dog

Run initialization once per entity when a wild wolf is successfully tamed or a tamed puppy is born. Read the entity’s current vanilla coat. For a puppy, use the coat it actually has at birth. The coat stays on the entity. Both events use the same rolls. A puppy gets a fresh breed, role, and trait assignment from those rolls.

1. Roll a uniformly random integer from 1 to 100. Results **1–3** make the dog an **All American Dog** (AAD). On **4–100**, select from the coat’s normal breed pool in step 3.
2. Independently roll another uniformly random integer from 1 to 100 to assign the dog’s role. Both draws can return the same number.

   | Roll | Role | Chance | Perk slots |
   | --- | --- | ---: | --- |
   | 1–59 | Companion | 59% | Lv 1 |
   | 60–90 | Service | 31% | Lv 1 and Lv 2 |
   | 91–100 | Working | 10% | Lv 1, Lv 2, and Lv 3 |

3. Assign the breed, quirk, and granted perk slots.
   - **Normal breed.** Build the list of breeds eligible for the entity’s actual coat, excluding AAD. Roll one uniform index into that list. The selected breed supplies the quirk and each perk slot the role grants.
   - **AAD.** Build the full list of non-AAD breeds across all coats, with each breed appearing once. Number it from 1 to X − 1, where X is the total breed count including AAD. The planner currently has 25 breeds, giving a range of 1–24. Draw an independent uniform index for the quirk and another for each perk slot the role grants. Copy the corresponding quirk or same-tier perk from each chosen breed. A breed can be drawn more than once. A shared trait is more likely when more breeds supply it.
4. Persist the result on or alongside the wolf and mark initialization complete. Chunk loads, restarts, and duplicate detection of the original event must preserve the assignment.

Under DOG-D-18, an already-tamed wolf with no Doggo profile uses the same rolls from its vanilla coat on its next load. Its assignment shows `Origin: Tamed before Doggo` when the owner is online. Profile v2 adds an origin field after the perk sources. New tames and pups have their respective origins. Existing v1 profiles retain their data and report unknown origin.

For example, a Pale wolf with rolls of 42 and 75 is Service and selects one Pale breed. If it rolls Husky, it gets Snow Floofer, Sonic Bark, and the Husky Service slot. A Working AAD can get a Poodle Lv 1 perk, a Husky Lv 2 perk, and a Bernese Mountain Dog Lv 3 perk, plus an independently rolled quirk. Higher-tier slots in this example identify the source even while the planner’s corresponding perk cells are blank.

### Roles are fixed after tame or birth

DOG-D-19, owner, 2026-12-09: “Fixed for now (Recommended)”. Card text: “Role set at tame or birth; revisit after playtesting, like the breed numbers”. A dog keeps the role it was given at tame or birth. There is no role promotion for now. Revisit after playtesting, together with the breed numbers. [ADR 0007](decisions/0007-breed-model-as-data.md#consequences) · [Issue #39](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/39)

### Saved state and perk dispatch

Save the breed ID, role, origin, and a stable source-breed ID for the quirk and each granted perk slot. Slot identities are fixed by the original rolls. Keep perk-specific state, such as the two Bring It slots or the last Sonic Bark time, with the dog. Read the coat and owner from the vanilla entity wherever possible.

**Draft for incomplete tiers.** Keep the rolled source ID when a granted perk cell is blank and leave that slot inactive. Once the planner defines the perk, resolve that same source without rerolling or quietly favoring breeds whose higher tiers were filled in first. A role determines which slots exist. Roles are fixed after tame or birth (DOG-D-19, above).

The shared dog controller dispatches to the handler for each resolved trait. For example, the Companion slot can call the inventory handler, healing handler, or combat handler through the same dispatch path. AAD quirks and perks can come from different families, so each perk runs from its own assigned ID. The planner assigns the six quirks. Each is a small scene to see and hear, without any advantage: [what each does](#quirks).

## Companion perk logic

How each perk is built, and what is still open: [design](design/companion-perks.md).

Every role gets its Companion slot. The behavior below applies to any dog with that perk, including AAD. Draft settings can be tuned without changing the breed pools or role ranges.

### Bring It

The dog carries two item slots. Stacks in those slots stay with the living dog if the owner dies, and drop at the dog’s location if the dog dies.

**Draft.** Give the owner explicit deposit and withdrawal controls. Each slot follows ordinary item stack limits and preserves item components. A rejected transfer leaves the item where it was. Keep the items through chunk unloads and restarts. On dog death, empty the stored slots as part of emitting the drops so repeated handling cannot issue another copy. If both die, the dog’s death still releases the contents.

### Sleeping Guardian

The dog guards the owner while awake and asleep. Its attack deals 2× damage against a mob that approaches within two blocks of the owner’s bed while the owner is sleeping.

**Draft.** Use 3D distance from either block of the occupied bed and check the target’s position at attack time. Treat hostile mobs as eligible threats. While the owner is awake, retain ordinary owner-defense targeting and normal damage. End the bed bonus as soon as the owner leaves the bed. Resolve the bonus on a single dog attack so the target gets one damage event.

**Rulings of 2026-12-31.** The dog goes for a hostile mob near the bed by itself, and only for one that it sees, that has no name, is not on a lead, is not a zombie villager being cured, and is not a calm enderman or zombified piglin (one that is not angry at the owner or at this dog). When the owner wakes up, the dog lets its target go and comes back to its owner by its normal behaviour. [Details](design/companion-perks.md#which-mob-counts).

### Ankle Biter

The dog deals 3× attack damage against enemies at most one block tall. Among enemies, height alone decides eligibility. Baby zombies, baby zombie riders, and spiders qualify.

**Draft.** Evaluate the struck entity’s current height, including baby state. For a chicken jockey, a hit on the baby zombie can qualify independently of the chicken. The platform adapter supplies the entity’s current dimensions to the perk handler.

**Size (owner's ruling of 2027-01-01).** A grown dog with Ankle Biter is drawn and sized at 75%; puppies stay as they are. It is one transient modifier on the game's scale attribute, so players without the mod see it. The rule is in the core, and each platform applies it. [Details](design/companion-perks.md#ankle-biter-size).

### Sonic Bark

The dog can give a bark with one knockback impulse every 30 seconds.

**Draft.** When a hostile mob comes within four blocks and the perk is ready, play a distinct bark and push the closest eligible hostile mob away from the dog. Start the per-dog cooldown only when the perk fires. Use 600 game ticks at normal tick rate. Only a perk bark consumes the cooldown. Knockback strength is a tuning value.

**Rulings of 2026-12-31.** The bark works only on a hostile mob that the dog can see (a clear line, not through walls or floors), that has no name, is not on a lead, is not a zombie villager being cured, and is not a calm enderman or zombified piglin (one that is not angry at the owner or at this dog). [Details](design/companion-perks.md#which-mob-counts).

### Cuddle Buddy

The dog gives passive health regeneration.

**Draft.** While the dog and owner are within four blocks in the same dimension, provide Regeneration I to both using a brief refresh window. Keep the effective cadence at Regeneration I with multiple dogs nearby. Leave stronger regeneration in control. Let the effect expire when the dog and owner separate.

### Water Dog

The dog’s underwater breathing matches the player’s.

**Draft.** When the dog and owner are both submerged, mirror the owner’s remaining air and the benefit of the owner’s breathing effects, gear, or enchantments. The sharing is one-way. The owner’s air is unaffected. Resume the dog’s normal air rules when either surfaces or the owner is unavailable. The implementation needs to test air depletion and drowning damage as separate behaviors.

## Quirks

Every dog has one quirk. Approved by the owner, 2026-12-31. Their server checks passed on both platforms ([run 53086860594](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53086860594)); no person has played them; an AI agent played them on Paper on 2027-01-01, NeoForge not ([results](playtest.md#perks-and-quirks-on-paper-an-ai-agents-play-2027-01-01), DOG-QUIRK-1). Rules, times and how they are built: [design](design/quirks.md).

| Quirk | What the dog does near its owner |
|---|---|
| Agility Marathoner | Runs two laps around you after a long run together |
| Commander at Arms | Sits before you at sunset and barks once |
| Small Prey Hunter | Stalks a chicken and always misses |
| Snow Floofer | Shakes snowflakes off |
| Stage 5 Clinger | Whines and circles you when you come back |
| Splash Zone | Shakes itself dry beside you |

Players see the quirk `water_dog` as “Splash Zone” since 2026-12-31. The perk `water_breathing` is still “Water Dog”. Saved dogs are unchanged.

## Shared core and platform adapters

The Java 25 build targets Minecraft 26.3 with one core module and two adapters. Each adapter extends the behavior of the existing vanilla wolf entity through its platform’s hooks. [Minecraft version policy](decisions/0002-minecraft-version.md)

| Module | Responsibility |
| --- | --- |
| Shared Java core | Own the breed catalog, roll algorithm, role rules, stable trait IDs, perk eligibility, and gameplay decisions. Use plain Java types and an injectable random source so the same rules can be tested independently of Minecraft. |
| Paper plugin | Read Bukkit/Paper events and wolf state, persist the dog record with entity persistent data, and apply the core’s decisions through Paper APIs. |
| NeoForge mod | Read NeoForge events and wolf state, persist the same logical dog record with a serialized entity attachment, and apply the core’s decisions through NeoForge and Minecraft APIs. |

All adapters pass the wolf’s registry coat ID to the same initializer and use the same breed catalog and profile codec. Perk handlers use the same pattern. For example, the adapter passes a target’s height to Ankle Biter, and the core returns the appropriate damage multiplier.

### Platform integration

- **Taming and birth.** Use each platform’s taming and breeding lifecycle to identify the exact wolf or offspring. Initialize after the event succeeds and the dog’s coat and ownership are available. Save the result on that entity and use saved state to guard against repeated initialization. Test canceled events, simultaneous births or tames, and chunk reloads. A previously tamed wolf with no saved profile and no import error is assigned on its next load (DOG-D-18, above).
- **Identity and storage.** Both adapters preserve the v0.2.0 profile key and the version-1 string. On NeoForge, the upgrade wraps the old string in the attachment compound required by 26.3. The breed, role, and trait sources keep their recorded values. DOG-D-14 requires forward migration for supported saves. DOG-D-15 excludes Fabric v0.1.0 and v0.2.0 Doggo data from migration to Paper or NeoForge. The vanilla wolves stay. [Save compatibility](decisions/0005-save-format-and-migration.md) Resolve the live owner for owner-dependent perks, including after respawn. Use the platform’s own item representation so Bring It preserves item components.
- **Paper and NeoForge transfer.** The target adapter restores the saved profile from the source platform's native entity data before a wolf can be assigned. Paper reads the NeoForge record from the saved entity chunk. NeoForge reads Paper's `BukkitValues` as the wolf loads. This covers dogs in chunks that were never opened with the transfer build on the source platform. Two stored Bring It items travel in the same slot order with their Minecraft item components. Copy the stopped world, including entity regions and any `doggo-transfer-backups/` directories, using matching Minecraft versions for the two loaders. Paper reads the source entity region on its server thread once per eligible chunk load. After a profile or recovery marker has been saved, that wolf does not trigger another region read. [DOG-D-20 and DOG-D-22](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/36)
- **Moving a world from Paper 26.3 back to NeoForge.** Paper keeps six world-level files in `dimensions/minecraft/overworld/data/minecraft/`; the game and NeoForge read them from `data/minecraft/`. A Paper world copied to NeoForge 26.3 as it is fails at startup with “Overworld settings missing”. With both servers stopped, work on a copy of the world and move `world_gen_settings.dat`, `game_rules.dat`, `weather.dat`, `scheduled_events.dat`, `wandering_trader.dat` and `world_clocks.dat` to `data/minecraft/`, where `world_clocks.dat` replaces Paper's empty one. The first five are [Paper's own guide](https://docs.papermc.io/paper/migration/)'s list. The guide leaves out `world_clocks.dat`; without it the time of day starts again from 0 (tested on 26.3 in the [Hallonia project](https://github.com/Tal-Kiraifayi/Project-Hallonia/blob/main/spikes/body-neoforge/README.md)). Putting the files back from a copy made before Paper also starts the server, but returns the time, weather and game rules to that moment. This is platform behaviour, not Doggo's: the Doggo data came through intact in the headless check. [Issue #48](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/48)
- **Inventory.** The owner of a dog with Bring It can sneak and interact with the dog with an empty main hand. Paper and NeoForge use the vanilla hopper screen with two usable slots. The dog’s slots are the first two of the screen’s five. The other three are spare: they take nothing, by any click, drag or key. If an item is in a spare slot all the same when the screen closes, it goes back to the player, or falls at their feet when their inventory is full or they are dead. It also falls at their feet when they quit on NeoForge, and where they left when they change world on Paper. A drop that another mod blocks loses the item, and so may a server stop while the screen is open: close the screen first ([DOG-INV-4](known-issues.md)). Items stay with the dog across saves and worlds. A confirmed death drops the stored stacks independently of ordinary mob loot. If saved items are unreadable, the menu stays closed and the server logs the wolf UUID and reason. Raw data or blocked drops from a removed dog are kept under `doggo-transfer-backups/bring-it/`. The server logs the recovery file. [DOG-D-21](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/37)
- **Combat.** Detect a direct attack by the wolf and apply the core’s multiplier to that same hit through the platform damage hook. Verify the damage stage on both platforms so armor, kill credit, and interactions with other mods or plugins behave as expected.
- **Bark, healing, and air.** Use server-side sound, velocity, effects, and air APIs. Check equivalent knockback resistance, regeneration refresh, and drowning behavior on both platforms before treating those perks as complete.

Run deterministic roll tests against the core, then use the same gameplay scenarios to verify the adapters in-game.

### Breed appearance experiment

The appearance work remains proposed pending breed-look testing. [ADR 0008](decisions/0008-breed-appearance.md)

The current builds use vanilla coats. On Minecraft 26.3, the game’s registry loader accepted a test wolf variant from a datapack, and its network codec preserved the adult and puppy texture IDs. The vanilla renderer reads those IDs. The Paper 26.3 API exposes the wolf-variant registry and a setter for individual wolves. A server resource pack would supply the textures to players.

The next check is to render one test skin on an unmodded client after accepting the pack, then verify taming, puppy birth, and a save/restart. Keep the vanilla base coat available for the breed pool even when the displayed variant changes. A cosmetic variant keyed by both base coat and look could preserve the inherited coat because vanilla passes a parent’s variant to its puppy. The puppy would then roll its own breed, role, and traits as usual.

The 26.3 probe is separate from the current [playtest builds](playtest.md). [Dog tag and player tiers](decisions/0012-dog-tag-and-player-tiers.md)

## Acceptance scenarios

| Scenario | Expected result |
| --- | --- |
| AAD rolls 3 or 4 | 3 enters the AAD branch. 4 enters the coat-pool branch. |
| Role rolls 59, 60, 90, or 91 | Companion, Service, Service, and Working respectively, including for AAD. |
| Normal Pale dog rolls Service | One Pale breed supplies the quirk, Lv 1, and Lv 2. There is no Lv 3 assignment. |
| Working AAD uses source indices from outside its coat pool | All four draws can use any non-AAD breed, and each perk uses the matching tier. |
| An AAD draws the same breed in two slots | Both assignments are accepted. |
| A Service or Working perk cell is blank | Under the draft placeholder rule, the source is saved and that perk remains inactive. |
| A puppy already initialized at birth is detected again | Its coat, role, breed, and trait sources are preserved. |
| Bring It owner dies and the dog survives | Both stored slots are preserved. If the dog dies, its stored stacks drop once. |
| Guardian attacks inside the bed radius after the owner wakes | The sleeping damage bonus is gone. |
| Ankle Biter faces a spider and a tall adult zombie | The spider qualifies by height. The adult zombie receives normal damage. |
