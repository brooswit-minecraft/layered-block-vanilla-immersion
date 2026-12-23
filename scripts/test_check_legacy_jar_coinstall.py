import unittest

from check_legacy_jar_coinstall import (
    CoinstallEvidenceError,
    verify_refused,
    verify_superseded,
    verify_version_order,
)

# Lines from the legacy-jar-coinstall run on 0443f70 with layeredslopedynamicpaths-0.2.2.jar
# (FML 4.0.44 / NeoForge 21.1.250), stack trace trimmed.
PATHS_REFUSED_LOG = """\
[18:07:14] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file main with {layeredslopegrading,layeredslopedynamicpaths} mods - versions {0.5.0,0.5.0}
[18:07:14] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file layeredslopedynamicpaths-0.2.2.jar with {layeredslopedynamicpaths} mods - versions {0.2.2}
[18:07:14] [main/ERROR] [ne.ne.fm.lo.UniqueModListBuilder/LOADING]: Found duplicate mods:
ERROR: fml.modloadingissue.duplicate_mod [layeredslopedynamicpaths; main, layeredslopedynamicpaths-0.2.2.jar]
[18:07:14] [main/ERROR] [ne.ne.fm.lo.mo.ModDiscoverer/SCAN]: Failed to build unique mod list after mod discovery.
net.neoforged.fml.ModLoadingException: Loading errors encountered:
\t- Mod layeredslopedynamicpaths is present in multiple files: main, layeredslopedynamicpaths-0.2.2.jar

\tat MC-BOOTSTRAP/fml_loader@4.0.44/net.neoforged.fml.loading.UniqueModListBuilder.buildUniqueList(UniqueModListBuilder.java:85)
[18:07:14] [main/ERROR] [ne.ne.fm.lo.mo.ModDiscoverer/SCAN]: Mod Discovery failed. Skipping dependency discovery.
"""

# Lines from the legacy-jar-coinstall run on 6d67042 with layeredslopegrading-0.4.0.jar and the
# combined mod built at 0.5.0, the expected outcome (paths shortened). FML's discovery "Mod List"
# prints one line per file, under its first mod id, so Dynamic Paths has no line of its own.
GRADING_SUPERSEDED_LOG = """\
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file main with {layeredslopegrading,layeredslopedynamicpaths} mods - versions {0.5.0,0.5.0}
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file layeredslopegrading-0.4.0.jar with {layeredslopegrading} mods - versions {0.4.0}
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.UniqueModListBuilder/]: Found 2 mods for first modid layeredslopegrading, selecting most recent based on version data
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.UniqueModListBuilder/]: Selected file main for modid layeredslopegrading with version 0.5.0
[18:41:58] [main/INFO] [ne.ne.fm.lo.mo.ModDiscoverer/]:
     Mod List:
\t\tName Version (Mod Id)

\t\tLayered Block Vanilla Immersion 0.5.0 (layeredslopegrading)
\t\tLayered Slopes 0.3.0 (layeredslopes)
\t\tMinecraft 1.21.1 (minecraft)
\t\tNeoForge 21.1.250 (neoforge)
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.mo.ModFile/LOADING]: Loading mod file /work/build/classes/java/main with languages []
[18:41:58] [main/DEBUG] [ne.ne.fm.lo.mo.ModFile/LOADING]: Loading mod file /work/build/layeredslopes/layeredslopes-0.3.0.jar with languages []
[18:42:08] [Server thread/INFO] [minecraft/GameTestServer]: ========= 42 GAME TESTS COMPLETE IN 1.192 s ======================
[18:42:08] [Server thread/INFO] [minecraft/GameTestServer]: All 42 required tests passed :)
"""

# Lines from the run on 0443f70 with layeredslopegrading-0.4.0.jar, where the dev build still had
# version 0.0.0: FML kept the OLD jar and dropped the whole combined mod (both entries).
GRADING_OLD_JAR_WON_LOG = """\
[18:07:25] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file main with {layeredslopegrading,layeredslopedynamicpaths} mods - versions {0.0.0,0.0.0}
[18:07:25] [main/DEBUG] [ne.ne.fm.lo.mo.ModFileInfo/LOADING]: Found valid mod file layeredslopegrading-0.4.0.jar with {layeredslopegrading} mods - versions {0.4.0}
[18:07:25] [main/DEBUG] [ne.ne.fm.lo.UniqueModListBuilder/]: Found 2 mods for first modid layeredslopegrading, selecting most recent based on version data
[18:07:25] [main/DEBUG] [ne.ne.fm.lo.UniqueModListBuilder/]: Selected file layeredslopegrading-0.4.0.jar for modid layeredslopegrading with version 0.4.0
[18:07:25] [main/INFO] [ne.ne.fm.lo.mo.ModDiscoverer/]:
     Mod List:
\t\tName Version (Mod Id)

\t\tLayered Slope Grading 0.4.0 (layeredslopegrading)
\t\tLayered Slopes 0.3.0 (layeredslopes)
\t\tMinecraft 1.21.1 (minecraft)
\t\tNeoForge 21.1.250 (neoforge)
[18:07:25] [main/DEBUG] [ne.ne.fm.lo.mo.ModFile/LOADING]: Loading mod file /work/legacy/layeredslopegrading-0.4.0.jar with languages []
[18:07:38] [Server thread/INFO] [minecraft/GameTestServer]: ========= 23 GAME TESTS COMPLETE IN 1.418 s ======================
"""


class RefusedTest(unittest.TestCase):
    def test_real_fml_4_0_44_refusal_passes(self):
        evidence = verify_refused(PATHS_REFUSED_LOG, "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")
        self.assertEqual(
            "Mod layeredslopedynamicpaths is present in multiple files: main, layeredslopedynamicpaths-0.2.2.jar",
            evidence)

    def test_tests_completing_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused(PATHS_REFUSED_LOG + "=== 42 GAME TESTS COMPLETE IN 1.5s ===\n",
                           "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_server_finishing_startup_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused(PATHS_REFUSED_LOG + "Done (3.2s)! For help\n",
                           "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_duplicate_error_for_another_mod_fails(self):
        log = PATHS_REFUSED_LOG.replace("layeredslopedynamicpaths", "somethingelse")
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused(log, "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_duplicate_error_not_naming_the_old_jar_fails(self):
        log = PATHS_REFUSED_LOG.replace("layeredslopedynamicpaths-0.2.2.jar", "layeredslopedynamicpaths-9.9.9.jar")
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused(log, "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_message_without_the_fml_issue_line_fails(self):
        log = "\n".join(line for line in PATHS_REFUSED_LOG.splitlines() if "modloadingissue" not in line)
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused(log, "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_loose_duplicate_wording_alone_no_longer_passes(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused("Found duplicate mods:\nMod ID: 'layeredslopedynamicpaths' from mod files: a.jar, b.jar\n",
                           "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")

    def test_unrelated_crash_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_refused("Exception in thread main java.lang.NoClassDefFoundError: layeredslopedynamicpaths\n",
                           "layeredslopedynamicpaths", "layeredslopedynamicpaths-0.2.2.jar")


class SupersededTest(unittest.TestCase):
    def check(self, log, version="0.5.0"):
        return verify_superseded(log, "layeredslopegrading", "layeredslopegrading-0.4.0.jar", version)

    def test_combined_jar_selected_passes(self):
        self.assertEqual("Selected file main for modid layeredslopegrading with version 0.5.0",
                         self.check(GRADING_SUPERSEDED_LOG))

    def test_real_run_where_the_old_jar_won_fails(self):
        with self.assertRaisesRegex(CoinstallEvidenceError, "not newer"):
            self.check(GRADING_OLD_JAR_WON_LOG, version="0.0.0")

    def test_old_jar_selected_fails_even_if_version_argument_claims_newer(self):
        with self.assertRaisesRegex(CoinstallEvidenceError, "selected the old"):
            self.check(GRADING_OLD_JAR_WON_LOG)

    def test_duplicate_error_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            self.check(GRADING_SUPERSEDED_LOG + "Found duplicate mods:\n")

    def test_double_hook_registration_fails(self):
        log = GRADING_SUPERSEDED_LOG + (
            "[main/ERROR] Layered Block Vanilla Immersion: grading hooks were already registered; "
            "refusing to register them twice\n")
        with self.assertRaisesRegex(CoinstallEvidenceError, "twice"):
            self.check(log)

    def test_old_jar_never_installed_fails(self):
        log = "\n".join(line for line in GRADING_SUPERSEDED_LOG.splitlines()
                        if "layeredslopegrading-0.4.0.jar with" not in line)
        with self.assertRaisesRegex(CoinstallEvidenceError, "never saw"):
            self.check(log)

    def test_no_de_duplication_line_fails(self):
        log = GRADING_SUPERSEDED_LOG.replace("Found 2 mods for first modid", "Found mods for modid")
        with self.assertRaises(CoinstallEvidenceError):
            self.check(log)

    def test_old_jar_loaded_fails(self):
        log = GRADING_SUPERSEDED_LOG + "Loading mod file /work/legacy/layeredslopegrading-0.4.0.jar with languages []\n"
        with self.assertRaisesRegex(CoinstallEvidenceError, "loaded"):
            self.check(log)

    def test_selected_file_without_both_entries_fails(self):
        log = GRADING_SUPERSEDED_LOG.replace(
            "{layeredslopegrading,layeredslopedynamicpaths} mods - versions {0.5.0,0.5.0}",
            "{layeredslopegrading} mods - versions {0.5.0}")
        with self.assertRaisesRegex(CoinstallEvidenceError, "not the combined jar"):
            self.check(log)

    def test_grading_missing_from_mod_list_fails(self):
        log = "\n".join(line for line in GRADING_SUPERSEDED_LOG.splitlines() if "(layeredslopegrading)" not in line)
        with self.assertRaisesRegex(CoinstallEvidenceError, "once in the mod list"):
            self.check(log)

    def test_mod_list_with_wrong_version_fails(self):
        log = GRADING_SUPERSEDED_LOG.replace("Vanilla Immersion 0.5.0 (", "Vanilla Immersion 0.4.0 (")
        with self.assertRaisesRegex(CoinstallEvidenceError, "expected version"):
            self.check(log)

    def test_second_file_for_dynamic_paths_in_mod_list_fails(self):
        log = GRADING_SUPERSEDED_LOG.replace(
            "\t\tLayered Slopes 0.3.0 (layeredslopes)",
            "\t\tLayered Slopes Dynamic Paths 0.2.2 (layeredslopedynamicpaths)\n\t\tLayered Slopes 0.3.0 (layeredslopes)")
        with self.assertRaisesRegex(CoinstallEvidenceError, "second file"):
            self.check(log)


class VersionOrderTest(unittest.TestCase):
    def test_next_release_after_every_tag_passes(self):
        verify_version_order("0.5.0", "0.4.0", ["v0.1.0", "v0.2.0", "v0.4.0", "v0.4.1"])

    def test_numeric_not_lexical_comparison(self):
        verify_version_order("0.10.0", "0.4.0", ["v0.9.0", "v0.4.0"])

    def test_dev_placeholder_version_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_version_order("0.0.0", "0.4.0", ["v0.4.0"])

    def test_equal_to_newest_tag_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_version_order("0.4.1", "0.4.0", ["v0.4.0", "v0.4.1"])

    def test_no_tags_fails(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_version_order("0.5.0", "0.4.0", [])

    def test_non_release_tags_are_ignored(self):
        with self.assertRaises(CoinstallEvidenceError):
            verify_version_order("0.5.0", "0.4.0", ["nightly", "v1.0.0-rc1"])


if __name__ == "__main__":
    unittest.main()
