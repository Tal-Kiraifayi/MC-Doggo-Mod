import tempfile
import unittest
from pathlib import Path

import load_table

LINE = "Percentiles: P50: {} ms P95: {} ms P99: 9.0 ms, sample: 100\n"


def make(folder, name, p50, p95=None, count=1000):
    body = "Average time per tick: 1.0 ms\n" + (LINE.format(p50, p95 or p50 + 1) * 2)
    body += f"Test passed, count: {count}\n" if count is not None else ""
    (Path(folder) / f"{name}.txt").write_text(body)


class LoadTableTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)

    def fill(self, with_p50=3.0, without_p50=2.0):
        for run in "123":
            make(self.tmp.name, f"paper-without-{run}", without_p50)
            make(self.tmp.name, f"paper-with-{run}", with_p50)

    def test_difference_and_spread(self):
        self.fill()
        make(self.tmp.name, "paper-with-3", 3.4)
        text, diffs = load_table.table(load_table.read_dir(self.tmp.name))
        self.assertEqual(diffs, [1.0])
        self.assertIn("| paper | 3+3 | 2.00 | 3.00 | +1.00 |", text)
        self.assertIn("3.00-3.40", text)

    def test_slow_is_only_reported(self):
        self.fill(with_p50=50.0)
        self.assertEqual(load_table.main(["x", self.tmp.name]), 0)

    def test_run_without_numbers_or_wrong_count_fails(self):
        self.fill()
        make(self.tmp.name, "paper-with-1", 3.0, count=999)
        self.assertEqual(load_table.main(["x", self.tmp.name]), 1)
        (Path(self.tmp.name) / "paper-with-1.txt").write_text("nothing here\n")
        self.assertEqual(load_table.main(["x", self.tmp.name]), 1)

    def test_missing_variant_and_empty_folder_fail(self):
        make(self.tmp.name, "paper-with-1", 3.0)
        self.assertEqual(load_table.main(["x", self.tmp.name]), 1)
        with tempfile.TemporaryDirectory() as empty:
            self.assertEqual(load_table.main(["x", empty]), 1)

    def test_planted_slowness_is_seen_or_the_proof_fails(self):
        self.fill(with_p50=4.0)
        self.assertEqual(load_table.main(["x", self.tmp.name, "--expect-slower-than", "1"]), 0)
        self.fill(with_p50=2.1)
        self.assertEqual(load_table.main(["x", self.tmp.name, "--expect-slower-than", "1"]), 1)


if __name__ == "__main__":
    unittest.main()
