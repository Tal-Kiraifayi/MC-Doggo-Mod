# The dog tag item

- **Status:** Hypothesis until the [manual case](../playtest.md#dog-tag) is played.
- **Decision:** [ADR 0014](../decisions/0014-dog-tag-item.md).

## 1. The items

Both are recovery compasses, which do nothing when used, with Doggo's data. Nothing is registered, so players without the mod can join.

- **Dog Tag:** looks like a name tag. Marker: `custom_data`, `PublicBukkitValues`, `mcdoggomod:dog_tag`, on both platforms. Recipe: name tag and ink sac.
- **Dog Tag Memorial:** gray text, and the picture of an iron nugget. No marker: it can't be put on. No `enchantments` component: the game's anvil can't rename it; commands and plugins can.

## 2. Rules

First match wins (`DogTagUse`).

| # | Item | Used on | Result |
|---|---|---|---|
| 1 | Other | Anything | Leave to game |
| 2 | Any | Not a living, tamed dog | Leave to game |
| 3 | Dog tag | Somebody else's dog | Refuse |
| 4 | Dog tag | Own dog, no readable breed | Refuse |
| 5 | Dog tag | Own tagged dog | Refuse |
| 6 | Dog tag | Own dog | Put it on |
| 7 | Shears | Own tagged dog; not sneaking, no lead or armor | Take it off: a blank tag drops, shears wear by one |
| 8 | Shears | Otherwise | Leave to game |

A cancelled interaction is not touched. At death the memorial drops, with mob loot on or off; a cancelled death keeps the tag on. Lava and void destroy it like any item.

## 3. Reading

**A look** within 5 blocks shows one line above the hotbar. It overwrites other plugins' messages there, not Doggo's.

**The window** is the game's own dialog: sneak and press the swap-hands key (F), both hands empty. That does nothing in the game. Sneak and use is taken: it opens Bring It, or makes the dog sit or stand.

**Names** are cut to 24 characters. Colons, separators, blanks and hidden characters become a space, in real names too: the zero-width non-joiner in Persian, joined emoji, Japanese and Catalan middle dots. A few rare look-alikes of the short line's dot may remain; the true owner still comes last.

## 4. Saved data

Two keys beside the unchanged profile: `dog_tag`, and `origin_moment` for every dog. `NativeDogTransfer` carries both. Without the second the tag says “unknown”.

**Clock:** the Overworld's, in every dimension, as on the debug screen: days start at 0 and change at 06:00. Sleep and `/time set` move it, not saved moments, so “Died” can lie before “Born”.

## 5. Sentences

All in `DogTagText`. All texts are confirmed by the owner: the first six and “Not discovered yet” on 2026-12-30, the rest on 2026-12-31. Two small ones were not on that list and stay PROPOSED: `Name: none` and `… in <id>` for a dimension of another mod.

| Where | Text |
|---|---|
| Items | Dog Tag; Dog Tag Memorial |
| Description | Use it on your own dog |
| Row 3 | Only this dog's owner can put a dog tag on it. |
| Row 4 | Doggo knows no breed for this dog, so it can't wear a dog tag. |
| Row 5 | This dog already wears a dog tag. |
| Short line | `Rex · Husky · Owner: Alex`; no name: left out; `Breed: unknown`; `Owner: unknown` |
| Window, title “Dog Tag” | `Name:` (or `none`), `Owner:`, `Breed:`, `Role:`, `Quirk:` (`unknown`) |
| Perk slots | `Perk Lv 1: Sonic Bark`, `Perk Lv 2: Not discovered yet`; not readable: `Perk: unknown` |
| Origin | `Tamed: Day 12, 08:30, at 104, 64, -230`, `Born: …` or `Born or tamed: unknown` |
| Dimension | `… in the Nether`, `… in the End`, `… in <id>` |
| Memorial only | `Died: Day 87, 19:05, at -15, 71, 402` |

## 6. Standards alignment

| Element | Standard | Disposition, reason |
|---|---|---|
| Items, recipe, dialog, shears | Vanilla | Adopt |
| Marker | Paper's persistent data | Adopt |
| Rules | DMN decision table | Adopt |
| Saving | ADR 0005 | Adopt |
| Drop at death | Vanilla saddle | Adapt: also without mob loot |
| Owner only | Vanilla name tag: anybody | Deviate, ADR 0014 |
