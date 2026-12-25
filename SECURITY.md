# Security policy

## Reporting a vulnerability

Report a suspected vulnerability through GitHub private vulnerability reporting: open the [Security tab](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/security) and choose **Report a vulnerability**, or go straight to the [report form](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/security/advisories/new). Please do not open a public issue or pull request that describes the problem.

If the form is not available, open a public issue that says only that you have a security report, with no details, and the owner will arrange a private channel.

Include the affected version, the platform (Paper or NeoForge) and how to reproduce the problem.

## Scope

- The Paper plugin and the NeoForge mod in this repository, and the release JARs built from them.
- The CI workflows and repository configuration.

Reports about Minecraft, Paper or NeoForge themselves belong with those projects.

## Supported versions

Fixes go into `main` and the next release. See the [releases](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases) for the current build and [verified-versions.json](verified-versions.json) for the game and loader versions it targets.

## Secrets

Secret scanning and push protection are on for this repository ([known issues, SEC-1](docs/known-issues.md#release-repository-and-security)). `.gitignore` excludes common secret file patterns. If you find a credential committed here, report it the same way.
