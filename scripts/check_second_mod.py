"""CI-only check of another mod's own ground, on a real NeoForge dedicated server with the built jar.

src/secondMod has five full blocks with layers of their own. Its data says what may happen to each:

  ash      in the shared list, tagged erodible             footsteps and grading
  dust     the same, but worth 15 layers                   grading from 15; footsteps leave it alone
  clinker  in the shared list, tagged gradeable            grading only
  cinder   the same, but code pairs it with ash's layers   grading into ash layers: code wins
  slag     in the shared list, not tagged                  nothing, until a data pack tags it

1. During setup, before any world, only the pair from code is there.
2. In a new world each block does exactly the above. Layers already placed wear down whatever the tags
   say, as they always did. With --wall-layers, layers on walls are left alone.
3. A data pack that tags slag, and lists and tags a vanilla block, works after /reload.
4. After a restart every block is as it was left, and all of it still works.

A footstep is the test-only command dtfootstep: the call a walking or landing entity ends in, without
its roll of the dice. No player walks here.

Usage: python3 scripts/check_second_mod.py <mod jar> --qa-fixture <jar> --second-mod <jar>
       --layered-blocks <jar> [--wall-layers]
"""
import argparse
import json
import tempfile
import time
from pathlib import Path

import neoforge_server as neoforge

BEFORE_A_WORLD = "Second mod before a world: ash=null, cinder=Block{secondmod:layered_ash}"
MOVED, REJECTED = "Moved one layer east", "Rejected: nothing moved"
WORN, THINNER, SKIPPED = "Footstep: CONVERTED", "Footstep: REMOVED", "Footstep: SKIPPED"
# A flat world's surface is grass at Y=-61, so Y=-60 is the first free block.
Y = -60
AREA = 32
ERODIBLE = "#layeredslopedynamicpaths:erodible"
WALL_LAYERS = "dynamicterrain:layered_dirt_side[support=west,layers=3]"


def layers(material, count):
    return f"secondmod:layered_{material}[layers={count},anchor=floor]"


class Ground:
    """Places blocks in free cells of a server's world and remembers what each cell must hold."""

    def __init__(self):
        self.expected = {}
        self.used = 0

    def cells(self, count=2):
        """A free row of cells from west to east, with air around it."""
        width = 5
        per_row = (AREA - 2) // width
        x, z = 2 + self.used % per_row * width, 1 + self.used // per_row * 2
        self.used += 1
        if z >= AREA or count >= width:
            raise RuntimeError("no room left in the test area")
        return [f"{x + step} {Y} {z}" for step in range(count)]

    def place(self, server, cell, state):
        server.run(f"setblock {cell} {state}", r"Changed the block")
        self.expected[cell] = state

    def act(self, server, command, answer):
        """Runs a test command, which must give this answer."""
        got = server.run(command, r"(Moved one layer \w+|Rejected: nothing moved|Footstep: \w+)").group(1)
        if got != answer:
            raise RuntimeError(f"{command}: expected '{answer}', got '{got}'")

    def check(self, server):
        for cell, state in self.expected.items():
            if not server.test(f"if block {cell} {state}"):
                raise RuntimeError(f"{cell} must hold {state}")

    def grade(self, server, block, source=None, destination="minecraft:air"):
        """One grading move from `block` into air. Without `source` nothing may move."""
        cell, beside = self.cells()
        self.place(server, cell, block)
        self.grade_placed(server, cell, beside, source, destination)

    def grade_placed(self, server, cell, beside, source=None, destination="minecraft:air"):
        self.act(server, f"dtsmooth {cell} east", MOVED if source else REJECTED)
        if source:
            self.expected[cell] = source
        self.expected[beside] = destination

    def step(self, server, block, answer, after=None):
        """One footstep on `block`, which stays as it is without `after`."""
        cell, _ = self.cells()
        self.place(server, cell, block)
        self.step_placed(server, cell, answer, after)

    def step_placed(self, server, cell, answer, after=None):
        self.act(server, f"dtfootstep {cell}", answer)
        if after:
            self.expected[cell] = after


def check_mod_data(server, ground):
    """What the second mod's own files and code say."""
    ground.grade(server, "secondmod:ash_block", layers("ash", 15), layers("ash", 1))
    ground.grade(server, "secondmod:dust_block", layers("dust", 14), layers("dust", 1))
    ground.grade(server, "secondmod:clinker_block", layers("clinker", 15), layers("clinker", 1))
    ground.grade(server, "secondmod:cinder_block", layers("ash", 15), layers("ash", 1))
    ground.step(server, "secondmod:ash_block", WORN, layers("ash", 15))
    ground.step(server, "secondmod:dust_block", SKIPPED)
    ground.step(server, "secondmod:clinker_block", SKIPPED)
    ground.step(server, "secondmod:cinder_block", SKIPPED)
    # Layers already placed are ground to both features, with or without a tag for their full block.
    ground.step(server, layers("slag", 9), THINNER, layers("slag", 8))
    ground.grade(server, layers("slag", 9), layers("slag", 8), layers("slag", 1))
    ground.check(server)


def check_wall_layers(server, ground):
    """Layers on a wall are a block of their own: not worn, not graded, and nothing is graded into them."""
    wall, coat, beside = ground.cells(3)
    ground.place(server, wall, "minecraft:stone")
    ground.place(server, coat, WALL_LAYERS)
    ground.place(server, beside, "minecraft:dirt")
    ground.act(server, f"dtfootstep {coat}", SKIPPED)
    ground.act(server, f"dtsmooth {coat} up", REJECTED)
    ground.act(server, f"dtsmooth {beside} west", REJECTED)
    ground.check(server)


def write_pack(path):
    """A data pack that lets footsteps wear slag, and gives a vanilla block slag's layers."""
    files = {
        "pack.mcmeta": {"pack": {"pack_format": 48, "description": "More ground"}},
        "data/layeredslopedynamicpaths/tags/block/erodible.json":
            {"values": ["secondmod:slag_block", "minecraft:calcite"]},
        "data/layeredslopes/data_maps/block/layered_form.json":
            {"values": {"minecraft:calcite": "secondmod:layered_slag"}},
    }
    for name, content in files.items():
        file = Path(path) / name
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(content))


def reload(server, tagged_cell, timeout=120):
    """/reload answers before it is done, so wait until the block at `tagged_cell` has its new tag."""
    server.send("reload")
    deadline = time.monotonic() + timeout
    while not server.test(f"if block {tagged_cell} {ERODIBLE}"):
        if time.monotonic() > deadline:
            raise RuntimeError("the data pack's tag never arrived")
        time.sleep(1)


def check_pack(server, ground, add_pack):
    """The very same blocks before and after a data pack allows them."""
    placed = []
    for block in ("secondmod:slag_block", "minecraft:calcite"):
        graded, stepped = ground.cells(), ground.cells()
        ground.place(server, graded[0], block)
        ground.place(server, stepped[0], block)
        ground.grade_placed(server, *graded)
        ground.step_placed(server, stepped[0], SKIPPED)
        placed.append((graded, stepped))
    ground.check(server)
    add_pack()
    reload(server, placed[0][0][0])
    ground.check(server)
    for graded, stepped in placed:
        ground.grade_placed(server, *graded, layers("slag", 15), layers("slag", 1))
        ground.step_placed(server, stepped[0], WORN, layers("slag", 15))
    ground.check(server)


def check_after_restart(server, ground):
    ground.check(server)
    check_mod_data(server, ground)
    for block in ("secondmod:slag_block", "minecraft:calcite"):
        ground.grade(server, block, layers("slag", 15), layers("slag", 1))
        ground.step(server, block, WORN, layers("slag", 15))
    ground.check(server)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mod")
    parser.add_argument("--qa-fixture", required=True)
    parser.add_argument("--second-mod", required=True)
    parser.add_argument("--layered-blocks", required=True)
    parser.add_argument("--wall-layers", action="store_true", help="this Layered Blocks has layers on walls")
    args = parser.parse_args()

    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as directory:
        root = Path(directory)
        neoforge.install(root, neoforge.neo_version(Path(__file__).resolve().parent.parent),
                         {"level-type": "minecraft\\:flat", "online-mode": "false", "spawn-protection": "0",
                          "spawn-monsters": "false", "spawn-animals": "false"})
        neoforge.set_mods(root, args.mod, args.layered_blocks, args.qa_fixture, args.second_mod)

        ground = Ground()
        with neoforge.Server(root) as server:
            if not any(BEFORE_A_WORLD in line for line in server.log):
                raise RuntimeError(f"Expected in the log: {BEFORE_A_WORLD}")
            server.run(f"forceload add 0 0 {AREA - 1} {AREA - 1}", r"[Mm]arked")
            server.run("gamerule randomTickSpeed 0", r"randomTickSpeed")
            check_mod_data(server, ground)
            print("Verified: each block does what its own mod's data and code say", flush=True)
            if args.wall_layers:
                check_wall_layers(server, ground)
                print("Verified: layers on walls are left alone", flush=True)
            check_pack(server, ground, lambda: write_pack(root / "world" / "datapacks" / "more_ground"))
            print("Verified: a data pack adds ground with /reload", flush=True)
        with neoforge.Server(root) as server:
            check_after_restart(server, ground)
        print(f"Verified: all {len(ground.expected)} cells are right after a restart", flush=True)


if __name__ == "__main__":
    main()
