# 0007. Store the breed model as data

- Status: Proposed
- Date: 2026-12-08
- Decider: Project owner (D10)
- Status source: DOG-D-2 (desk default)

## Context

The breed catalogue and roll rules apply to both loaders. Tames and puppies use the wolf’s vanilla coat to select an eligible breed pool.

## Options considered

Option C: keep the owner-defined numbers until playtesting.

Other options offered: not recorded

## Decision

Owner, 2026-12-08: “I manually defined that so mark as c.”

Option C keeps the numbers unconfirmed until playtesting. The current rules are a 3% AAD chance, one breed pool per coat, and a separate role roll of 1–59 Companion, 60–90 Service, and 91–100 Working. `breeds.tsv` is the shared runtime catalogue derived from the planner. [Breed catalogue](../../core/src/main/resources/dev/dogbreeds/core/breeds.tsv)

## Consequences

The proposal preserves the existing thresholds for tames and newborn puppies. AAD counts as the 25th outcome, with 24 regular source breeds. Playtesting informs confirmation of the proposal. DOG-D-19, owner, 2026-12-09: “Fixed for now (Recommended)”. Card text: “Role set at tame or birth; revisit after playtesting, like the breed numbers”. Roles stay fixed after tame or birth, with no role promotion for now. Revisit after playtesting, together with the breed numbers. [Roles are fixed](../dog-system.md#roles-are-fixed-after-tame-or-birth) [Taming and birth rules](../dog-system.md#initialize-a-dog)
