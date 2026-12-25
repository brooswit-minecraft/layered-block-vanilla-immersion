import re
import unittest

import check_second_mod as check

LISTED = {"ash": 16, "slag": 16, "dust": 15, "clinker": 16, "cinder": 16}


class FakeServer:
    """The two test commands and the few console commands the check uses, on a map of cells."""

    def __init__(self, wall_layers_wear=False, tags_matter=True, dust_layers=15, code_wins=True):
        self.world = {}
        self.erodible = {"secondmod:ash_block", "secondmod:dust_block"}
        self.gradeable = {"secondmod:clinker_block", "secondmod:cinder_block"}
        self.listed = {f"secondmod:{name}_block": (name, count) for name, count in LISTED.items()}
        self.listed["secondmod:dust_block"] = ("dust", dust_layers)
        if code_wins:
            self.listed["secondmod:cinder_block"] = ("ash", 16)
        self.wall_layers_wear, self.tags_matter = wall_layers_wear, tags_matter
        self.pack = False

    def send(self, command):
        assert command == "reload"
        if self.pack:
            self.erodible |= {"secondmod:slag_block", "minecraft:calcite"}
            self.listed["minecraft:calcite"] = ("slag", 16)

    def test(self, condition):
        cell, state = re.fullmatch(r"if block (\S+ \S+ \S+) (\S+)", condition).groups()
        held = self.world.get(cell, "minecraft:air")
        return held in self.erodible if state == check.ERODIBLE else held == state

    def run(self, command, pattern):
        name, x, y, z, *rest = command.split()
        cell = f"{x} {y} {z}"
        if name == "setblock":
            self.world[cell] = rest[0]
            return re.search(pattern, "Changed the block at")
        return re.search(pattern, self.smooth(cell, int(x), y, z) if name == "dtsmooth" else self.footstep(cell))

    def material(self, cell, tags):
        """What the cell's block is made of, and its layers, if a feature with these tags may change it."""
        state = self.world.get(cell, "minecraft:air")
        placed = re.fullmatch(r"secondmod:layered_(\w+)\[layers=(\d+),anchor=floor]", state)
        if placed:
            return placed.group(1), int(placed.group(2)), True
        if state in self.listed and (state in tags or not self.tags_matter):
            return *self.listed[state], False
        return None

    def smooth(self, cell, x, y, z):
        found = self.material(cell, self.erodible | self.gradeable)
        if not found:
            return check.REJECTED
        self.world[cell] = check.layers(found[0], found[1] - 1)
        self.world[f"{x + 1} {y} {z}"] = check.layers(found[0], 1)
        return check.MOVED

    def footstep(self, cell):
        if self.wall_layers_wear and self.world[cell] == check.WALL_LAYERS:
            return check.THINNER
        found = self.material(cell, self.erodible)
        if not found or not found[2] and found[1] != 16:
            return check.SKIPPED
        self.world[cell] = check.layers(found[0], found[1] - 1)
        return check.THINNER if found[2] else check.WORN


def run_all(server):
    ground = check.Ground()
    check.check_mod_data(server, ground)
    check.check_wall_layers(server, ground)
    check.check_pack(server, ground, lambda: setattr(server, "pack", True))
    check.check_after_restart(server, ground)
    return ground


class SecondModTest(unittest.TestCase):
    def test_accepts_the_rules(self):
        self.assertGreater(len(run_all(FakeServer()).expected), 40)

    def test_wall_layers_must_stay(self):
        with self.assertRaisesRegex(RuntimeError, "expected 'Footstep: SKIPPED', got 'Footstep: REMOVED'"):
            run_all(FakeServer(wall_layers_wear=True))

    def test_an_untagged_block_must_stay(self):
        with self.assertRaisesRegex(RuntimeError, "expected 'Footstep: SKIPPED'"):
            run_all(FakeServer(tags_matter=False))

    def test_fifteen_layers_count(self):
        with self.assertRaisesRegex(RuntimeError, "SKIPPED|must hold"):
            run_all(FakeServer(dust_layers=16))

    def test_code_must_win(self):
        with self.assertRaisesRegex(RuntimeError, "must hold secondmod:layered_ash"):
            run_all(FakeServer(code_wins=False))

    def test_a_lost_block_is_noticed_after_a_restart(self):
        server, ground = FakeServer(), check.Ground()
        check.check_mod_data(server, ground)
        del server.world[next(iter(ground.expected))]
        with self.assertRaisesRegex(RuntimeError, "must hold"):
            check.check_after_restart(server, ground)


if __name__ == "__main__":
    unittest.main()
