# 0012. Separate the server experience from the NeoForge dog tag

- Status: Confirmed
- Date: 2026-12-08
- Decider: Project owner (DT-1, DT-2 and follow-on decisions)
- Amended by: [ADR 0014](0014-dog-tag-item.md), 2026-12-30: a vanilla name tag is never refused, and the dog tag is an item for every player

## Context

Doggo runs on Paper and NeoForge. The server can provide dog behavior to all players. The full dog-owner interface needs a modded NeoForge client.

## Options considered

Recorded choices: DT-1 option C and DT-2 option A. The owner’s wording and follow-on choices are below.

Other options offered: not recorded

## Decision

Owner, DT-1, 2026-12-08: “Actually what if we simply acknowledge that if you want to be interested in 1st hand use of doggo they need to just mod. But other players can see and interact but is limited as in rn in a fun way from knowing the doggo better”

Owner, DT-1 follow-up, 2026-12-08: “C, that way if they want to get in, they mod and have real support”

Owner, DT-2, 2026-12-08: “A I think it matches the spirit in the similar vein of the NeoForge. We want people to use this and enjoy it if we host it on the server to enjoy an enhanced dog experience. But if they truly want the dog owner experience, that's when they're going to want to just move to NeoForge then and have the full experience.”

The owner’s follow-on decisions on 2026-12-08 were “Yes, let them join (Recommended)” for unmodded NeoForge clients, “Server tier (Recommended)” for breed looks, and “All renaming” for names requiring the client mod.

The server tier runs on Paper and NeoForge. It includes breeds, roles, behavior, perks, and the tame-time announcement. A modded NeoForge client adds a dog tag with owner, name, breed, role, quirk, traits, hover definitions, and origin. There is no full dog-info feature for unmodded clients.

## Consequences

A server must refuse a vanilla name tag on a Doggo dog when the player lacks the client mod (reading: the refusal tells the player why). This applies to every player on Paper. Breed looks are server tier, with vanilla looks when the player declines the resource pack, and remain proposed under [ADR 0008](0008-breed-appearance.md).

The dog tag needs profile v2 to record taming or parental origin. Existing v1 profiles would report unknown origin. The tag, rename enforcement, and client-optional NeoForge join still require implementation and testing.
