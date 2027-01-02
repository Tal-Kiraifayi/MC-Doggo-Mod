"""Turns the raw `/tick query` output of run-load.sh into one table. A report, not a gate: slowness never fails it.

Usage: load_table.py <results dir> [--expect-slower-than MS]
Files: <platform>-<with|without>-<run>.txt. Fails when a file has no numbers or no count of 1,000 wolves, or a variant
is missing. Only the proof run passes --expect-slower-than: the P50 difference must then be at least MS.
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
    if [int(n) for n in COUNT.findall(text)] != [WOLVES]:
        raise NoNumbers(f"{name}: the wolf count is not {WOLVES}")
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


def row(platform, variants):
    for needed in ("with", "without"):
        if not variants.get(needed):
            raise NoNumbers(f"{platform}: no runs of the variant '{needed}'")
    runs = {v: list(variants[v].values()) for v in variants}
    med = {v: [statistics.median(r[i] for r in runs[v]) for i in (0, 1)] for v in runs}
    paired = [variants["with"][k][0] - variants["without"][k][0] for k in variants["with"] if k in variants["without"]]
    diff50, diff95 = (med["with"][i] - med["without"][i] for i in (0, 1))
    cells = [platform, f"{len(runs['with'])}+{len(runs['without'])}",
             f"{med['without'][0]:.2f}", f"{med['with'][0]:.2f}", f"{diff50:+.2f}",
             f"{med['without'][1]:.2f}", f"{med['with'][1]:.2f}", f"{diff95:+.2f}",
             spread([r[0] for r in runs["without"]]), spread([r[0] for r in runs["with"]]),
             spread(paired) if paired else "-"]
    return cells, diff50


HEADER = ["platform", "runs with+without", "P50 without", "P50 with", "P50 diff", "P95 without", "P95 with", "P95 diff",
          "run spread without", "run spread with", "paired P50 diff range"]


def table(found):
    rows = [row(platform, variants) for platform, variants in sorted(found.items())]
    lines = ["| " + " | ".join(HEADER) + " |", "|" + "---|" * len(HEADER)]
    lines += ["| " + " | ".join(cells) + " |" for cells, _ in rows]
    return "\n".join(lines) + "\n\nAll times are ms per tick for 1,000 dogs. Target: P50 diff below 1.00.", [d for _, d in rows]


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
