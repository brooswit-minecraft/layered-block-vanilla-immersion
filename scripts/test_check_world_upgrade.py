import unittest

import check_world_upgrade as cwu

LOG = ("[Server thread/INFO] Layered Slope Grading scaffold loaded\n"
       "[Server thread/INFO] Layered Slope Dynamic Paths loaded\n"
       "[Server thread/INFO] Done (3.1s)! For help, type \"help\"\n"
       "[Server thread/INFO] Layered Block Vanilla Immersion 0.5.0: grading=on (grading=true), "
       "dynamicPaths=off (dynamicPaths=true, erosionEnabled=false)\n")
SWITCHES = b"grading = true\ndynamicPaths = true\n"
OLD_PATHS = b"erosionEnabled = false\nwalkErosion = true\n"


class CheckWorldUpgradeTest(unittest.TestCase):
    def test_kept_false_passes(self):
        before = {cwu.PATHS_FILE: OLD_PATHS}
        after = {cwu.PATHS_FILE: OLD_PATHS, cwu.SWITCHES_FILE: SWITCHES}
        self.assertEqual(cwu.check(LOG, before, after, "0.5.0", "on", "off", "kept"), [])

    def test_changed_value_fails(self):
        before = {cwu.PATHS_FILE: OLD_PATHS}
        after = {cwu.PATHS_FILE: b"erosionEnabled = true\nwalkErosion = true\n", cwu.SWITCHES_FILE: SWITCHES}
        errors = cwu.check(LOG, before, after, "0.5.0", "on", "off", "kept")
        self.assertTrue(any("erosionEnabled changed" in e for e in errors), errors)

    def test_rewritten_comments_with_same_values_pass(self):
        before = {cwu.PATHS_FILE: b"#Master switch\nerosionEnabled = false\n[walk]\n\tchance = 0.5\n"}
        after = {cwu.PATHS_FILE: b"#Master switch, new text\n#Default: true\nerosionEnabled = false\n\n[walk]\n\t#Chance\n\tchance = 0.5\n",
                 cwu.SWITCHES_FILE: SWITCHES}
        self.assertEqual(cwu.check(LOG, before, after, "0.5.0", "on", "off", "kept"), [])

    def test_removed_key_fails(self):
        before = {cwu.PATHS_FILE: OLD_PATHS}
        after = {cwu.PATHS_FILE: b"erosionEnabled = false\n", cwu.SWITCHES_FILE: SWITCHES}
        errors = cwu.check(LOG, before, after, "0.5.0", "on", "off", "kept")
        self.assertTrue(any("walkErosion was removed" in e for e in errors), errors)

    def test_wrong_effective_state_fails(self):
        before = {cwu.PATHS_FILE: OLD_PATHS}
        after = {cwu.PATHS_FILE: OLD_PATHS, cwu.SWITCHES_FILE: SWITCHES}
        errors = cwu.check(LOG, before, after, "0.5.0", "on", "on", "kept")
        self.assertTrue(any("effective state" in e for e in errors), errors)

    def test_created_paths_file_needs_erosion_true(self):
        log = LOG.replace("dynamicPaths=off", "dynamicPaths=on").replace("erosionEnabled=false", "erosionEnabled=true")
        after = {cwu.PATHS_FILE: b"erosionEnabled = true\n", cwu.SWITCHES_FILE: SWITCHES}
        self.assertEqual(cwu.check(log, {}, after, "0.5.0", "on", "on", "created"), [])
        after[cwu.PATHS_FILE] = b"erosionEnabled = false\n"
        self.assertTrue(cwu.check(log, {}, after, "0.5.0", "on", "on", "created"))

    def test_double_registration_fails(self):
        log = LOG + "Layered Slope Dynamic Paths loaded\n"
        before = {cwu.PATHS_FILE: OLD_PATHS}
        after = {cwu.PATHS_FILE: OLD_PATHS, cwu.SWITCHES_FILE: SWITCHES}
        self.assertTrue(cwu.check(log, before, after, "0.5.0", "on", "off", "kept"))


if __name__ == "__main__":
    unittest.main()
