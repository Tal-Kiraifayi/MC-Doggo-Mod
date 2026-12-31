# Players without the mod on a NeoForge server

- **Status:** Proposed. The mod needed no change; the check of section 2, point 3, is built. A person's on-screen pass is open.
- **Answers:** issue [#26](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/26), owner decision DOG-D-6, 2026-12-08: “Yes, let them join (Recommended)” ([ADR 0012](../decisions/0012-dog-tag-and-player-tiers.md)).
- **How far this is known:** read in the source of the mod and of NeoForge 26.3.0.119, the version the build uses. On 2026-12-29 an AI agent joined with both kinds of client, on commit `7112e50` ([v0.4.0 playtest](../playtest-results.md#v040-playtest)). No person has tried it. The on-screen pass (DOG-D-13) decides.

## 1. Finding

**As far as the source shows, a player without the mod can already join. The issue asks for a change to the manifest; none is needed.**

`side = "BOTH"` in `neoforge.mods.toml` says where a dependency of this mod must be present. It is read by a loader that loads the jar ([NeoForge's documentation of the file](https://docs.neoforged.net/docs/gettingstarted/modfiles/); the loader's own source was not read, so case B of section 3 is the proof). A client without the jar never sees it, and the server does not send it. Changing it to `SERVER` would only stop the version check on clients that do have the mod.

A NeoForge server turns away a client that is not running NeoForge for these reasons. The mod gives it none of them:

| NeoForge refuses when a mod adds | Where in NeoForge | In this mod |
|---|---|---|
| a network payload that is not optional | `NetworkRegistry.initializeOtherConnection` | no payloads |
| a feature flag | `CheckFeatureFlags.start` | none |
| an extended enum that is sent to clients | `CheckExtensibleEnums.start` | none |
| a data map that must be synced | `RegistryDataMapNegotiation.run` | none |

The mod registers three attachment types and nothing else. They are saved with the dog and not synced.

A client that runs NeoForge without this jar should pass too, by the same reading. The server sends it the synced registries (`ConfigurationInitialization.configureEarlyTasks`), the client compares them with its own (`ClientPayloadHandler`), and an entry it lacks would shut it out. The registry of attachment types is not one of them (`NeoForgeRegistries.ATTACHMENT_TYPES`), and only a type with a sync handler enters the one that is (`AttachmentSync`). None of the three has one.

The Bring It screen is the game's hopper menu, and the messages above the hotbar are the game's own.

## 2. What to do

1. **Join first, on `main` as it is** (section 3). This is the whole of the issue if it passes. If a client is refused, the server log names the reason, and that reason is the work.
2. **Say it in `docs/playtest.md`, for the build that was tested.** [A section of its own](../playtest.md#players-without-the-mod-on-neoforge) has the steps, and names the tested commit and what was seen there without the jar: joining, the breed and role message at a new tame, and the Bring It screen. The server tier of ADR 0012 holds more (behavior and perks); most of that is not built yet, so the page does not promise it.
3. **Keep it true with one check in the build:** the mod registers no item, block, component, sound, menu type, entity data serializer or other entry that clients must know, and no payload. A new one fails the build until somebody decides how a player without the mod is served, and changes the check on purpose. Built as `scripts/check_client_optional.py`, which CI runs. It reads the source text of both adapters and refuses the usual ways to add these, even an optional payload. It also refuses synced entity data, translated text (which such a player would see as a raw key) and a changed `side` or `type` in the manifest. It does not look at a running game: an entry added in another way, or a data pack in the jar, is for the review and the pass to catch.

**Not in this issue: how the server knows who has the mod.** Only a dog tag screen on the client (#28) would need that answer. It would bring its own payload, registered as optional, and the server can ask the connection whether that payload's channel was agreed (`hasChannel`). A payload made now, only as a sign, would have no user yet.

For whoever builds #28: do not sync an attachment to send the dog's profile. A synced attachment type becomes an entry that clients must know, and may shut out players without the mod. Send it in the optional payload.

**A name tag is never refused.** Owner decision, 2026-12-30: the game's name tag goes on naming a dog, for every player on both platforms. This overtakes DOG-D-9 (“All renaming”) and #27. Doggo gets a dog tag item of its own instead, which only the dog's owner puts on and which shows who the dog is. It is a plain item of the game that carries Doggo's data, made from a name tag and an ink sac. It is not registered, so it adds no entry that clients must know. It is separate work and not part of this page.

## 3. The on-screen pass

Server: NeoForge 26.3.0.119, with this jar as the only mod. The log says that the mod loaded.

| Case | Client | Expected |
|---|---|---|
| A | The game's own launcher, 26.3, no loader | Joins. No screen about missing mods or an incompatible server |
| B | NeoForge 26.3.0.119 without this jar | Joins, the same way |
| C | NeoForge 26.3.0.119 with this jar | Joins, and plays as before |

In case A and in case B, then:
1. Tame a wild wolf. The message with its breed and role shows above the hotbar.
2. As the owner of a dog that has the Bring It perk (tame wolves until one has it): sneak and use the dog with an empty main hand. A hopper screen named "Bring It" opens. Put an item in one of the dog's two slots by picking it up and placing it, not by shift-click. It goes in there, and into no other slot.
3. The saved profile, read on the server: `/data get entity` for that wolf, noting its UUID and the raw profile text. Read them again after the player has left and joined, and once more after a restart of the server. The UUID and the text are the same each time. Joining again is not enough by itself, since the wolf may have stayed loaded.
4. Every text is readable: no raw translation key.
5. The server log has no error from the mod.

Record versions, the commit, screenshots and the log lines in `docs/playtest-results.md`.

## 4. Order of work

The check and the documents come first, in one pull request. The pass follows; it needs a server and a person at a client.
