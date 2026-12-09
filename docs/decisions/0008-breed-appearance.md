# 0008. Show breed appearance through server assets

- Status: Proposed
- Date: 2026-12-08
- Decider: Project owner (DEF-1, DOG-D-2)

## Context

A 26.3 probe showed that Minecraft can load and sync custom wolf variant texture IDs. A vanilla-client test remains open.

## Options considered

- Keep vanilla appearances.
- Use datapack wolf variants and a server resource pack.
- Use a client mod to render breed skins.

## Decision

Owner, 2026-12-08: “codex is working doggo, so we can wait until it is time to test them”

Wait until breed-look testing before implementing the proposed appearance change. The owner later classified it as server tier, choosing “Server tier (Recommended)” on 2026-12-08. Players who decline the resource pack see vanilla looks. [ADR 0012](0012-dog-tag-and-player-tiers.md)

## Consequences

Current builds use vanilla coats. The proposed test covers rendering, taming, puppy birth, and save/restart, while preserving the vanilla base coat used by the breed pool. [Probe notes](../dog-system.md#breed-appearance-experiment)
