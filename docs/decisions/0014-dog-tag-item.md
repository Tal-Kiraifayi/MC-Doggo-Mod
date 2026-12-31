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
- What it does: “Show who the dog is”, without the mod too.

Later the same day:

- “instead of a name tag, we literally call it a dog tag, which was the plan all along. And as an object, it will have the number of text fields necessary to provide the standardized information.” The fields are name, owner, breed, role, quirk and perk, each on a line of its own. They come from the dog; nobody edits them.
- A look shows a short line. A window that the server sends shows every field, to anybody who may see the line.
- The owner takes the tag off a living dog with shears and gets a blank dog tag back.
- When the dog dies, the tag drops as a “Dog Tag Memorial”: grayed out, with the text as it was, not to be put on or edited again.
- The time and place of birth or taming: “Actually, we can go ahead and add the born or tamed with the coordinates and the time. That'll be a nice feature to have on the dog tag.” The time and place of death are on the memorial only.
- One line per perk level that the role grants. A perk that isn't designed yet shows “Not discovered yet”.

The builder chose the rest: the carrier item, where the data is saved, the key that opens the window, and the look of the memorial ([design](../design/dog-tag-item.md)). Its section 5 says which sentences are still proposed.

## Why the coordinates are shown

They are wanted, not a side effect.

- “It's kind of a fun wink and nod to if they go to the same coordinate that dog was captured, there's a good chance there's wolves with the same variety out there. So there's no real issue with that.”
- “if it's tamed with the coordinates and time, you know you're going to a spot to tame something. Whereas if it's born with coordinates and time, you know that that's simply where the parents had it. And that might be somebody's village or base.”

So “Tamed” and “Born” are never mixed or merged when the moment is known. A puppy is born tame and is always “Born”.

What a place tells, exactly: the game gives a wild wolf its coat by biome, and Doggo draws the breed from that coat's pool ([ADR 0007](0007-breed-model-as-data.md)). A “Tamed” place therefore points to wolves with the same pool of breeds, not surely to the same breed. A wolf can also be tamed far from where it spawned. A “Born” place says nothing about wild wolves.

## What this changes in ADR 0012

- “All renaming” (DOG-D-9) and #27 are overtaken. A vanilla name tag names a dog as in the normal game and is never refused.
- “There is no full dog-info feature for unmodded clients” no longer holds for a dog that wears a tag. Origin and hover definitions stay with the client mod.
- “Dog tag” now means the item. The screen of the client mod (#28) needs another name.
- The rest of ADR 0012 stands, the two tiers included. The dog tag item is server tier.

## Consequences

The mod still registers no item, so [players without the mod](../design/neoforge-client-optional.md) can join. The tag is saved beside the profile, under a key of its own. The profile format does not change; the move between Paper and NeoForge carries the new key, with a test ([ADR 0005](0005-save-format-and-migration.md)). The time and place of birth or taming have a key of their own as well, and are saved for every dog from now on. For older dogs they stay unknown.

Accepted: anybody beside a tagged dog can read these coordinates, and a “Born” place may be somebody's base.

An older NeoForge build erases the tag and the moment when it next saves the dog, because NeoForge drops data that no installed mod knows. An older Paper build ignores them and keeps them. A move of the world between platforms with an older build loses them.
