# 0002. Target Lab N

- Status: Superseded
- Date: 2026-12-08
- Decider: Project owner (LAB)

## Context

Doggo previously chose the latest stable Minecraft release or its immediate predecessor per project. Minecraft converts worlds forward, so independent target choices can prevent Doggo and Hallonia from testing on the same baseline.

## Options considered

- Choose the target independently for each project.
- Upgrade the only shared lab instance in place.
- Follow Lab N for project main branches, keep Lab N−1 available, and roll the lab on owner approval.

## Decision

Owner, 2026-12-08: “Yes this should be the build test standard for all Mc mods we do”

Standards ADR 0017 supersedes Doggo’s per-project version policy. Doggo’s `main` targets Lab N, currently Minecraft 26.3 on Java 25. Executive Coordination reports new versions and regressions. A lab roll requires owner approval. [Standards ADR 0017](https://github.com/Tal-Kiraifayi/Claude/blob/main/decisions/0017-minecraft-lab-n-and-n-minus-1.md)

## Consequences

`dev/26.4` can preview newer loaders while `main` follows Lab N. The daily upstream workflow supplies version and build information to Executive Coordination. Historical v0.2.0 builds target 1.21.1.
