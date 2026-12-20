import unittest

from check_duplicate_mod_refusal import RefusalEvidenceError, verify_refusal


class CheckDuplicateModRefusalTest(unittest.TestCase):
    def test_present_in_multiple_files_wording_passes(self):
        log = ("[main/ERROR] Loading errors encountered:\n"
               "\t- Mod layeredslopegrading is present in multiple files: layeredslopegrading-0.4.0.jar, main\n")
        self.assertIn("layeredslopegrading", verify_refusal(log, "layeredslopegrading"))

    def test_found_duplicate_mods_header_with_id_on_next_line_passes(self):
        log = ("[main/ERROR] Found duplicate mods:\n"
               "Mod ID: 'layeredslopedynamicpaths' from mod files: layeredslopedynamicpaths-0.2.2.jar, main\n")
        verify_refusal(log, "layeredslopedynamicpaths")

    def test_tests_completing_fails(self):
        log = ("Mod layeredslopegrading is present in multiple files\n"
               "=== 42 GAME TESTS COMPLETE IN 1.5s ===\n")
        with self.assertRaises(RefusalEvidenceError):
            verify_refusal(log, "layeredslopegrading")

    def test_server_finishing_startup_fails(self):
        with self.assertRaises(RefusalEvidenceError):
            verify_refusal("Mod layeredslopegrading is present in multiple files\nDone (3.2s)! For help", "layeredslopegrading")

    def test_duplicate_error_for_another_mod_fails(self):
        with self.assertRaises(RefusalEvidenceError):
            verify_refusal("Mod somethingelse is present in multiple files: a.jar, b.jar\n", "layeredslopegrading")

    def test_unrelated_crash_fails(self):
        with self.assertRaises(RefusalEvidenceError):
            verify_refusal("Exception in thread main java.lang.NoClassDefFoundError: layeredslopegrading\n", "layeredslopegrading")


if __name__ == "__main__":
    unittest.main()
