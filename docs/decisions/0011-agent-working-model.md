# 0011. Codex builds and Claude reviews

- Status: Confirmed
- Date: 2026-12-08
- Decider: Project owner (WM)

## Context

Doggo needs a designated builder and reviewer for changes reviewed through GitHub.

## Options considered

- Have Codex drive development and Claude review as needed.
- Have Claude drive development.
- Rotate the builder role between agents.

## Decision

Owner, 2026-12-08: “codex is driving dev on this and we are secondary as needed”

Codex owns implementation and automated checks. Claude reviews and relays decisions. Record working instructions identically in `AGENTS.md` and `CLAUDE.md`. [Agent instructions](../../AGENTS.md)

## Consequences

The later DOG-D-1 protocol governs draft PRs and reviewed-head merges. DOG-D-13 assigns in-game manual sign-off to Claude after Codex’s automated tests pass.
