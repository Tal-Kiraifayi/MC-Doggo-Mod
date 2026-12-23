# 0001. Support Paper and NeoForge

- Status: Confirmed
- Date: 2026-12-08
- Decider: Project owner (D1)

## Context

The first Doggo release used Fabric. Doggo and Hallonia need a common server setup for joint testing.

## Options considered

- Keep Paper, NeoForge, and Fabric.
- Continue on Fabric alone.
- Support Paper and NeoForge through the shared Java core.

## Decision

Owner, 2026-12-08: “I'm gonna remove fabric”

Paper and NeoForge are the supported platforms. Their adapters share the Java core. [ADR 0012](0012-dog-tag-and-player-tiers.md) records the server and client tiers.

## Consequences

Fabric was removed from active builds after v0.2.0. Historical tags and remaining release assets retain their original platform support. The project has no Fabric-to-Paper or Fabric-to-NeoForge save migration. [Version policy](0002-minecraft-version.md)
