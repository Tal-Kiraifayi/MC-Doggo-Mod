# 0003. Define verified builds and the release gate

- Status: Proposed
- Date: 2026-12-08
- Decider: Builder (Codex), pending owner confirmation

## Context

A build can compile and pass automated checks without exercising taming, puppy births, or profile persistence in game. Verification needs evidence for the exact target matrix.

## Options considered

Builder proposal: require green CI and recorded playtest passes on both platforms for the exact target. Owner confirmation is pending.

Other options offered: not recorded

## Decision

Record the builder’s existing rule as proposed, pending owner confirmation. Set `verifiedOn` when CI is green and Paper and NeoForge have recorded playtest passes on the declared versions. The release gate requires a verified tag on `main` history. [Version record](../../verified-versions.json) · [Playtest results](../playtest-results.md)

## Consequences

v0.3.0 was published before the gate existed. F1 records the separate owner decision to mark it a prerelease until NeoForge passes with naturally spawned wolves and `verifiedOn` is set. [F1 in the issue register](../known-issues.md#bugs-and-untested-behaviour)
