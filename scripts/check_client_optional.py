#!/usr/bin/env python3
"""Check that the platform sources add nothing that may shut out a player without the mod (DOG-D-6).

Doggo has no registered content and no network payloads. So any of them is refused here, even one that would be
harmless: look at how a player without the mod is served, then change this check on purpose.
See docs/design/neoforge-client-optional.md.

It reads source text, line comments included, and proves nothing about a running game. It can't see:
- content added in a way not listed in the rules, such as a mixin, reflection, a static import or a library
- the resources in the jar: data packs, language files, recipes
- whether a player without the mod really joins; the playtest shows that
"""

from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ("neoforge/src/main", "paper/src/main")

JAVA_RULES = {
    "registered content": r"\bDeferredRegister\s*\.\s*create\w*\s*\("
                          r"(?!\s*NeoForgeRegistries\s*\.\s*(?:Keys\s*\.\s*)?ATTACHMENT_TYPES\b)"
                          r"|\b(?:RegisterEvent|NewRegistryEvent|NewDatapackRegistryEvent|RegisterDataMapTypesEvent)\b"
                          r"|\bRegistry\s*\.\s*register\w*\s*\(",
    "network payload": r"\b(?:RegisterPayloadHandlersEvent|PayloadRegistrar)\b|\.\s*registrar\s*\(",
    "synced attachment": r"\.\s*sync\s*\(",
    "synced entity data": r"\bSynchedEntityData\s*\.\s*defineId\s*\(",
    "translated text": r"\bComponent\s*\.\s*translatable\s*\(",
}
MANIFEST_RULES = {
    "dependency side": r"\bside\b[\"']?\s*=(?!\s*\"BOTH\")",
    "dependency type": r"\btype\b[\"']?\s*=(?!\s*\"required\")",
    "display test": r"\bdisplayTest\b",
    "extended enum": r"\benumExtensions\b",
    "feature flag": r"\bfeatureFlags\b",
}
RULES_BY_SUFFIX = {".java": JAVA_RULES, ".toml": MANIFEST_RULES}


def findings(text, rules):
    """Return (line, rule name) for each place in the text where a rule fires."""
    return sorted((text.count("\n", 0, match.start()) + 1, name)
                  for name, pattern in rules.items() for match in re.finditer(pattern, text))


def main(root=ROOT):
    files = [path for source in SOURCES for path in sorted((root / source).rglob("*"))
             if path.suffix in RULES_BY_SUFFIX]
    if not files:
        raise SystemExit("No platform sources found, so nothing was checked")
    found = [f"{path.relative_to(root).as_posix()}:{line}: {name}"
             for path in files
             for line, name in findings(path.read_text(encoding="utf-8"), RULES_BY_SUFFIX[path.suffix])]
    if found:
        raise SystemExit("\n".join([
            "These may shut out players without the mod (DOG-D-6), or show them a raw key:", *found,
            "Look again at how such a player is served. If it is right, change scripts/check_client_optional.py "
            "on purpose, in the same change."]))
    print(f"No rule fired in {len(files)} source files")


if __name__ == "__main__":
    main()
