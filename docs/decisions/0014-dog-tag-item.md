# 0014. Give dogs a dog tag item, and leave the game's name tag alone

- Status: Accepted
- Date: 2026-12-30
- Decider: Project owner
- Amends: [ADR 0012](0012-dog-tag-and-player-tiers.md)

## Context

ADR 0012 gave the dog tag to players with the NeoForge client mod only, and wanted a vanilla name tag refused on a dog for everybody else (DOG-D-9, “All renaming”, [issue #27](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/27)). On Paper nobody could then have named a dog. A new item type would shut out players without the mod.

## Options considered

- A marked copy of the game's name tag, named at the anvil.
- A new item type, registered by the NeoForge mod.
- No new item: name tags go on working on dogs.
- An item of Doggo's own look, recipe and behaviour, carried by a plain item of the game.

## Decision

Owner, 2026-12-30:

- “No, make it right. Make the custom object. It can look like name tag icon but be custom to mc doggo”
- Asked about the limit, on a button: “Doggo item, all can join”. It has its own name, icon, recipe and behaviour, on Paper and NeoForge alike, and players without the mod can still join. The game sees a harmless normal item with Doggo's data, not a name tag. If Doggo is removed, that plain item is what is left.
- “Make this a secondary object that allows the both applied to the dog”: a dog can wear both.
- Only the dog's owner may put a dog tag on it.
- The recipe is a name tag plus an ink sac.
- What it does: “Show who the dog is”. A look at a tagged dog shows its name, owner, breed, role and traits, without the mod too.

The builder chose the rest: the carrier item, where the tag is saved, how the text is shown, and that it drops when the dog dies ([design](../design/dog-tag-item.md)). The sentences for players are proposed.

## What this changes in ADR 0012

- “All renaming” (DOG-D-9) and #27 are overtaken. A vanilla name tag names a dog as in the normal game and is never refused.
- “There is no full dog-info feature for unmodded clients” no longer holds for a dog that wears a tag. Origin and hover definitions stay with the client mod.
- “Dog tag” now means the item. The screen of the client mod (#28) needs another name.
- The rest of ADR 0012 stands, the two tiers included. The dog tag item is server tier.

## Consequences

The mod still registers no item, so [players without the mod](../design/neoforge-client-optional.md) can join. The tag is saved beside the profile, under a key of its own. The profile format does not change; the move between Paper and NeoForge carries the new key, with a test ([ADR 0005](0005-save-format-and-migration.md)). A build older than this one ignores the tag; a move of the world between platforms with such a build loses it.
