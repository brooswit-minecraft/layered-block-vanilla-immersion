import unittest

from check_gametest_count import RuntimeEvidenceError, verify_runtime_log

BATCH_HEADER = "Running test batch 'defaultBatch:0' (42 tests)...\n"


class CheckGameTestCountTest(unittest.TestCase):
    def test_exact_expected_count_passes(self):
        log = BATCH_HEADER + "=== 42 GAME TESTS COMPLETE IN 1.5s ===\nAll 42 required tests passed :)"
        self.assertEqual(verify_runtime_log(log), 42)

    def test_zero_tests_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("=== 0 GAME TESTS COMPLETE IN 0.1s ===\nAll 0 required tests passed :)")

    def test_fewer_than_expected_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("=== 41 GAME TESTS COMPLETE IN 1.0s ===\nAll 41 required tests passed :)")

    def test_grading_suite_alone_fails_closed(self):
        # Layered Block Vanilla Immersion: if the Dynamic Paths namespace is not enabled, only
        # Grading's own 23 tests run; that must not pass.
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("=== 23 GAME TESTS COMPLETE IN 1.0s ===\nAll 23 required tests passed :)")

    def test_dynamic_paths_suite_alone_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("=== 12 GAME TESTS COMPLETE IN 1.0s ===\nAll 12 required tests passed :)")

    def test_startup_failure_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("Failed to start the minecraft server")

    def test_reported_required_failure_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log(BATCH_HEADER
                                + "realvanilladirtblockgradesintoneighbourstandalone failed at 1, 2, 3! expected 5, got 0\n"
                                + "1 required tests failed :(")

    def test_mismatched_completed_and_passed_counts_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log(BATCH_HEADER + "=== 42 GAME TESTS COMPLETE IN 1.5s ===\nAll 41 required tests passed :)")

    def test_missing_summary_fails_closed(self):
        with self.assertRaises(RuntimeEvidenceError):
            verify_runtime_log("nothing useful here")


if __name__ == "__main__":
    unittest.main()
