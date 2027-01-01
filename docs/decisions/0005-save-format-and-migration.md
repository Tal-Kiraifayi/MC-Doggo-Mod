# 0005. Version dog profiles and preserve the NeoForge v0.2.0 attachment

- Status: Confirmed (MADR: Accepted)
- Date: 2026-12-09
- Attribution: The builder (Codex) chose the storage implementation. The project owner confirmed the compatibility policy in DOG-D-14 and DOG-D-15.

## Context

A dog keeps its assigned breed, role, and trait sources when a world is saved and reloaded. Paper and NeoForge use different persistence APIs. The 26.3 NeoForge adapter also needs to read the scalar profile attachment saved by the v0.2.0 NeoForge adapter. A migration policy affects whether players keep these assignments when they upgrade.

## Options considered

- Define separate profile formats for Paper and NeoForge.
- Share one versioned profile format and let each adapter handle its own storage and compatibility.
- Read only the current NeoForge attachment shape, leaving old saves to a separate conversion.

## Decision

### Supported saves

**DOG-D-14, owner, 2026-12-09**

- Answer · “Migrate forward (Recommended)”
- Card text · “Every new version reads older saves and upgrades them; a dog is never silently lost or reset; each format change ships with a migration test”

For supported Paper and NeoForge saves, upgrades preserve the dog's breed, role, name, and traits. Each save-format change requires an automated migration test and waits for Claude's on-screen manual pass using an old save under DOG-D-13.

**Amendment 2026-12-27 (rejected by the owner, 2027-01-01, button card: “Keep the screen test too”: “The fault stays open until someone plays an old save by hand.”). The on-screen pass stays required; the automatic check is an addition to it. The proposal read:** The on-screen pass using an old save is replaced by the automatic check in [old-save-migration.yml](../../.github/workflows/old-save-migration.yml), on the owner's button answer of 2026-12-26 ("Yes, it replaces it (Recommended)"). The workflow is merged (Doggo #71) and has not yet run on main. The first whole pass was a trial run, 52063202276, on commit 68e5670 of the branch `trial/github-server-checks`, whose files equal main at 2ed265d9 except three trial workflow files. The text above is kept as it was decided.

### Retired Fabric builds

**DOG-D-15, owner, 2026-12-09**

- Answer · “Unsupported, told clearly (Recommended)”
- Card text · “Documented in release notes and README: Fabric dog data doesn't carry over; the vanilla wolves stay; no silent loss because players are told”

Doggo data from Fabric v0.1.0 and v0.2.0 does not migrate to Paper or NeoForge. The vanilla wolves stay. The [README](../../README.md#install) carries the notice, and the [release tracker](../known-issues.md#release-repository-and-security) carries it for the next owner-approved release.

### Current implementation

The [shared codec](../../core/src/main/java/dev/dogbreeds/core/DogProfileCodec.java) writes the format version, breed ID, role, quirk source breed ID, and one perk source breed ID per role tier. Version 1 profiles contain five fields for Companion, six for Service, and seven for Working. Decoding rejects unknown format versions and a field count that differs from the role's tier count.

Paper stores the encoded string in its persistent data container under `mcdoggomod:profile`. NeoForge uses a serialized attachment under `mc_doggo_mod:profile`. For 26.3, the [NeoForge load Mixin](../../neoforge/src/main/java/dev/dogbreeds/neoforge/mixin/EntityProfileLoadMixin.java) wraps the old v0.2.0 scalar string in the current attachment compound when a wolf loads. It preserves the encoded profile and sibling attachments.

### Paper and NeoForge transfer

DOG-D-20 uses the saved `mcdoggomod:profile` Paper value and `mc_doggo_mod:profile` NeoForge attachment. The destination reads the source's native record before assigning a new profile. No scoreboard tag is needed. Paper reads the original NeoForge entity region and NeoForge has access to the original Paper `BukkitValues` while loading the wolf.

DOG-D-22, owner, 2026-12-09 · “Carry them with the dog (Recommended)”. Card text · “Items move with the dog both ways; tested; nothing hidden or lost (fits 'never silently lost')”. Both adapters preserve the two Bring It slots and their item NBT. If a source profile or slot cannot be decoded, a readable profile still imports. Paper preserves the exact source chunk record in `doggo-transfer-backups/` in the source dimension and writes a recovery marker on the wolf. It can embed the raw record in the wolf's persistent data if the sidecar cannot be written. NeoForge keeps the original Paper compound and the reason in `mc_doggo_mod:paper_transfer_backup`. Both adapters warn with the wolf UUID, reason, and recovery location on import and on subsequent loads. A recovery record blocks any new roll. [Transfer issue](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/issues/36)

## Consequences

The platforms share a codec while retaining their respective storage keys and APIs. The [NeoForge migration test](../../neoforge/src/test/java/dev/dogbreeds/neoforge/NeoForgeProfileUpgradeTest.java) exercises the v0.2.0 attachment conversion used by the load Mixin. It decodes the upgraded profile and checks that the profile and sibling attachments are preserved. Gradle runs the test through `:neoforge:checkProfileUpgrade` as part of `:neoforge:check`. The migrated attachment reports read failures with the wolf UUID and reason. An unusable legacy profile is reported with the same context and its stored value is retained. F3 tracks the [on-screen NeoForge old-save check](../playtest.md#neoforge-old-save-migration-playtest), which remains pending under DOG-D-13. [Known issues](../known-issues.md#bugs-and-untested-behaviour)
