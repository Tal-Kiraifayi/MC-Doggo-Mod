"""Turns the raw `/tick query` output of run-load.sh into one table. A report, not a gate: slowness never fails it.

Usage: load_table.py <results dir> [--expect-slower-than MS]
Files: <platform>-<without|natural|looks>-<run>.txt. Fails when a file has no numbers or lacks the counts 1000 wolves,
1 owner, 1000 wolves, or a variant is missing. Only the proof run passes --expect-slower-than: every P50 difference
must then be at least MS.
"""
import re
import statistics
import sys
from pathlib import Path

PERCENTILES = re.compile(r"P50: ([\d.]+)ms P95: ([\d.]+)ms P99: ([\d.]+)ms")
COUNT = re.compile(r"Test passed[.,] [Cc]ount: (\d+)")
WOLVES = 1000


class NoNumbers(Exception):
    pass


def read_run(text, name):
    """(median of the P50s, median of the P95s) of one start; raises NoNumbers when the run cannot be trusted."""
    samples = PERCENTILES.findall(text)
    if not samples:
        raise NoNumbers(f"{name}: no percentiles in the output")
    if [int(n) for n in COUNT.findall(text)] != [WOLVES, 1, WOLVES]:
        raise NoNumbers(f"{name}: the counts are not {WOLVES} wolves, 1 owner, {WOLVES} wolves")
    return (statistics.median(float(s[0]) for s in samples), statistics.median(float(s[1]) for s in samples))


def read_dir(folder):
    """{platform: {variant: {run: (p50, p95)}}}"""
    found = {}
    for path in sorted(Path(folder).glob("*-*-*.txt")):
        platform, variant, run = path.stem.split("-")
        found.setdefault(platform, {}).setdefault(variant, {})[run] = read_run(path.read_text(), path.name)
    if not found:
        raise NoNumbers(f"{folder}: no result files")
    return found


def spread(values):
    return f"{min(values):.2f}-{max(values):.2f}"


MIXES = ("natural", "looks")


def row(platform, mix, variants):
    """One row: a mix of dogs against the run without Doggo, runs paired by number."""
    for needed in (mix, "without"):
        if not variants.get(needed):
            raise NoNumbers(f"{platform}: no runs of the variant '{needed}'")
    base, test = variants["without"], variants[mix]
    med = {name: [statistics.median(r[i] for r in runs.values()) for i in (0, 1)] for name, runs in (("b", base), ("t", test))}
    paired = [test[k][0] - base[k][0] for k in test if k in base]
    diff50, diff95 = (med["t"][i] - med["b"][i] for i in (0, 1))
    cells = [platform, mix, f"{len(test)}+{len(base)}", f"{med['b'][0]:.2f}", f"{med['t'][0]:.2f}", f"{diff50:+.2f}",
             f"{med['b'][1]:.2f}", f"{med['t'][1]:.2f}", f"{diff95:+.2f}",
             spread([r[0] for r in base.values()]), spread([r[0] for r in test.values()]), spread(paired) if paired else "-"]
    return cells, diff50


HEADER = ["platform", "dogs", "runs with+without", "P50 without", "P50 with", "P50 diff", "P95 without", "P95 with",
          "P95 diff", "spread without", "spread with", "paired P50 diff range"]
NOTE = ("All times are ms per tick for 1,000 dogs, one stand-in owner online. 'natural': every breed and role; 'looks': "
        "only dogs with Sonic Bark or Cuddle Buddy (worst case). All dogs sit, so they stay put: the looks of the perks run "
        "(the code never asks whether a dog sits), but no quirk starts, because only a dog not told to sit can start one "
        "(QuirkDog.isFree); only the look and the check of the quirks are measured. Paper's animal activation range is 128 for every variant. "
        "Target: P50 diff below 1.00.")


def table(found):
    rows = [row(platform, mix, variants) for platform, variants in sorted(found.items()) for mix in MIXES]
    lines = ["| " + " | ".join(HEADER) + " |", "|" + "---|" * len(HEADER)]
    lines += ["| " + " | ".join(cells) + " |" for cells, _ in rows]
    return "\n".join(lines) + "\n\n" + NOTE, [d for _, d in rows]


def main(argv):
    expect = float(argv[argv.index("--expect-slower-than") + 1]) if "--expect-slower-than" in argv else None
    try:
        text, diffs = table(read_dir(argv[1]))
    except NoNumbers as problem:
        print(f"No numbers: {problem}")
        return 1
    print(text)
    if expect is not None and min(diffs) < expect:
        print(f"Planted slowness not seen: smallest P50 diff {min(diffs):+.2f} ms is below {expect} ms.")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
