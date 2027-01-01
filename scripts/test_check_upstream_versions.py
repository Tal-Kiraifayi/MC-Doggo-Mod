#!/usr/bin/env python3
"""Tests the support window of the daily version check, without network."""

import unittest

from check_upstream_versions import in_support_window

RELEASES = ["26.4.1", "26.4", "26.3", "26.2", "26.1.2", "26.1.1", "26.1"]


class SupportWindowTest(unittest.TestCase):
    def test_an_update_of_the_latest_version_does_not_push_the_one_before_out(self):
        self.assertTrue(in_support_window("26.3", RELEASES))

    def test_the_latest_version_and_its_first_release_are_inside(self):
        self.assertTrue(in_support_window("26.4.1", RELEASES))
        self.assertTrue(in_support_window("26.4", RELEASES))

    def test_two_versions_back_is_outside(self):
        self.assertFalse(in_support_window("26.2", RELEASES))

    def test_an_older_version_with_updates_of_its_own_is_outside(self):
        self.assertFalse(in_support_window("26.1.2", RELEASES))

    def test_the_first_version_of_a_year_follows_the_last_of_the_year_before(self):
        self.assertTrue(in_support_window("26.4", ["27.1", "26.4.1", "26.4", "26.3"]))
        self.assertFalse(in_support_window("26.3", ["27.1", "26.4.1", "26.4", "26.3"]))


if __name__ == "__main__":
    unittest.main()
