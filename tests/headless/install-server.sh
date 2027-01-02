#!/usr/bin/env bash
set -euo pipefail

# Usage: install-server.sh <paper|neoforge> <home>
# Installs the server of verified-versions.json's active target into <home>, with the EULA accepted: Paper unpacked
# (paper.jar), or NeoForge installed. The versions come from MC_VERSION, PAPER_BUILD and NEOFORGE_VERSION when set,
# else from the file. Used by server-checks.yml and load-cost.yml.
platform=$1 home=$2
mkdir -p "$home"
file=$(dirname "$0")/../../verified-versions.json
scratch=$(mktemp -d)
# The Minecraft EULA is accepted here for Doggo's server tests on GitHub's machines: the owner allowed them on a card on
# 2026-12-26 ("Yes, on GitHub (Recommended)") and chose to run them before each release.
echo "eula=true" > "$home/eula.txt"

install_paper() {
  local mc=${MC_VERSION:-$(jq -er '.targets[.activeTarget].minecraft' "$file")}
  local build=${PAPER_BUILD:-$(jq -er '.targets[.activeTarget].paper.serverBuild' "$file")}
  local meta; meta=$(curl -fsSL "https://fill.papermc.io/v3/projects/paper/versions/$mc/builds/$build")
  curl -fsSL -o "$home/paper.jar" "$(printf '%s' "$meta" | jq -er '.downloads["server:default"].url')"
  echo "$(printf '%s' "$meta" | jq -er '.downloads["server:default"].checksums.sha256')  $home/paper.jar" | sha256sum -c -
  (cd "$home" && java -Dpaperclip.patchonly=true -jar paper.jar)
}

install_neoforge() {
  local nf=${NEOFORGE_VERSION:-$(jq -er '.targets[.activeTarget].neoforge.version' "$file")}
  local base="https://maven.neoforged.net/releases/net/neoforged/neoforge/$nf"
  curl -fsSL -o "$scratch/installer.jar" "$base/neoforge-$nf-installer.jar"
  curl -fsSL -o "$scratch/installer.jar.sha256" "$base/neoforge-$nf-installer.jar.sha256"
  echo "$(cut -d' ' -f1 "$scratch/installer.jar.sha256")  $scratch/installer.jar" | sha256sum -c -
  java -jar "$scratch/installer.jar" --install-server "$home"
  test -s "$home/libraries/net/neoforged/neoforge/$nf/unix_args.txt"
}

"install_$platform"
