# 0004. Build and attest release artifacts in CI

- Status: Accepted (builder)
- Date: 2026-12-09
- Attribution: Decided by the builder (Codex), no owner decision.

## Context

Paper and NeoForge ship as separate JARs built from the same commit and shared core. Users need a way to verify the files they download and trace them to the build that produced them. The repository tracks the lack of provenance for v0.1.0 in [known issues](../known-issues.md).

## Options considered

- Upload locally built JARs and publish checksums alongside them.
- Build and attest both JARs in GitHub Actions and verify the assets uploaded to the draft release.

## Decision

Use the [release workflow](../../.github/workflows/release.yml) to build both platforms from a version tag whose commit is reachable from main. The workflow requires an existing GitHub release draft. Before the publish job starts, the [server checks workflow](../../.github/workflows/server-checks.yml) starts a real Paper server and a real NeoForge server on this commit, without a player, and runs the unusable-profile check and the unreadable-old-record check; the publish job `needs` it, so a red, cancelled or not-run check leaves the release a draft (owner, 2026-12-26: server tests run "Before each release"; a download that fails fails the job). The same workflow can be started by hand. It reads the Minecraft, Paper and NeoForge versions from `verified-versions.json` (the active target) and fails on an empty value. The server checks output the SHA-256 of each JAR they tested, and before it attests anything the publish job builds the same commit and requires, with [`scripts/compare_jar_sha256.sh`](../../scripts/compare_jar_sha256.sh), that each of the two JARs it will publish (named with the tag's version) has exactly that hash: checked JAR = published JAR, by SHA-256. An unequal or empty hash stops the release. A trial run (52037551430, commit 829ea7ae) showed, with a stand-in for the publish job and not with the real publish job, that the build gives the same bytes on two machines; the comparison script has a test that CI runs on every change. It builds and tests with Gradle, creates GitHub build attestations for the JARs, and runs the core checks against each packaged JAR. It verifies both attestations, uploads the JARs with `SHA256SUMS`, downloads the assets again, and confirms both byte equality and checksums before publishing the existing draft. The Actions dependencies are pinned to commit SHAs.

## Consequences

Each published JAR from this workflow has an attestation and a SHA-256 digest. Reviewers can inspect the workflow run and users can verify the downloaded bytes. The workflow also calls the [existing release eligibility check](../../scripts/check_versions.py). Owner approval, playtest criteria, and release eligibility are outside the scope of this provenance decision. The v0.1.0 provenance gap remains open.
