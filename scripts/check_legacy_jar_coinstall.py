#!/usr/bin/env python3
"""Check what NeoForge does when an old standalone jar is left next to Layered Block Vanilla Immersion.

Layered Block Vanilla Immersion is one jar with two mod entries: `layeredslopegrading` (listed
first, so it is the file's "first mod id") and `layeredslopedynamicpaths`. FML's
UniqueModListBuilder (loader 4.0.44, NeoForge 21.1.250) handles a leftover old jar in one of two
ways, both seen in the legacy-jar-coinstall CI job's logs:

* Old Layered Slope Grading jar (`layeredslopegrading-0.4.0.jar`, first mod id
  `layeredslopegrading`): FML groups mod files by their first mod id and keeps only the one with
  the highest version:

      Found 2 mods for first modid layeredslopegrading, selecting most recent based on version data
      Selected file <file> for modid layeredslopegrading with version <version>

  The combined jar continues Grading's own version line (every Grading release is a tag in this
  repository, and the combined jar's version is the next release after the newest tag), so it is
  always the newer file. The old jar is dropped before any of its classes load, the server starts
  normally and nothing runs twice. Mode `superseded` checks exactly that.

* Old Layered Slopes Dynamic Paths jar (`layeredslopedynamicpaths-0.2.2.jar`): its first mod id
  is unique, so both files survive the first-mod-id step and FML then finds
  `layeredslopedynamicpaths` in two files and stops discovery:

      Found duplicate mods:
      ERROR: fml.modloadingissue.duplicate_mod [layeredslopedynamicpaths; main, layeredslopedynamicpaths-0.2.2.jar]
      - Mod layeredslopedynamicpaths is present in multiple files: main, layeredslopedynamicpaths-0.2.2.jar

  The server never starts. Mode `refused` checks exactly that (in a dev run the combined mod's
  file is called `main`; in a real install it is the combined jar's file name).

Mode `version-order` proves the selection direction above can't flip: the combined version must
be strictly newer than the old jar and than every release tag in this repository, which includes
every standalone Grading jar ever published.

Usage:
  check_legacy_jar_coinstall.py refused <log> <mod id> <legacy jar file name>
  check_legacy_jar_coinstall.py superseded <log> <mod id> <legacy jar file name> <combined version>
  check_legacy_jar_coinstall.py version-order <combined version> <legacy version> <release tag>...
"""
import re
import sys
from pathlib import Path

COMBINED_MOD_IDS = ("layeredslopegrading", "layeredslopedynamicpaths")
VERSION_RE = re.compile(r"^v?(\d+)\.(\d+)\.(\d+)$")


class CoinstallEvidenceError(ValueError):
    """The log does not prove the expected outcome for the leftover old jar."""


def parse_version(text):
    match = VERSION_RE.match(text.strip())
    if not match:
        raise CoinstallEvidenceError(f"not a plain X.Y.Z version: {text!r}")
    return tuple(int(part) for part in match.groups())


def _server_started(log_text):
    return bool(re.search(r"GAME TESTS COMPLETE", log_text) or re.search(r"\bDone \(\d", log_text))


def verify_refused(log_text, mod_id, legacy_jar):
    """The old jar shares a non-first mod id with the combined jar: FML must stop at discovery."""
    if _server_started(log_text):
        raise CoinstallEvidenceError("the server started (GameTests ran or 'Done (' logged) with both copies installed")
    if not re.search(r"Found duplicate mods:", log_text):
        raise CoinstallEvidenceError("no 'Found duplicate mods:' error in the log")
    issue = re.search(
        r"fml\.modloadingissue\.duplicate_mod \[" + re.escape(mod_id) + r"; ([^\]]*)\]", log_text)
    if not issue or legacy_jar not in issue.group(1):
        raise CoinstallEvidenceError(
            f"no 'fml.modloadingissue.duplicate_mod [{mod_id}; ...]' issue naming {legacy_jar}")
    message = re.search(
        r"Mod " + re.escape(mod_id) + r" is present in multiple files: ([^\r\n]*)", log_text)
    if not message or legacy_jar not in message.group(1):
        raise CoinstallEvidenceError(
            f"no 'Mod {mod_id} is present in multiple files: ...' message naming {legacy_jar}")
    return message.group(0).strip()


def _mod_list_entries(log_text):
    """(name and version text, mod id) pairs from the first 'Mod List:' block FML prints."""
    lines = log_text.splitlines()
    for index, line in enumerate(lines):
        if line.strip() == "Mod List:":
            entries = []
            for entry in lines[index + 1:]:
                stripped = entry.strip()
                if not stripped or stripped == "Name Version (Mod Id)":
                    continue
                match = re.match(r"^(.*) \(([a-z0-9_.-]+)\)$", stripped)
                if not match:
                    break
                entries.append((match.group(1), match.group(2)))
            return entries
    raise CoinstallEvidenceError("no 'Mod List:' block in the log")


def verify_superseded(log_text, mod_id, legacy_jar, combined_version):
    """The old jar shares the combined jar's first mod id: FML must keep the combined jar only."""
    if re.search(r"Found duplicate mods:|fml\.modloadingissue\.duplicate_mod", log_text):
        raise CoinstallEvidenceError("FML reported a duplicate mod; expected the old jar to be dropped silently")
    if "refusing to register them twice" in log_text:
        raise CoinstallEvidenceError("a hook registration ran twice")

    legacy = re.search(
        r"Found valid mod file " + re.escape(legacy_jar) + r" with \{" + re.escape(mod_id)
        + r"\} mods - versions \{([^}]*)\}",
        log_text)
    if not legacy:
        raise CoinstallEvidenceError(f"FML never saw {legacy_jar} as a {mod_id} mod file: it wasn't installed")
    if parse_version(combined_version) <= parse_version(legacy.group(1)):
        raise CoinstallEvidenceError(
            f"combined version {combined_version} is not newer than the old jar's {legacy.group(1)}")

    if not re.search(
            r"Found 2 mods for first modid " + re.escape(mod_id) + r", selecting most recent based on version data",
            log_text):
        raise CoinstallEvidenceError(f"FML did not de-duplicate two files for first mod id {mod_id}")
    selected = re.findall(
        r"Selected file (\S+) for modid " + re.escape(mod_id) + r" with version (\S+)", log_text)
    if len(selected) != 1:
        raise CoinstallEvidenceError(f"expected one 'Selected file ... for modid {mod_id}' line, got {len(selected)}")
    selected_file, selected_version = selected[0]
    if selected_file == legacy_jar:
        raise CoinstallEvidenceError(f"FML selected the old {legacy_jar} and dropped the combined mod")
    if selected_version != combined_version:
        raise CoinstallEvidenceError(
            f"FML selected version {selected_version} for {mod_id}, expected the combined {combined_version}")
    if re.search(r"Loading mod file \S*" + re.escape(legacy_jar), log_text):
        raise CoinstallEvidenceError(f"FML loaded {legacy_jar}")

    # The selected file must be the combined jar, carrying both entries at the combined version.
    both_ids = ",".join(COMBINED_MOD_IDS)
    both_versions = ",".join([combined_version] * len(COMBINED_MOD_IDS))
    if not re.search(
            r"Found valid mod file " + re.escape(selected_file) + r" with \{" + re.escape(both_ids)
            + r"\} mods - versions \{" + re.escape(both_versions) + r"\}",
            log_text):
        raise CoinstallEvidenceError(
            f"selected file {selected_file} is not the combined jar with {{{both_ids}}} at {combined_version}")

    # FML's discovery "Mod List" prints one line per file, named after its first mod id.
    entries = _mod_list_entries(log_text)
    matching = [text for text, entry_id in entries if entry_id == mod_id]
    if len(matching) != 1:
        raise CoinstallEvidenceError(f"expected {mod_id} once in the mod list, got {len(matching)}")
    if not matching[0].endswith(" " + combined_version):
        raise CoinstallEvidenceError(
            f"mod list shows {mod_id} as '{matching[0]}', expected version {combined_version}")
    others = [text for text, entry_id in entries if entry_id in COMBINED_MOD_IDS and entry_id != mod_id]
    if others:
        raise CoinstallEvidenceError(f"mod list has a second file for the combined mod's ids: {others}")
    return f"Selected file {selected_file} for modid {mod_id} with version {selected_version}"


def verify_version_order(combined_version, legacy_version, release_tags):
    """The combined jar must be newer than the old jar and than every release ever tagged here."""
    combined = parse_version(combined_version)
    if combined <= parse_version(legacy_version):
        raise CoinstallEvidenceError(f"combined version {combined_version} is not newer than {legacy_version}")
    released = [tag for tag in release_tags if VERSION_RE.match(tag)]
    if not released:
        raise CoinstallEvidenceError("no release tags given: can't prove the combined version is the newest")
    newest = max(released, key=parse_version)
    if combined <= parse_version(newest):
        raise CoinstallEvidenceError(f"combined version {combined_version} is not newer than release {newest}")
    return f"{combined_version} is newer than {legacy_version} and every release tag (newest {newest})"


def main(argv):
    mode, args = (argv[1], argv[2:]) if len(argv) > 1 else (None, [])
    try:
        if mode == "refused" and len(args) == 3:
            evidence = verify_refused(Path(args[0]).read_text(errors="replace"), args[1], args[2])
        elif mode == "superseded" and len(args) == 4:
            evidence = verify_superseded(Path(args[0]).read_text(errors="replace"), args[1], args[2], args[3])
        elif mode == "version-order" and len(args) >= 2:
            evidence = verify_version_order(args[0], args[1], args[2:])
        else:
            raise SystemExit("usage:" + __doc__.split("Usage:", 1)[1])
    except (OSError, CoinstallEvidenceError) as error:
        raise SystemExit(f"legacy-jar coinstall check ({mode}) failed: {error}") from error
    print(f"legacy-jar coinstall check ({mode}) passed: {evidence}")


if __name__ == "__main__":
    main(sys.argv)
