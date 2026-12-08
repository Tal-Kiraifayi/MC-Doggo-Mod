# Working on MC Doggo Mod

- Support Paper and NeoForge through the shared Java core.
- Target the latest stable Minecraft Java release or its immediate predecessor on `main`. Check upstream releases daily. Test the newest game version on `dev/<minecraft-version>` as soon as preview loader builds are available.
- Keep exact game, loader, and Java versions in `verified-versions.json`. Run `python3 scripts/check_versions.py --write-readme` after editing verification evidence.
- **Verified** means green CI and a recorded playtest pass on the exact version. A compile alone is insufficient. Record the platform results and evidence in `docs/playtest-results.md` before setting `verifiedOn`.
- Promote a new target from a development branch only after Paper and NeoForge are stable and the playtest passes. Publish only from a tag on verified `main` history.
- Keep `AGENTS.md` and `CLAUDE.md` identical.
