# 0006. Extend the vanilla wolf through platform adapters

- **Status** · Accepted (builder)
- **Date recorded** · 2026-12-09
- **Attribution** · Decided by the builder (Codex), no owner decision.

## Context

Doggo assigns a shared dog profile during taming and puppy births on Paper and NeoForge. The common module models the profiles and rolls in plain Java. Each platform needs to connect the vanilla wolf lifecycle to those rules.

## Options considered

- Register a distinct dog entity and replace the vanilla wolf at tame or birth time.
- Extend the existing wolf through platform events and entity data.

## Decision

Keep the existing vanilla wolf entity and attach Doggo state to it. The [Paper adapter](../../paper/src/main/java/dev/dogbreeds/paper/DoggoPlugin.java) handles tame and breed events and validates the candidate in a scheduled server task. The [NeoForge adapter](../../neoforge/src/main/java/dev/dogbreeds/neoforge/DoggoMod.java) handles tame and birth events and validates the candidate at the end of the server tick. Each adapter delegates profile creation to the same core and avoids assigning a second profile to an already profiled wolf. The NeoForge load Mixin is scoped to the legacy attachment path.

## Consequences

Both adapters use vanilla entity identity and lifecycle. Integrations that alter those lifecycle events or attachment data can affect whether a profile is assigned or loaded. The decision records the entity integration and leaves player-facing features and compatibility commitments to their separate decisions.
