import tempfile
import unittest
from pathlib import Path

import load_table

LINE = "Percentiles: P50: {}ms P95: {}ms P99: 9.0ms, sample: 100\n"


def make(folder, name, p50, counts=(1000, 1, 1000)):
    body = "Average time per tick: 1.0ms\n" + LINE.format(p50, p50 + 1) * 2
    body += "".join(f"Test passed. Count: {n}\n" for n in counts)
    (Path(folder) / f"{name}.txt").write_text(body)


class LoadTableTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)

    def fill(self, natural=3.0, looks=4.0, without=2.0):
        for run in "123":
            make(self.tmp.name, f"paper-without-{run}", without)
            make(self.tmp.name, f"paper-natural-{run}", natural)
            make(self.tmp.name, f"paper-looks-{run}", looks)

    def main(self, *extra):
        return load_table.main(["x", self.tmp.name, *extra])

    def test_difference_and_spread_of_both_mixes(self):
        self.fill()
        make(self.tmp.name, "paper-natural-3", 3.4)
        text, diffs = load_table.table(load_table.read_dir(self.tmp.name))
        self.assertEqual(diffs, [1.0, 2.0])
        self.assertIn("| paper | natural | 3+3 | 2.00 | 3.00 | +1.00 |", text)
        self.assertIn("3.00-3.40", text)
        self.assertIn("| paper | looks |", text)

    def test_slow_is_only_reported(self):
        self.fill(natural=50.0, looks=60.0)
        self.assertEqual(self.main(), 0)

    def test_run_without_numbers_or_wrong_count_fails(self):
        self.fill()
        make(self.tmp.name, "paper-natural-1", 3.0, counts=(1000, 1, 999))
        self.assertEqual(self.main(), 1)
        (Path(self.tmp.name) / "paper-natural-1.txt").write_text("nothing here\n")
        self.assertEqual(self.main(), 1)

    def test_missing_variant_and_empty_folder_fail(self):
        make(self.tmp.name, "paper-natural-1", 3.0)
        self.assertEqual(self.main(), 1)
        with tempfile.TemporaryDirectory() as empty:
            self.assertEqual(load_table.main(["x", empty]), 1)

    def test_planted_slowness_is_seen_or_the_proof_fails(self):
        self.fill()
        self.assertEqual(self.main("--expect-slower-than", "0.5"), 0)
        self.fill(natural=2.1)
        self.assertEqual(self.main("--expect-slower-than", "0.5"), 1)


if __name__ == "__main__":
    unittest.main()
