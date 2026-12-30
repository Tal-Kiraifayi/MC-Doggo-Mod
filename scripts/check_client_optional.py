#!/usr/bin/env python3
"""Check that nothing in the platform sources shuts out, or shows raw keys to, a player without the mod (DOG-D-6).

It reads source text, not a running game: something registered in a way not listed here is for the review and the
playtest to catch. A finding asks for a decision on how a player without the mod is served; see
docs/design/neoforge-client-optional.md.
"""

from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ("neoforge/src/main", "paper/src/main")
SUFFIXES = {".java", ".toml"}

ENTRY = "an entry that clients may have to know"
RULES = (
    (r"DeferredRegister\s*\.\s*create\w*\s*\((?!\s*NeoForgeRegistries\.Keys\.ATTACHMENT_TYPES\b)", ENTRY),
    (r"\b(?:RegisterEvent|NewRegistryEvent|RegisterDataMapTypesEvent)\s+\w+\s*\)|\bRegistry\s*\.\s*register\w*\s*\(",
     ENTRY),
    (r"\.\s*sync\s*\(", "a synced attachment, which clients must know"),
    (r"\.\s*registrar\s*\((?![^;]*\.\s*optional\s*\(\s*\))", "a network payload that is not optional"),
    (r"\bSynchedEntityData\s*\.\s*defineId\s*\(", "synced entity data, which clients must know"),
    (r"\bComponent\s*\.\s*translatable\s*\(", "translated text, shown as a raw key without the mod"),
    (r"^\s*(?:enumExtensions|featureFlags)\s*=", "an extended enum or a feature flag, which clients may have to know"),
)


def shut_out(text):
    """Return (line, reason) for each place in the text that a client without the mod can't handle."""
    return sorted((text.count("\n", 0, match.end()) + 1, reason)
                  for pattern, reason in RULES for match in re.finditer(pattern, text, re.MULTILINE))


def main():
    files = [path for source in SOURCES for path in sorted((ROOT / source).rglob("*")) if path.suffix in SUFFIXES]
    if not files:
        raise SystemExit("No platform sources found, so nothing was checked")
    findings = [f"{path.relative_to(ROOT).as_posix()}:{line}: {reason}"
                for path in files for line, reason in shut_out(path.read_text(encoding="utf-8"))]
    if findings:
        raise SystemExit("\n".join(["Players without the mod may be shut out (DOG-D-6):", *findings]))
    print(f"Nothing found that shuts out players without the mod ({len(files)} files)")


if __name__ == "__main__":
    main()
