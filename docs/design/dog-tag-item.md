# The dog tag item

- **Status:** Built, not run: a hypothesis until the server checks and the [manual case](../playtest.md#dog-tag) have run.
- **Decided by:** the owner, 2026-12-30 ([ADR 0014](../decisions/0014-dog-tag-item.md)).
- **Read in:** the source of Minecraft 26.3, NeoForge 26.3.0.119 and Paper `ver/26.3`.

## 1. The item

A plain recovery compass that carries Doggo's data. Nothing is registered, so players without the mod can join and see the same item.

- **Why that one:** it does nothing when used, and no vanilla recipe, brew, trade or mob takes it. (A trial key used on a vault would grant an advancement.)
- **Looks:** `item_model` `minecraft:name_tag`, `item_name`, one `lore` line.
- **Marker:** `custom_data`, `PublicBukkitValues`, `mcdoggomod:dog_tag` = `1b`. Paper keeps plugin data there; NeoForge writes the same place, so a world move keeps it. The item type alone never counts.
- **Recipe:** name tag and ink sac, shapeless, in the recipe book from the first join.
- **Not covered:** a shop plugin may see a recovery compass.

## 2. Using it

First matching row wins (`DogTagUse`).

| # | Item | Used on | Result |
|---|---|---|---|
| 1 | Not a dog tag | Anything | Leave to the game |
| 2 | Dog tag | Anything but a living, tamed dog | Leave to the game |
| 3 | Dog tag | Somebody else's dog | Refuse |
| 4 | Dog tag | Own dog without a readable breed | Refuse |
| 5 | Dog tag | Own dog that wears one | Refuse |
| 6 | Dog tag | Own dog | Put it on, use up one (none in creative) |

Rows 3 to 6 end the interaction, so the dog doesn't also sit or stand. One that another plugin or mod cancelled is not touched.

## 3. Where it is saved

A key of its own beside the profile: `mcdoggomod:dog_tag` on Paper, `mc_doggo_mod:dog_tag` on NeoForge. The profile doesn't change. No key means no tag, so old saves stay valid and nothing is rolled again. `NativeDogTransfer` carries it both ways.

## 4. Showing it

Anybody who looks at a tagged dog within 5 blocks gets a line above the hotbar. One line would be too wide, so two take turns every 2 seconds:

1. `Rex · Owner: Alex`
2. `Husky (Companion) · Snow Floofer, Sonic Bark`

- **Cost:** one ray of 5 blocks per player every 10 ticks, with or without dogs, and one message every 40 ticks while looking. Time not measured.
- **Other Doggo messages** keep the line away while the game shows them (60 ticks).
- **The owner's name** comes from memory, never from a file or the network.

## 5. Losing it

It drops when the dog dies, like a saddle, with mob loot on or off. A cancelled death keeps it on. An anvil name on the item is gone. Taking it off a living dog is not built (open question).

## 6. Every sentence for players (PROPOSED)

All in `DogTagText`; the recipe file repeats the first two.

| Where | Text |
|---|---|
| Item name | Dog Tag |
| Description | Use it on your own dog |
| Row 3 | Only this dog's owner can put a dog tag on it. |
| Row 4 | Doggo knows no breed for this dog, so it can't wear a dog tag. |
| Row 5 | This dog already wears a dog tag. |
| Line 1 | `<name> · Owner: <owner>`; no name: `Owner: <owner>`; owner not known: `Owner: unknown` |
| Line 2 | `<breed> (<role>) · <quirk>, <perk>`; not readable: `Breed: unknown` |

## 7. Standards alignment

| Element | Standard | Disposition, reason |
|---|---|---|
| Item, recipe | Vanilla components, shapeless recipe | Adopt |
| Marker | Paper's persistent data container | Adopt; NeoForge adapts by writing Paper's place |
| Rules | DMN decision table, first hit | Adopt |
| Saving | ADR 0005 | Adopt |
| Loss at death | Vanilla saddle | Adapt: also without mob loot, like Bring It |
| Owner only | Vanilla name tag: anybody | Deviate, ADR 0014 |
