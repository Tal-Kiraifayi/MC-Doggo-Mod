# 0004. Build and attest release artifacts in CI

- **Status** · Accepted (builder)
- **Date recorded** · 2026-12-09
- **Attribution** · Decided by the builder (Codex), no owner decision.

## Context

Paper and NeoForge ship as separate JARs built from the same commit and shared core. Users need a way to verify the files they download and trace them to the build that produced them. The repository tracks the lack of provenance for v0.1.0 in [known issues](../known-issues.md).

## Options considered

- Upload locally built JARs and publish checksums alongside them.
- Build and attest both JARs in GitHub Actions and verify the assets uploaded to the draft release.

## Decision

Use the [release workflow](../../.github/workflows/release.yml) to build both platforms from a version tag whose commit is reachable from main. The workflow requires an existing GitHub release draft. It builds and tests with Gradle, creates GitHub build attestations for the JARs, and runs the core checks against each packaged JAR. It verifies both attestations, uploads the JARs with `SHA256SUMS`, downloads the assets again, and confirms both byte equality and checksums before publishing the existing draft. The Actions dependencies are pinned to commit SHAs.

## Consequences

Each published JAR from this workflow has an attestation and a SHA-256 digest. Reviewers can inspect the workflow run and users can verify the downloaded bytes. The workflow also calls the [existing release eligibility check](../../scripts/check_versions.py). Owner approval, playtest criteria, and release eligibility are outside the scope of this provenance decision. The v0.1.0 provenance gap remains open.
