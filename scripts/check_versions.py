#!/usr/bin/env python3
"""Check the active build and render the README verification line."""

import argparse
from datetime import date
import json
import os
from pathlib import Path
import re
import subprocess
import tomllib

ROOT = Path(__file__).resolve().parent.parent
MARKER = "<!-- verified-versions -->"
RESULTS = {"pending", "passed", "failed"}


def read(path):
    return (ROOT / path).read_text(encoding="utf-8")


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def check_value(path, pattern, expected):
    values = re.findall(pattern, read(path), re.MULTILINE)
    require(values == [str(expected)], f"{path} expected {expected}, found {values}")


def check_proof(target):
    proof = target["proof"]
    ci = proof["ci"]
    require(ci["result"] in RESULTS, "Invalid CI result")
    if ci["result"] == "passed":
        require(bool(re.fullmatch(
            r"https://github\.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/\d+", ci["url"] or ""
        )), "A passing CI result needs a Doggo Actions run URL")

    playtest = proof["playtest"]
    rows = [line.strip().strip("|").split("|") for line in read(playtest["file"]).splitlines()
            if line.startswith(f"| {playtest['row']} |")]
    require(len(rows) == 1, f"Expected one playtest row for {playtest['row']}")
    row = [field.strip() for field in rows[0]]
    expected = [target["minecraft"], target["paper"]["api"], str(target["paper"]["serverBuild"]),
                target["neoforge"]["version"], target["neoforge"]["moddev"], str(target["java"])]
    require(len(row) == 11 and row[1:7] == expected, f"Playtest row {playtest['row']} has different versions")
    require(all(status in RESULTS for status in row[7:9]), f"Invalid result in {playtest['row']}")
    for status in row[7:9]:
        if status == "passed":
            require(bool(row[9] and row[10]), f"Playtest pass in {playtest['row']} needs a date and evidence")

    verified = target["verifiedOn"]
    if verified is not None:
        require(ci["result"] == "passed" and row[7:9] == ["passed", "passed"],
                "Verification requires green CI and recorded playtest passes on both supported platforms")
        require(date.fromisoformat(verified) >= date.fromisoformat(row[9]),
                "Verification date must be on or after the playtest date")
    return row[7:9]


def check_build(target):
    game, java = target["minecraft"], target["java"]
    paper, neo = target["paper"], target["neoforge"]
    require(paper["api"].startswith(f"{game}.build.{paper['serverBuild']}-"), "Paper server build mismatch")
    require(neo["version"].startswith(f"{game}."), "NeoForge game version mismatch")
    check_value("build.gradle", r"^\s*toolchain\.languageVersion = JavaLanguageVersion\.of\((\d+)\)", java)
    check_value("paper/build.gradle", r"compileOnly 'io\.papermc\.paper:paper-api:([^']+)'", paper["api"])
    check_value("paper/src/main/resources/plugin.yml", r"^api-version: '([^']+)'", game)
    check_value("neoforge/build.gradle", r"id 'net\.neoforged\.moddev' version '([^']+)'", neo["moddev"])
    check_value("neoforge/build.gradle", r"^\s*version = '([^']+)'", neo["version"])
    manifest = tomllib.loads(read("neoforge/src/main/resources/META-INF/neoforge.mods.toml"))
    dependencies = {dep["modId"]: dep["versionRange"] for dep in manifest["dependencies"]["mc_doggo_mod"]}
    for name, version in (("minecraft", game), ("neoforge", neo["version"])):
        require(dependencies[name].startswith((f"[{version},", f"[{version}]")),
                f"NeoForge manifest must require {name} {version}")
    for workflow in ("ci", "release"):
        check_value(f".github/workflows/{workflow}.yml", r"^\s*java-version: '(\d+)'", java)


def readme_line(target, results):
    version = (f"Minecraft {target['minecraft']}, Paper build {target['paper']['serverBuild']}, "
               f"NeoForge {target['neoforge']['version']}, Java {target['java']}")
    verified = target["verifiedOn"]
    result = (f"{version} ({verified})" if verified
              else f"pending for {version} (Paper playtest {results[0]}, NeoForge playtest {results[1]})")
    return f"{MARKER}\n**Verified on** · {result}\n{MARKER}"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write-readme", action="store_true")
    parser.add_argument("--release", action="store_true")
    args = parser.parse_args()
    require((ROOT / "AGENTS.md").read_bytes() == (ROOT / "CLAUDE.md").read_bytes(),
            "AGENTS.md and CLAUDE.md must match exactly")
    config = json.loads(read("verified-versions.json"))
    active = config["activeTarget"]
    targets = config["targets"]
    target = targets[active]
    results = {name: check_proof(entry) for name, entry in targets.items()}
    check_build(target)
    ref = os.environ.get("GITHUB_REF", "")
    if os.environ.get("GITHUB_EVENT_NAME") == "push" and ref.startswith("refs/heads/"):
        branch = ref.removeprefix("refs/heads/")
        if branch == "main" or branch.startswith("dev/"):
            require(branch == target["branch"], f"Active target must match branch {branch}")
    updating_main = ref == "refs/heads/main" or os.environ.get("GITHUB_BASE_REF") == "main"
    if args.release or updating_main:
        require(active == "main" and target["paper"]["api"].endswith("-stable")
                and re.fullmatch(r"[\d.]+", target["neoforge"]["version"]),
                "Main and releases require stable Paper and NeoForge")
    base_sha = os.environ.get("VERSION_BASE_SHA")
    if updating_main and base_sha and re.fullmatch(r"[0-9a-f]{40}", base_sha):
        previous = subprocess.run(["git", "show", f"{base_sha}:verified-versions.json"], cwd=ROOT,
                                  capture_output=True, text=True)
        if previous.returncode == 0:
            previous_target = json.loads(previous.stdout)["targets"]["main"]
            matrix = ("minecraft", "paper", "neoforge", "java")
            if any(target[key] != previous_target[key] for key in matrix):
                require(target["verifiedOn"] is not None, "Promotion requires verified CI and playtest evidence")
    if args.release:
        require(target["verifiedOn"] is not None, "Release requires a verified main target")

    old = read("README.md")
    pattern = re.escape(MARKER) + r"\n[^\n]*\n" + re.escape(MARKER)
    rendered, count = re.subn(pattern, lambda _: readme_line(target, results[active]), old)
    require(count == 1, "README must contain one generated Verified on line")
    if args.write_readme:
        (ROOT / "README.md").write_text(rendered, encoding="utf-8")
    else:
        require(old == rendered, "Run python3 scripts/check_versions.py --write-readme")
    print(f"Checked {active} target for Minecraft {target['minecraft']}.")


if __name__ == "__main__":
    main()
