#!/usr/bin/env python3
"""Prove an old standalone jar next to Layered Block Vanilla Immersion is refused, not run twice.

Layered Block Vanilla Immersion ships the `layeredslopegrading` and `layeredslopedynamicpaths`
mod entries in one jar. If a pack still has the old standalone Layered Slope Grading or Layered
Slopes Dynamic Paths jar installed, NeoForge's mod discovery sees the same mod id in two files and
must stop at load with a duplicate-mod error, so neither copy's event hooks ever run (no doubled
grading clicks, no footfall eroding twice).

Checks a `./gradlew runGameTestServer -PlegacyCoinstallJar=<old jar>` log for:
- a line naming the duplicated mod id together with duplicate wording. FML's exact text is not
  pinned here because it has changed between loader versions; the patterns cover the known forms
  ("Found duplicate mods" / "Mod ID: '<id>' from mod files: ..." and
  "Mod <id> is present in multiple files: ..."). Tighten this once a real run's wording is known.
- no GameTest completion summary and no server "Done (" line: the server must not have started.
"""
import re
import sys
from pathlib import Path


class RefusalEvidenceError(ValueError):
    """The log does not prove the duplicate jar was refused at load."""


DUPLICATE_WORDING = re.compile(r"duplicate|multiple files|more than once|present in multiple", re.I)


def verify_refusal(log_text, mod_id):
    if re.search(r"GAME TESTS COMPLETE", log_text):
        raise RefusalEvidenceError("GameTests ran: the server loaded with both copies installed")
    if re.search(r"\bDone \(\d", log_text):
        raise RefusalEvidenceError("the server finished starting with both copies installed")
    lines = log_text.splitlines()
    for index, line in enumerate(lines):
        if mod_id in line and DUPLICATE_WORDING.search(line):
            return line.strip()
        # "Found duplicate mods:" headers put the mod id on the following line.
        if DUPLICATE_WORDING.search(line) and any(mod_id in later for later in lines[index + 1:index + 4]):
            return line.strip()
    raise RefusalEvidenceError(f"no duplicate-mod error naming {mod_id} found in the log")


def main(argv):
    if len(argv) != 3:
        raise SystemExit(f"usage: {argv[0]} <gametest.log> <mod id>")
    try:
        evidence = verify_refusal(Path(argv[1]).read_text(errors="replace"), argv[2])
    except (OSError, RefusalEvidenceError) as error:
        raise SystemExit(f"duplicate-jar refusal check failed: {error}") from error
    print(f"duplicate-jar refusal check passed for {argv[2]}: {evidence}")


if __name__ == "__main__":
    main(sys.argv)
