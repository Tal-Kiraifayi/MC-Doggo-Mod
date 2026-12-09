# 0005. Version dog profiles and preserve the NeoForge v0.2.0 attachment

- **Status** · Proposed
- **Date recorded** · 2026-12-09
- **Attribution** · Decided by the builder (Codex), no owner decision.

## Context

A dog keeps its assigned breed, role, and trait sources when a world is saved and reloaded. Paper and NeoForge use different persistence APIs. The 26.3 NeoForge adapter also needs to read the scalar profile attachment saved by the v0.2.0 NeoForge adapter. A migration policy affects whether players keep these assignments when they upgrade.

## Options considered

- Define separate profile formats for Paper and NeoForge.
- Share one versioned profile format and let each adapter handle its own storage and compatibility.
- Read only the current NeoForge attachment shape, leaving old saves to a separate conversion.

## Decision

Document the current implementation as the proposed compatibility baseline. The [shared codec](../../core/src/main/java/dev/dogbreeds/core/DogProfileCodec.java) writes the format version, breed ID, role, quirk source breed ID, and one perk source breed ID per role tier. Version 1 profiles contain five fields for Companion, six for Service, and seven for Working. Decoding rejects unknown format versions and a field count that differs from the role's tier count.

Paper stores the encoded string in its persistent data container under `mcdoggomod:profile`. NeoForge uses a serialized attachment under `mc_doggo_mod:profile`. For 26.3, the [NeoForge load Mixin](../../neoforge/src/main/java/dev/dogbreeds/neoforge/mixin/EntityProfileLoadMixin.java) wraps the old v0.2.0 scalar string in the current attachment compound when a wolf loads. It preserves the encoded profile and sibling attachments.

## Consequences

The platforms share a codec while retaining their respective storage keys and APIs. A NeoForge automated check covers wrapping the previous attachment and preserving sibling data. Manual NeoForge verification remains pending. The Mixin currently discards load diagnostics when it wraps the legacy attachment. The diagnostics and retirement criteria remain open under review item F3. Compatibility expectations for player saves need owner confirmation. The separate v0.1.0 save gap is tracked in [known issues](../known-issues.md).
