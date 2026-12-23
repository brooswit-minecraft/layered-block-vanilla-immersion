"""CI-only check that the shipped jar has no commands, on a real NeoForge dedicated server.

1. The shipped jar has no class that registers a command.
2. With only the shipped jar and Layered Blocks, the server starts with grading on, and the
   console does not know the test command.
3. With the test-only fixture mod added, the same command is there and moves one real layer.

Usage: python3 scripts/check_shipped_commands.py <mod jar> --qa-fixture <jar> --layered-blocks <jar>
"""
import argparse
import tempfile
from pathlib import Path

import neoforge_server as neoforge

# A flat world's surface is grass at Y=-61, so Y=-60 is the first free block.
SMOOTH = "dtsmooth 8 -60 8 east"
SOURCE = "8 -60 8 minecraft:dirt"


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mod")
    parser.add_argument("--qa-fixture", required=True)
    parser.add_argument("--layered-blocks", required=True)
    args = parser.parse_args()

    shipped = neoforge.command_classes(args.mod)
    if shipped:
        raise SystemExit(f"The shipped jar registers commands: {shipped}")
    if not neoforge.command_classes(args.qa_fixture):
        raise SystemExit("The QA fixture jar registers no command")

    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as directory:
        root = Path(directory)
        neoforge.install(root, neoforge.neo_version(Path(__file__).resolve().parent.parent),
                         {"level-type": "minecraft\\:flat", "online-mode": "false", "spawn-protection": "0"})

        neoforge.set_mods(root, args.mod, args.layered_blocks)
        with neoforge.Server(root) as server:
            # The mod reports its settings just after "Done", so read the log once a command has answered.
            server.run(SMOOTH, neoforge.NO_SUCH_COMMAND)
            if not any("Layered Block Vanilla Immersion" in line and "grading=on" in line for line in server.log):
                raise RuntimeError("The shipped mod did not report grading=on")
        print("Verified: the shipped jar starts with grading on and has no test command", flush=True)

        neoforge.set_mods(root, args.mod, args.layered_blocks, args.qa_fixture)
        with neoforge.Server(root) as server:
            server.run("forceload add 0 0 15 15", r"[Mm]arked|No chunks")
            server.run(f"setblock {SOURCE}", r"Changed the block")
            server.run(SMOOTH, r"Moved one layer east")
            if server.test(f"if block {SOURCE}"):
                raise RuntimeError("The test command reported a move, but the source block did not change")
        print("Verified: the fixture's test command moves one layer", flush=True)


if __name__ == "__main__":
    main()
