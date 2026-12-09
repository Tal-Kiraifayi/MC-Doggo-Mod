# Working on MC Doggo Mod

- Support Paper and NeoForge through the shared Java core.
- Target Lab N on `main` and follow [standards ADR 0017](https://github.com/Tal-Kiraifayi/Claude/blob/main/decisions/0017-minecraft-lab-n-and-n-minus-1.md) for build and test. Check upstream releases daily. Test the newest game version on `dev/<minecraft-version>` as soon as preview loader builds are available.
- Keep exact game, loader, and Java versions in `verified-versions.json`. Run `python3 scripts/check_versions.py --write-readme` after editing verification evidence.
- **Verified** means green CI and a recorded playtest pass on the exact version. A compile alone is insufficient. Record the platform results and evidence in `docs/playtest-results.md` before setting `verifiedOn`. [ADR 0003](docs/decisions/0003-definition-of-verified.md)
- Promote a new target from a development branch only after Paper and NeoForge are stable and the playtest passes. Publish only from a tag on verified `main` history.
- Track bugs, technical debt, failing or flaky checks, and untested paths in [docs/known-issues.md](docs/known-issues.md). Add a row in the same change that finds the issue. Close the row in the fixing change, name the fix, and keep the row for history.
- Keep `AGENTS.md` and `CLAUDE.md` identical.
