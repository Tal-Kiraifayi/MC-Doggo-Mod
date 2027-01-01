#!/usr/bin/env python3
"""Report the latest Minecraft release and check its development branch."""

import base64
import json
import os
from pathlib import Path
import re
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from xml.etree import ElementTree

MOJANG = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
PAPER = "https://repo.papermc.io/repository/maven-public/io/papermc/paper/paper-api/maven-metadata.xml"
NEOFORGE = "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"


def fetch(url, token=None):
    headers = {"User-Agent": "MC-Doggo-Mod-version-check"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    with urlopen(Request(url, headers=headers), timeout=20) as response:
        return response.read()


def versions(url):
    return [item.text for item in ElementTree.fromstring(fetch(url)).findall(".//version") if item.text]


def latest_loaders(game):
    prefix = re.escape(game)
    paper = [(entry, match) for entry in versions(PAPER)
             if (match := re.fullmatch(rf"{prefix}\.build\.(\d+)-(stable|beta|alpha)", entry))]
    neo = [(entry, match) for entry in versions(NEOFORGE)
           if (match := re.fullmatch(rf"{prefix}\.(\d+)\.(\d+)(?:-(alpha|beta)(?:\.\d+)?)?", entry))]
    paper_build = max(paper, key=lambda item: (item[1][2] == "stable", int(item[1][1])), default=(None, None))[0]
    neo_build = max(neo, key=lambda item: (item[1][3] is None, int(item[1][1]), int(item[1][2]), item[0]),
                    default=(None, None))[0]
    return paper_build, neo_build


def in_support_window(game, releases):
    """The latest version line or the one before it. 26.4 and its update 26.4.1 are one line."""
    lines = list(dict.fromkeys(tuple(release.split(".")[:2]) for release in releases))
    return tuple(game.split(".")[:2]) in lines[:2]


def main():
    config = json.loads(Path("verified-versions.json").read_text(encoding="utf-8"))
    manifest = json.loads(fetch(MOJANG))
    latest = manifest["latest"]["release"]
    stable = [v["id"] for v in manifest["versions"] if v["type"] == "release"]
    main_game = config["targets"]["main"]["minecraft"]
    paper, neo = latest_loaders(latest)
    lines = [f"Latest stable Minecraft: {latest}. Main: {main_game}.",
             f"Available for {latest}: Paper {paper or 'pending'}, NeoForge {neo or 'pending'}."]
    problem = False
    if not in_support_window(main_game, stable):
        lines.append("Main is outside the latest/N−1 support window.")
        problem = True
    if latest != main_game and paper and neo:
        branch = f"dev/{latest}"
        repo = os.environ["GITHUB_REPOSITORY"]
        query = urlencode({"ref": branch})
        url = f"https://api.github.com/repos/{repo}/contents/verified-versions.json?{query}"
        try:
            remote = json.loads(fetch(url, os.environ.get("GITHUB_TOKEN")))
            dev = json.loads(base64.b64decode(remote["content"]))["targets"]["dev"]
        except HTTPError as error:
            if error.code != 404:
                raise
            lines.append(f"Create {branch} and start CI on the available loaders.")
            problem = True
        else:
            if (dev["branch"], dev["paper"]["api"], dev["neoforge"]["version"]) != (branch, paper, neo):
                lines.append(f"Refresh {branch} to test the available upstream builds.")
                problem = True
            else:
                lines.append(f"{branch} tracks the available builds. Promote after stable loaders and playtest passes.")
    if latest != main_game and not (paper and neo):
        lines.append("Waiting for both loader builds before starting a complete development matrix.")
    summary = "\n\n".join(lines) + "\n"
    print(summary)
    if output := os.environ.get("GITHUB_STEP_SUMMARY"):
        with Path(output).open("a", encoding="utf-8") as file:
            file.write(summary)
    raise SystemExit(int(problem))


if __name__ == "__main__":
    main()
