# Breed looks: a dog's coat shows its breed

- **Status:** Proposed. Nothing is built, and nothing here has run in a game.
- **Decisions this builds on:** [ADR 0006](../decisions/0006-extend-vanilla-wolf.md) (the dog stays the game's wolf), [ADR 0007](../decisions/0007-breed-model-as-data.md) (one breed pool per coat), [ADR 0008](../decisions/0008-breed-appearance.md) (looks through server assets, Proposed), [ADR 0010](../decisions/0010-third-party-images.md), [ADR 0012](../decisions/0012-dog-tag-and-player-tiers.md) (server tier).
- **Marks in this page.** *Verified*: read in the named primary source, for 26.3 unless it says otherwise. *Not verified*: nobody has read or seen it. *Conflicting*: two sources disagree. This is not the “Verified” of [ADR 0003](../decisions/0003-definition-of-verified.md), which needs a played build.
- **Sources for code:** Minecraft 26.3 with the changes of NeoForge 26.3.0.119, by class and method; Paper's branch [`ver/26.3`](https://github.com/PaperMC/Paper/tree/ver/26.3) and its API 26.3 build 273.

## 1. Findings

All of this is read in the source of 26.3. None of it was seen in a game.

1. **The game has a way for it that should also reach players without the mod.** A wolf variant is data: six texture names and where it spawns. The server sends the list to every client, and a resource pack brings the pictures.
2. **A player who declines the pack would not see a vanilla wolf.** If the wolf itself carries the new variant, such a player should see the pink and black “missing” picture. ADR 0008 and ADR 0012 say “vanilla looks”. So the plain way breaks a rule that we have.
3. **A look stored on the wolf can cost it its coat.** By the code, one start of the server without our variants turns the wolf pale, and the next save keeps it pale.
4. **Recommended:** the wolf keeps its vanilla coat, in the world and in the save. The server tells only those players who have loaded the pack that the dog looks like its breed. This should avoid 2 and 3. Its weak side: Paper has no API for it, so it needs the server's own classes. Nobody has tried it ([section 7](#7-the-smallest-first-slice)).

## 2. What the platforms do

| # | Claim | Mark | Source |
|---|---|---|---|
| 1 | Wolf variants are data since 1.20.5 | Verified | [Mojang's release notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-20-5) |
| 2 | A file `data/<namespace>/wolf_variant/<id>.json` has three required fields: `assets` and `baby_assets`, each with `wild`, `tame` and `angry`, and `spawn_conditions` | Verified | `WolfVariant.DIRECT_CODEC`, and the game's own nine files |
| 3 | With an empty `spawn_conditions` list a variant never spawns by itself | Verified | `PriorityProvider.select` |
| 4 | Every client gets the variants and their texture names when it joins. Spawn conditions are not sent | Verified | `RegistryDataLoader.SYNCHRONIZED_REGISTRIES`, `WolfVariant.NETWORK_CODEC` |
| 5 | The list is read when the server starts | Verified for the start (`WorldLoader.load`). Not verified: that `/reload` leaves it alone | |
| 6 | Paper: a plugin can ship a data pack in its JAR, and announces it in a bootstrapper | Verified; the API is marked experimental | [Paper: data packs](https://docs.papermc.io/paper/dev/lifecycle/datapacks/) |
| 7 | Paper: a plugin can also add a variant in code, with six textures. It then has no spawn conditions | Verified; experimental | [Paper: registries](https://docs.papermc.io/paper/dev/registries/), [`PaperWolfVariantRegistryEntry`](https://github.com/PaperMC/Paper/blob/ver/26.3/paper-server/src/main/java/io/papermc/paper/registry/data/PaperWolfVariantRegistryEntry.java) |
| 8 | `RegistryEvents.WOLF_VARIANT`, the entry to 7 | Conflicting between versions: in order [in 26.3](https://jd.papermc.io/paper/26.3/io/papermc/paper/registry/event/RegistryEvents.html), deprecated for removal [in 26.4.1](https://jd.papermc.io/paper/26.4.1/org/bukkit/entity/class-use/Wolf.Variant.html), which names `compose(RegistryKey)` instead | |
| 9 | Both 6 and 7 need a `paper-plugin.yml`. An exception in the bootstrapper stops the server | Verified | [Paper plugins](https://docs.papermc.io/paper/dev/getting-started/paper-plugins/), [registries](https://docs.papermc.io/paper/dev/registries/) |
| 10 | NeoForge: `data/` and `assets/` in the mod's JAR load by themselves, and can't be turned off | Verified; the page is for 26.1 | [NeoForge: resources](https://docs.neoforged.net/docs/resources/) |
| 11 | A client without the mod gets the full entries from a NeoForge server, and can still join | First half Verified (`RegistrySynchronization.packRegistry`). Joining: Not verified with such an entry (DOG-D-6) | |
| 12 | A player who has the mod needs no pack: the pictures are in the JAR | Verified for loading (10). Not verified on screen | |
| 13 | A texture that is not there is drawn as the pink and black picture | Verified in `TextureManager.loadContentsSafe` and `MissingTextureAtlasSprite`. Not seen on screen | |
| 14 | “Players who decline the resource pack see vanilla looks” | **Conflicting**: ADR 0008 and ADR 0012 against 4 and 13. True only if the server doesn't put the variant on the wolf for that player | |
| 15 | A server can offer several packs, each with an ID, a URL and a SHA-1 | Verified | [Adventure: resource packs](https://docs.papermc.io/adventure/resource-pack/), `ClientboundResourcePackPushPacket` |
| 16 | The server hears whether a player loaded a certain pack | Verified. Paper: [`PlayerResourcePackStatusEvent`](https://jd.papermc.io/paper/26.3/org/bukkit/event/player/PlayerResourcePackStatusEvent.html) with the pack's ID. NeoForge: no event found in its source; the game's `handleResourcePackResponse` has the answer, so a Mixin | |

**Choice for the variants:** data files, the same ones in both JARs (Paper by 6, NeoForge by 10). One source for two platforms, and no code that builds them. Each has an empty spawn list, so wild wolves and their breed pools stay as they are.

**Moving to `paper-plugin.yml`** changes how Paper loads the plugin. The plugin's name must stay `MCDoggoMod`, because the saved keys begin with it. Not verified in this plugin: a check must show that a save of the last release still reads.

## 3. How to keep the original coat

The breed pool is chosen by the coat, for every tame and every birth. Three ways:

- **A. On the wolf, one variant per coat and look**, such as `mc_doggo_mod:pale/husky`.
- **B. On the wolf, one variant per look**, and the coat in the dog's own record.
- **C. Not on the wolf.** It keeps its coat. Players with the pack get the look sent to them.

| What happens | A | B | C (recommended) |
|---|---|---|---|
| A player declines the pack | Pink and black dogs | Pink and black dogs | The vanilla coat |
| Taming | Roll from the coat, then change the variant | The same, and save the coat | Roll from the coat, as today. Then send the look |
| A puppy | Gets one parent's variant. Today's code would give it no breed: `DogInitializer.rollVanillaCoat` knows the nine coats only. It must learn to read the coat from the name | Gets one parent's look. Which parent's coat belongs to it can't be told when both look alike | Gets one parent's coat, as today. No change |
| Save and restart | The wolf's variant is ours | The same, plus a new field: a new save format with a migration test ([ADR 0005](../decisions/0005-save-format-and-migration.md)) | The save is the same as today |
| The mod is removed | The game doesn't know the variant. The wolf loads pale, and is saved pale. **The coat is lost** | The same | The wolf has its own coat |
| One start without our variants, or an older Doggo | The same loss, for every dog that is loaded | The wolf turns pale; Doggo could repair it | Vanilla coats until the variants are back |
| A new Minecraft version | A change of the file format must be followed before any world is opened | The same | The same files must follow, but no dog depends on them |
| Dogs that exist already | Changed at their next load | The same | Nothing to change: the look follows from the saved breed |
| A move between Paper and NeoForge | Works if both have the same names | The transfer needs the new field | Nothing to move |
| Weak side | Pink dogs, and a coat that can be lost | The same, and a new format | The server's own classes on Paper. Other plugins and `/data` see the vanilla coat |

Read in `VariantUtils.readVariant` and `Wolf.readAdditionalSaveData` (an unknown variant is skipped, and the default is pale), `Wolf.addAdditionalSaveData` and `Wolf.getBreedOffspring`. Not tried.

[dog-system.md](../dog-system.md#breed-appearance-experiment) says that A “could preserve the inherited coat”. It can, but only with the change named in the puppy row, and not when the variants are missing.

**Why not A or B with the game's own pictures as a fallback?** A variant could name a picture that every client has, and our pack could replace that file. Then a player who declines sees a vanilla coat. But the file also belongs to ordinary wolves, so everybody with the pack would see wild and other tame wolves in the colours of a breed. And the game has only 27 adult wolf pictures, nine of them tame, for 24 looks. A variant has no second choice for a picture that is missing.

### How C works

1. **Core:** a table from breed to look. No entry means: no look, the vanilla coat stays. It is plain data, with a test per row and one for the missing entry.
2. **Offer:** after a player joins, the server offers the pack, not required. Only the answer `SUCCESSFULLY_LOADED` for our pack's ID counts as “has it”.
3. **Show:** when such a player begins to see a dog, the server sends that player one ordinary `ClientboundSetEntityDataPacket` with the look as the wolf's variant. Also after a tame or a birth, and for all dogs in sight when the pack is loaded.
   - The wolf's field for its variant is private in the game (`Wolf.DATA_VARIANT_ID`): an accessor Mixin on NeoForge, reflection on Paper.
   - NeoForge: `PlayerEvent.StartTracking` comes after the game has sent the wolf (`ServerEntity.addPairing`). Verified.
   - Paper: [`PlayerTrackEntityEvent`](https://jd.papermc.io/paper/26.3/io/papermc/paper/event/player/PlayerTrackEntityEvent.html) comes before it (`ChunkMap`), so we send one tick later. The dog may show its vanilla coat for that tick.
4. **Show again:** Paper sends all data of an animal once more when a plugin has cancelled the player's interaction with it, or changed the item in the player's hand meanwhile (`PlayerInteractAtEntityEvent` in `ServerGamePacketListenerImpl`, then `Entity.refreshEntityData`). That would bring the vanilla coat back. So we send the look again a tick after an interaction with a dog.
5. **Growing up, sitting, collar, armor:** nothing to send. The client chooses these pictures itself.
6. **When something is missing** the dog has its vanilla coat: no pack, a wrong hash, no variant in the registry, or a Paper server whose classes differ. The last two are logged once. `PaperSittingPose` already works in this way.

In a single-player world with the mod the pictures are in the JAR, so the look is always sent. On a server, a player with the mod gets the pack offered like everybody else, until the screen of #28 brings a way to know who has the mod.

**If C fails in the first slice:** A with a required pack. Then nobody sees pink dogs, but nobody can play without the pack, and the coat can still be lost. That a player who declines sees a normal dog is settled by ADR 0012. So the owner is asked about it again only if C fails in the trial.

## 4. States and layout

**Only the `tame` pictures are ever seen.** `Wolf.getTexture` asks first whether the wolf is tame, and only then whether it is angry. A dog with a breed is always tame. The fields `wild` and `angry` are required, so they name the game's own files. Our pack doesn't contain them.

| Picture | Size | Mark |
|---|---|---|
| Adult | 64×32 | Verified: `LayerDefinitions`, `AdultWolfModel` |
| Puppy | **32×32**, with a layout of its own | Verified: `BabyWolfModel`. Changed in 26.1: [new baby models](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-1). Older 64×32 puppy pictures don't fit |

- **Collar:** a picture of its own, in the collar's colour, over ours (`WolfCollarLayer`). It shows on every tame dog, puppies too. Leave the neck calm.
- **Armor:** a slightly larger model over the dog, adults only (`WolfArmorLayer`, and the 26.1 notes).
- **Shape:** a variant changes colours only. A Dachshund keeps the legs, ears and size of a wolf, and is as large as a Great Pyrenees. This is the weak side of the whole idea, in every way above.

**The test look.** [`spikes/breed-looks`](../../spikes/breed-looks/README.md) has one adult and one puppy picture in flat, loud colours, drawn by a script from the numbers of the two models. We compared which pixels are used with the game's nine tame coats. The puppy matches exactly (626 of 626 pixels). The adult covers all but 3 of their 941; it also paints 36 that are empty there. No pixel was copied. Not seen in a game.

## 5. How many pictures

Counted from [`breeds.tsv`](../../core/src/main/resources/dev/dogbreeds/core/breeds.tsv): 24 breeds, 77 pairs of breed and coat, and the All American Dog (AAD) on any coat.

| Plan | Variants | Pictures (adult and puppy) |
|---|---|---|
| Every state for all 25 | 25 | 150 |
| **One look per breed; AAD keeps its coat (recommended)** | 24 | **48** |
| One look per breed and coat | 77 | 154 |

An AAD is a mixed dog, so any coat is right for it.

**Weak side of one look per breed:** it hides the coat, and the coat still decides which breeds a puppy can be. Two Huskies that look the same can have puppies from different pools, and a player with the pack can't see why. Answers: a look per breed and coat, or the coat as one more line on the dog tag.

**Which breeds look right already?** By colour alone, 18 of the 24 have at least one coat that could pass. This is a hypothesis: it comes from general knowledge of the breeds and the coat descriptions in the [wolf reference](../../VANILLA_WOLF_SPEC.md#vanilla-coat-variants), not from looking at them.

| | Breeds |
|---|---|
| Snowy, Pale or Ashen could pass | American Eskimo Dog, Samoyed, Great Pyrenees, Husky, Malamute, Havanese, Poodle |
| Black, Woods, Chestnut or Rusty could pass | Labrador Retriever, Newfoundland, Belgian Malinois, Vizsla, Golden Retriever, Pomeranian, Chihuahua, Terrier, Dachshund |
| Spotted could pass | Australian Cattle Dog, Australian Shepherd |
| None of its coats | Dalmatian (no spots), Border Collie, Bernese Mountain Dog, German Shepherd, Shetland Sheepdog, Mastiff |

But no coat *shows* a breed: between 4 (Spotted, Striped) and 13 (Woods) breeds share each one. So all 24 need a look of their own. The six in the last row gain the most, and are a good first set.

## 6. Where the art comes from, and where the pack lies

### Art

Thirteen earlier pictures were removed because nobody had recorded their origin ([IP3](../known-issues.md#licensing-and-ip)).

| Source | Origin | Cost | Weak side |
|---|---|---|---|
| **A script of ours**: patterns (patch, saddle, mask, spots, socks) and a palette per breed, as data (recommended) | Certain: the same script gives the same bytes | Work, no money | Plain. Somebody must look at each |
| Drawn by the owner, or by a person who signs for it | As good as the signature | Time | 48 files that must agree with each other |
| Commissioned | A contract with the licence in writing | Money, not known | The licence must allow CC BY 4.0 |

Not proposed: recolouring the game's own pictures. Mojang's [terms](https://www.minecraft.net/en-us/eula) forbid distributing what they made, and call a mod something original without a substantial part of their content. Pictures from an image generator: their origin can't be shown.

**Licence:** CC BY 4.0, as project-owned data ([ADR 0009](../decisions/0009-licence.md)). `LICENSE-docs` lists what it covers, so the pictures need a line there.

**Record per file:** a table next to the pictures with file, SHA-256, who or which script and commit made it, from which sources, licence, date. A check in CI fails on a picture without a row, or with another hash, and runs the script again to compare.

### Hosting

| Point | What we know | Mark |
|---|---|---|
| Size | Below 50 KB for 48 pictures, by the size of the game's own. The client's limit is 250 MiB | Estimate; limit Verified (`DownloadedPackSource`) |
| **Who learns of the player** | The client sends the player's **name and UUID** to the pack's host, besides the IP address | Verified: `createDownloadHeaders` in `DownloadedPackSource` |
| A file of our GitHub release | Free, [no limit on bandwidth](https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases). It can go through the checks of [ADR 0004](../decisions/0004-release-provenance.md) with the JARs | Verified. The client follows redirects (`HttpUtil.downloadFile`); with GitHub's: Not verified |
| The server's owner hosts it | Nothing public from us. More work for each of them, and no looks until it is done | |
| The plugin serves it itself | One more open port on every server | Not proposed |

A public download that players' games fetch by themselves is new for this project, so it is the owner's decision. Each JAR names the address of its own version and the SHA-1 (the game's protocol has no other hash). With a wrong hash the client refuses the file, and dogs keep their vanilla coats.

### Risks

| Risk | What we know | Answer |
|---|---|---|
| Each new player gets a question about a pack when they join | Verified (`PackConfirmScreen`). The answer is kept per server | A short text that says what it is for. Proposed: a setting to turn looks off |
| **A “no” counts for the whole server, not for our pack** | Verified. The game saves it with the server's entry in the player's list (`PackConfirmScreen`). From then on it refuses every optional pack of that server without a question (`ServerPackManager.pushPack`). So a “no” to ours also refuses the server's other optional packs, and an earlier “no” to one of those refuses ours. Only a required pack asks again | Say in the question that it is optional, and in the README how to change the answer: edit the server in the list. The dog stays vanilla |
| The server requires a pack of its own | Packs stack. Who accepted the server's gets ours without a question. But while the server requires a pack, a “declined” for **any** pack removes the player (`ServerCommonPacketListenerImpl.handleResourcePackResponse`, on both platforms) | Offer ours only after the server's pack is loaded. Tell it in the README |
| Another plugin replaces all packs (Paper's `setResourcePack` does) | The client drops ours and doesn't tell the server (`ServerPackManager`, `SERVER_REMOVED`). Dogs would turn pink for that player. Not tried | Open. Offering ours last makes it rare; the slice must look at it |
| Two packs with the same file | Ours has only files under `mc_doggo_mod` | None needed |
| A new Minecraft version | The pack names its format: 97.1 for 26.3 (the game's `version.json`) | One pack per Minecraft version, like the JARs |
| The server's own classes on Paper change | As for the sitting pose | Vanilla coats, one line in the log, and a server check that fails |

## 7. The smallest first slice

**Step 1, without product code.** On a copy of a test server, Paper first and then NeoForge: a data pack with one variant that names the test look, the test pack on the same machine, and `/data` to put the variant on a tame wolf. Two clients of the game without mods: one accepts the pack, one declines. It answers what the page only reads: does the look show, does the puppy picture fit, is a declined pack pink, what happens to the coat after one start without the data pack.

**Step 2, way C for one breed** on both platforms: the offer, the answer, the packet. Then taming, a birth, a save and a restart.

**Stop and go back to the owner** if a client is disconnected by the packet, if the look doesn't come back after an interaction, or if a client without the mod can't join.

| | A server without a screen can check | Needs eyes |
|---|---|---|
| Variants | They are in the registry; no wild wolf spawns with one | |
| Coat | The saved variant is one of the nine, and the same after taming, birth, save and restart | |
| Puppy | Gets a breed from its coat's pool, with parents that have a look | The puppy picture fits; it changes when the dog grows up |
| Who gets it | A stand-in player with the pack gets the packet, one without doesn't; again after a cancelled interaction | The decliner sees a vanilla dog; no flicker when a dog comes into sight |
| Old saves | A save of the last release reads the same with `paper-plugin.yml` | |
| Pack | Its hash is the one in the JAR, its files are those in the record, and sizes are 64×32 and 32×32 | Collar, armor, sitting, wet and hurt dogs; can one tell the breed? |
| Joining | | A client without the mod joins NeoForge with the new entries; the question and its text |

**How we measure it.** Fit: show a player the 24 looks without names, and count how many they name correctly; the target is set after the first set of six. Use: the server counts the answers to the pack (loaded, declined, failed), without names. Cost at joining: 24 more registry entries for every player, and one reload of the resources, a short loading screen, for those who accept. In play: one small packet when a player begins to see a dog, and no work per tick. Not measured.

## 8. Standards

| Element | Standard | Disposition, reason |
|---|---|---|
| A look | Minecraft's wolf variants, as data files | Adopt |
| Pictures to players | The game's server resource packs; NeoForge's mod resources | Adopt |
| Variants on Paper | Paper's data pack discovery | Adopt; experimental, so a check at each version |
| Who sees a look | The variant on the entity | **Deviate** (way C): on the entity it breaks ADR 0012 for players who decline, and can lose the coat (ADR 0005). Needs an ADR. Revisit when Paper's API can show an animal differently per player |
| Breed to look | DMN decision table; no match: the vanilla coat. A test names every breed that has no look | Adopt |
| Core and thin adapters | Ports and adapters, as for the perks (A1, S5) | Adopt |
| Paper's own classes | One wrapper that gives up safely, as `PaperSittingPose` (C8) | Adopt |
| Pack release | ADR 0004: attested build, checksums | Adopt, plus the SHA-1 that the game asks for |
| Origin of art | SPDX licence names, one record per file | Adapt: a table, as 48 files don't need a tool |
| Solution type | Code and data, no model | Adopt ([design standard](https://github.com/Tal-Kiraifayi/Claude/blob/main/standards/design-standard.md), section 4) |

**What may need work again:** the data files and the pack format at each Minecraft version, and the puppy pictures if Mojang changes the model again, as in 26.1. The script makes that one change instead of 24.

## 9. Open

- **For the owner:** where the pack lies; where the art comes from; one look per breed or one per breed and coat.
- **Then:** an ADR that replaces ADR 0008 and says how way C makes the sentence in ADR 0012 true: vanilla looks for a player who declines.
- **Not verified:** everything on a screen; way C on both platforms; joining NeoForge without the mod when the JAR has variants; GitHub's redirect; the move to `paper-plugin.yml`; what happens when another plugin replaces the packs.
