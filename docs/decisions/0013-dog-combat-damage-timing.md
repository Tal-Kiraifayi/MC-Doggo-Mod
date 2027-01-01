# 0013. Apply combat perk damage on the wolf's direct hit

- Status: Proposed
- Date: 2026-12-09
- Attribution: Builder ADR (Codex) under the desk's class S ruling. [Issue #38](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/38)

## Context

Sleeping Guardian and Ankle Biter are specified as damage multipliers on qualifying wolf attacks. Paper and NeoForge each need a damage hook that preserves the normal attack source and resolves the same perk conditions. [Dog system](../dog-system.md)

## Options considered

- Modify the original damage for a qualifying direct wolf hit at each platform's damage hook.
- Apply a separate damage event after the hit.
- Change the wolf's attack damage attribute and restore it when the perk conditions stop applying.

## Decision

Apply the multiplier once to the wolf's own qualifying direct hit at the platform damage hook. Keep the original damage source. Resolve the perk conditions through the shared core and have the adapters supply the information needed for the hook. Hits by other entities, projectiles, and other indirect damage fall outside this rule. The exact hook and its order relative to damage mitigation still need verification on both platforms.

**Hooks, 2026-12-31.** Read from the code of both platforms and written in the [design of the Companion perks](../design/companion-perks.md#3-the-bite-ankle-biter-and-sleeping-guardian): `EntityDamageByEntityEvent` on Paper and `LivingIncomingDamageEvent` on NeoForge, both before armour. The status stays Proposed until the server checks and the manual cases have run.

## Consequences

Verify armor mitigation, kill credit, and interaction with plugins or mods on Paper and NeoForge. Compare qualifying hits, ordinary wolf hits, and damage cancelled or modified by another handler. Exercise the manual cases before accepting the implementation. Refer any player-visible damage-balance change to the owner through the desk's decision-card process.
