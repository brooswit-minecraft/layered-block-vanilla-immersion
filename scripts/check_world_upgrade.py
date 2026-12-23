#!/usr/bin/env python3
"""Checks one existing-world upgrade run (CI job existing-world-upgrade).

A real NeoForge dedicated server first ran a world with the old standalone jars, then again with
only the Layered Block Vanilla Immersion jar. This compares the server's config/ folder (where
NeoForge 21.1 keeps SERVER configs; world/serverconfig/ only holds per-world overrides) from
before and after the upgrade and reads the second boot's log:

- the combined jar started once, with both mod entries, and logged the expected effective state;
- an existing layeredslopedynamicpaths-server.toml keeps every key and value it had, or (if the
  world never had one) is created with erosionEnabled = true. NeoForge rewrites that file's
  comments on the first start, because the erosionEnabled comment and default changed; only the
  values are a world's choices;
- layeredblockvanillaimmersion-server.toml is new, with grading = true and dynamicPaths = true.

Usage:
  check_world_upgrade.py LOG BEFORE_DIR AFTER_DIR VERSION GRADING PATHS PATHS_FILE
    GRADING, PATHS: on | off (the effective state the log must report)
    PATHS_FILE: kept (every value kept) | created
"""
import pathlib
import re
import sys
import tomllib

PATHS_FILE = "layeredslopedynamicpaths-server.toml"
SWITCHES_FILE = "layeredblockvanillaimmersion-server.toml"


def toml_bool(text, key):
    match = re.search(r"^\s*" + re.escape(key) + r"\s*=\s*(true|false)\s*$", text, re.MULTILINE)
    return None if match is None else match.group(1) == "true"


def flatten(text, prefix=""):
    """Every key of a TOML document as dotted path -> value; comments are dropped."""
    def walk(table, path):
        for key, value in table.items():
            dotted = f"{path}.{key}" if path else key
            if isinstance(value, dict):
                yield from walk(value, dotted)
            else:
                yield dotted, value
    return dict(walk(tomllib.loads(text), prefix))


def state_lines(log, version):
    pattern = re.compile(r"Layered Block Vanilla Immersion " + re.escape(version)
                         + r": grading=(on|off) \(grading=(true|false)\), dynamicPaths=(on|off) "
                         r"\(dynamicPaths=(true|false), erosionEnabled=(true|false)\)")
    return pattern.findall(log)


def check(log, before, after, version, grading, paths, paths_file):
    errors = []
    lines = state_lines(log, version)
    if len(lines) != 1:
        errors.append(f"expected exactly one 'Layered Block Vanilla Immersion {version}: ...' state line, found {len(lines)}")
    elif (lines[0][0], lines[0][2]) != (grading, paths):
        errors.append(f"effective state was grading={lines[0][0]}, dynamicPaths={lines[0][2]}; expected grading={grading}, dynamicPaths={paths}")
    if "Done (" not in log:
        errors.append("the upgraded server never reached 'Done ('")
    for marker in ("Layered Slope Grading scaffold loaded", "Layered Slope Dynamic Paths loaded"):
        count = log.count(marker)
        if count != 1:
            errors.append(f"expected '{marker}' once, found {count}")
    if "already registered" in log:
        errors.append("a mod entry refused to register its hooks twice")

    if SWITCHES_FILE in before:
        errors.append(f"{SWITCHES_FILE} existed before the upgrade")
    switches = after.get(SWITCHES_FILE)
    if switches is None:
        errors.append(f"{SWITCHES_FILE} was not created")
    else:
        for key in ("grading", "dynamicPaths"):
            if toml_bool(switches.decode(), key) is not True:
                errors.append(f"{SWITCHES_FILE}: expected {key} = true")

    old, new = before.get(PATHS_FILE), after.get(PATHS_FILE)
    if paths_file == "kept":
        if old is None:
            errors.append(f"{PATHS_FILE} did not exist before the upgrade")
        elif new is None:
            errors.append(f"{PATHS_FILE} disappeared during the upgrade")
        else:
            before_values, after_values = flatten(old.decode()), flatten(new.decode())
            for key, value in before_values.items():
                if key not in after_values:
                    errors.append(f"{PATHS_FILE}: {key} was removed (was {value!r})")
                elif after_values[key] != value:
                    errors.append(f"{PATHS_FILE}: {key} changed from {value!r} to {after_values[key]!r}")
    else:
        if old is not None:
            errors.append(f"{PATHS_FILE} already existed before the upgrade")
        elif new is None or toml_bool(new.decode(), "erosionEnabled") is not True:
            errors.append(f"{PATHS_FILE} was not created with erosionEnabled = true")
    return errors


def read_dir(path):
    root = pathlib.Path(path)
    return {f.name: f.read_bytes() for f in root.glob("*.toml")} if root.is_dir() else {}


def main(argv):
    if len(argv) != 8:
        print(__doc__)
        return 2
    _, log, before, after, version, grading, paths, paths_file = argv
    errors = check(pathlib.Path(log).read_text(errors="replace"), read_dir(before), read_dir(after),
                   version, grading, paths, paths_file)
    for error in errors:
        print(f"::error::{error}")
    if not errors:
        detail = "created with erosionEnabled = true" if paths_file == "created" else "kept every value"
        print(f"World upgrade OK: grading={grading}, dynamicPaths={paths}, {PATHS_FILE} {detail}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
