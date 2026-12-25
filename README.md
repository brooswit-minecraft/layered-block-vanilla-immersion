# Layered Block Vanilla Immersion

Layered Block Vanilla Immersion for NeoForge 1.21.1, built on the
[Layered Blocks](https://github.com/brooswit-minecraft/layered-blocks) (formerly
Layered Slopes) block family. It combines two mods that used to ship as separate
jars, **Layered Slope Grading** and **Layered Slopes Dynamic Paths**, into one
install with two features, both on by default and each switchable on its own:

- **Grading** (formerly Layered Slope Grading): right-click terrain with a pickaxe
  to pull one layer toward you, or with a shovel to push one layer away.
- **Dynamic Paths** (formerly Layered Slopes Dynamic Paths): walking and landing
  players and mobs slowly wear the ground under them into paths.

NeoForge 1.21.1, Java 21. MIT licensed. Requires Layered Blocks.

| | |
|---|---|
| Jar | `layeredslopegrading-<version>.jar` (file name unchanged, so existing download links and pins keep working) |
| Mod ids (both in the one jar) | `layeredslopegrading` (primary entry, "Layered Block Vanilla Immersion") and `layeredslopedynamicpaths` ("Layered Block Vanilla Immersion: Dynamic Paths") |
| Config files (all SERVER, in `config/`, overridable per world) | `layeredblockvanillaimmersion-server.toml` (new switches), `layeredslopedynamicpaths-server.toml` (unchanged) |

This repository was renamed from `layered-slope-grading` to `layered-block-vanilla-immersion`
(same repository, so old links and release downloads redirect); it hosts the combined mod because
other mods depend on its `Smoothing` service. Dynamic Paths was imported
with its full history (see `docs/history/`).

## Upgrading from Layered Slope Grading and/or Layered Slopes Dynamic Paths

Remove the old `layeredslopegrading-*.jar` and `layeredslopedynamicpaths-*.jar`
from `mods/` and add this one jar. Existing config files carry over untouched. If
the old Grading jar is left behind, NeoForge ignores it (this jar is newer); if the
old Dynamic Paths jar is left behind, NeoForge refuses to start. Full steps, what
each switch does, and the exact error:
[docs/upgrade-from-grading-and-dynamic-paths.md](docs/upgrade-from-grading-and-dynamic-paths.md).

## Configuration

`layeredblockvanillaimmersion-server.toml` (new, written with these defaults on first
start):

| Key | Default | Effect |
|---|---|---|
| `grading` | `true` | Pickaxe pull / shovel push grading. When `false`, pickaxes and shovels act as in vanilla. The `Smoothing` service other mods use keeps working either way. |
| `dynamicPaths` | `true` | Footfall and landing erosion. Runs only if `erosionEnabled` in `layeredslopedynamicpaths-server.toml` is also `true`. |

`layeredslopedynamicpaths-server.toml` keeps every key, range and file name of the
standalone Dynamic Paths mod (`erosionEnabled`, `walkErosion`, `landingErosion`,
and the `walk.*` / `landing.*` tuning values). The one change: `erosionEnabled` now
defaults to `true`, so a world that has never had this file starts with Dynamic
Paths on. A world that already has the file keeps the value in it, including the
`false` the standalone mod wrote by default.

## For mod developers

- Depending on either mod id keeps working: both entries are in this jar and
  carry the jar's version, which is above both mods' last standalone releases
  (Grading 0.4.0, Dynamic Paths 0.2.2).
- `io.github.brooswitminecraft.layeredslopegrading` (`Smoothing`,
  `SmoothingAuthorizationEvent`, `LayeredMaterials`, ...) and
  `io.github.brooswitminecraft.layeredslopedynamicpaths` keep their classes and
  method signatures. `Smoothing` is not affected by the `grading` switch.
- Known dependents: Layered Slopes Dynamic Immersive Vehicles (requires
  `layeredslopegrading`, calls `Smoothing.smooth`/`canSmooth`) and Legacy Dynamic
  Terrain (requires `layeredslopegrading`, calls `Smoothing` and
  `LayeredMaterials`). Nothing is known to require `layeredslopedynamicpaths`.

### Your mod's blocks

Which blocks these features change is data, so a mod or data pack adds its own ground with two entries:

1. **Its layers**, in Layered Blocks' shared list (`data/layeredslopes/data_maps/block/layered_form.json`, see
   [Layered Blocks' layer guide](https://github.com/brooswit-minecraft/layered-blocks/blob/main/docs/layer-api.md)).
2. **Permission to change it**, in a block tag: `layeredslopedynamicpaths:erodible` for ground that footsteps wear
   down (the grading tools then work on it too), or `layeredslopegrading:gradeable` for the grading tools only.

Being in the shared list isn't enough by itself: mossy cobblestone, bricks and slime have layers too, and footsteps
must not wear down what players built with full blocks of them.

The tags are about full blocks only. Layers that are already there count as ground whatever they are made of, so
footsteps and the grading tools work on floor and ceiling layers of any material, as they always did. Layers on
walls (Layered Blocks 0.13.0) are left alone.

For the grading tools, `LayeredMaterials.register` still works from code and wins over the data. A mod that calls
`LayeredMaterials.layeredFor` has to do so when it needs the answer, not once during setup: up to 0.7.0 the built-in
blocks were registered from code and known from setup on, and now they are known once a world's data is loaded, and
`/reload` can change them.

`src/secondMod` is a small mod that does all this. CI checks it on a real server, with a data pack, `/reload` and a
restart (`scripts/check_second_mod.py`).

## CurseForge and Nexus Mods

GitHub releases are the original; other sites only get the same jar. A workflow for each site can send a new
release there by itself. Both are off (`curseforge_publishing` and `nexus_publishing` in
`distribution.properties`) until the steps in [docs/publishing-setup.md](docs/publishing-setup.md) are done. More:
[CurseForge](docs/curseforge-publishing.md), [Nexus Mods by hand](docs/nexus-release-checklist.md),
[Nexus page text](docs/nexus-listing.md).
This mod has no page on either site yet.

# Grading (formerly Layered Slope Grading)

Manual layer grading. Extracted from
[Legacy Dynamic Terrain](https://github.com/brooswit-minecraft/legacy-dynamic-terrain)
(formerly Dynamic Terrain) (MINECRAFT-511), following the same pattern as
the earlier [Layered Blocks](https://github.com/brooswit-minecraft/layered-blocks)
(formerly Layered Slopes) (MINECRAFT-499) and
[Layered Block Generation](https://github.com/brooswit-minecraft/layered-block-generation)
(formerly Layered Slopes Smooth Terrain / Smooth Slopes) (MINECRAFT-500)
extractions.

## What Grading provides

- **`GradingTool`** — the player-facing feature: right-click a block with a
  pickaxe to pull one sixteenth of it toward you, or with a shovel to push one
  sixteenth of it away from you. Pickaxes have no vanilla right-click action
  on blocks, so nothing vanilla is displaced there. Shovels do (vanilla path
  conversion), so grading takes over any shovel click on a block it
  recognizes at all, even when the push itself can't proceed (unsupported or
  blocked destination) — a safe no-op instead of an unexpected
  flatten-to-path. Hoes are untouched and still till.
- **`Smoothing`** — the `smooth()`/`canSmooth()` orchestrator that actually
  moves one layer of material from a block into a neighbour. Takes a
  `disturb` flag: `false` for manual grading (grass
  keeps its grass top while graded), `true` for erosion (grass settles to
  dirt). This mod always calls it with `disturb=false`.
- **`SmoothRules`** — the pure, Minecraft-type-free decision for one
  `smooth()` step: whether a move is accepted and what each side becomes.
- **`Settling`** — the pure decision for whether a `smooth()` step settles
  grass as dirt, driven by the `disturb` flag above.
- **`LayeredMaterials`** — the vanilla-block ↔ layered-block mapping
  registry (`register`/`registerSlab`/`layeredFor`/`layeredForSlab`/
  `sameGroup`/`disturbsTo`/`disturbed`) that `Smoothing` depends on
  directly.
- **`Heading`** — a Minecraft-type-free horizontal heading used to pick
  which neighbour `GradingTool` grades into.

The mod has no commands of its own. The test command `/dtsmooth <pos>
<direction>` is in a separate test mod, `build/fixtures/layeredslopegrading-qa-fixture-<version>.jar`,
which the build makes for QA and CI and which is never released.

## Grading's dependency pairing

Depends on [Layered Blocks](https://github.com/brooswit-minecraft/layered-blocks)
(required; see `build.gradle`'s `downloadLayeredSlopes` task and
`neoforge.mods.toml`'s `layeredslopes` dependency block). Runs fully
standalone otherwise — **never** requires Dynamic Terrain, and resolves
every vanilla-block-to-layered-block mapping itself, from its own tag
`layeredslopegrading:gradeable` and Layered Blocks' shared list; `LayeredSlopeGradingMod`
owns the `LayeredMaterials.register`/`registerSlab`/`joinGroup`/`disturbsTo`
calls in its own static init (moved here from Dynamic Terrain,
MINECRAFT-511 Jira comments 52878/52881 — an earlier draft of this mod
left that registration in `DynamicTerrainMod`, which meant ordinary
block/slab grading silently had no mappings at all with Dynamic Terrain
absent). Dynamic Terrain instead depends on this mod (the same direction
it already depends on Layered Blocks), because its automatic erosion
system (`Erosion.java`) calls the exact same `Smoothing.smooth()`
mechanics this mod ships, just with `disturb=true` instead of this mod's
`disturb=false`; Dynamic Terrain's own copy of the registration block was
deleted rather than kept as a duplicate.

# Dynamic Paths (formerly Layered Slopes Dynamic Paths)

Mob and player footfall/landing erosion of layered and layerable blocks,
extracted from Dynamic Terrain (MINECRAFT-512). Its last standalone README is kept
at [docs/history/layered-slopes-dynamic-paths/README.md](docs/history/layered-slopes-dynamic-paths/README.md).

Every tick, living entities near a player are checked for two independent erosion
sources:

- **Walking**: an on-ground entity moving faster than `walkMinSpeed` (0.5 m/s by
  default) reports its mass x ground speed as a bounded, monotonic chance of
  removing one layer from the block under its feet.
- **Landing**: an entity's pre-contact fall speed is captured the instant it next
  touches ground, and reports mass x impact speed as its own, independently tuned
  chance.

Both sources call the same `LayerErosion.erode`: a full layerable block (dirt,
stone, grass, ...; see `PathMaterials`) converts to its Layered Blocks variant one
layer down; an already-layered block loses one layer, or vanishes at its last
layer. Eroded grass always settles to (layered) dirt. A removed layer simply
disappears; nothing is pushed to a neighbour. A contact erodes at most once per
tick, and claim/protection mods that cancel `BlockEvent.BreakEvent` can veto it.

Dynamic Terrain's own entity-movement erosion was removed by
[legacy-dynamic-terrain#45](https://github.com/brooswit-minecraft/legacy-dynamic-terrain/pull/45),
so installing this alongside an upgraded Dynamic Terrain does not double-erode.

# Test coverage — what's covered, what isn't

Headless unit tests (no game bootstrap): `HeadingTest`, `SmoothRulesTest`
and `SettlingTest` cover Grading's pure decision logic ported from Dynamic
Terrain unchanged; Dynamic Paths' `WalkMathTest`, `LandingMathTest`,
`LandingTrackerTest`, `FootfallMathTest`, `FootfallDedupTest` and
`MinecraftFiveFiveSixNamingTest` came over with its import;
`VanillaImmersionSwitchesTest` covers the four switch combinations and the
legacy `erosionEnabled` toggle.

Real runtime evidence: `StandaloneGradingGameTests` (`ci.yml`'s "Run
GameTests" step, `./gradlew runGameTestServer` against a real NeoForge
server with ONLY this mod and Layered Blocks installed — Dynamic Terrain
is never present in that run) proves the production seam this ticket's
correction was about: `layeredMaterialsResolvesVanillaDirtStandalone`
confirms `LayeredMaterials.layeredFor(DIRT)`/`layeredForSlab(STONE_SLAB)`
resolve with no Dynamic Terrain installed, and
`realVanillaDirtBlockGradesIntoNeighbourStandalone` grades a real plain
vanilla `DIRT` block through `Smoothing.smooth()` end to end and checks
the resulting layer counts.

`GradingToolInteractionGameTests` (MINECRAFT-557) exercises the actual
player-interaction seam: every test drives `ServerPlayer#gameMode`'s
`useItemOn`, the real production entry point that fires
`PlayerInteractEvent.RightClickBlock` on `NeoForge.EVENT_BUS` and falls
through to vanilla block/item interaction exactly as a real client's
click would — never `GradingTool`'s method called directly, and never
`GameTestHelper#useBlock`, which bypasses that event entirely. Covers the
retained pickaxe pull (regression), the new shovel push (cardinal and
slab cases), a blocked/unsupported push staying a safe no-op instead of
an unexpected flatten-to-path, a hoe's vanilla tilling being left alone,
and an off-hand shovel never grading (so a click can't double-move a
layer), plus a diagonal (dominant-Z) and an exactly-tied dx/dz approach
for both tools — proving the interaction seam itself applies `Heading`'s
dominant-axis/tie-break decision, not just that the pure helper does
(that's `HeadingTest`'s job, in isolation). Also covers a supported grass
source keeping its grass top (manual grading's `disturb=false`, at the
real seam rather than only `SettlingTest`'s pure decision), a creative
player's push succeeding with no durability lost, and a non-grading
target (a block `Smoothing` has no mapping for at all, distinct from the
hoe test's non-grading *tool*) left completely untouched. Also covers a
push denied by MINECRAFT-510's `SmoothingAuthorizationEvent` (`main`'s
generic Smoothing protection seam): `canSmooth()` alone would accept the
move, but a denying listener still leaves it a safe no-op, with no
mutation, durability charge, or vanilla path conversion -- regression
coverage for the exact return-value bug an earlier review caught in
`GradingTool`.

`DynamicPathsGameTests` (12, namespace `layeredslopedynamicpaths`) came over
with Dynamic Paths and run in the same GameTest server as Grading's; both
namespaces are enabled in `build.gradle`.

`VanillaImmersionGameTests` (7) cover the combined install: both mod entries
load from the one jar with one version, each entry registers its hooks exactly
once, every combination of `grading` / `dynamicPaths` / legacy `erosionEnabled`
drives the effective gates independently, grading off leaves pickaxe and shovel
clicks to vanilla, grading on with Dynamic Paths off still grades, `Smoothing`
(and `LayeredMaterials`) keep working with grading off, and the legacy config keys
are unchanged while the new switches default on.

`scripts/check_gametest_count.py` fails closed unless all 42 required tests
actually ran and passed (5 MINECRAFT-511/569 standalone + 14 MINECRAFT-557
interaction-seam + 4 MINECRAFT-510 authorization/staleness + 12 Dynamic Paths +
7 Vanilla Immersion).

The `legacy-jar-coinstall` CI job boots the GameTest server with each old
standalone release jar (Grading 0.4.0, Dynamic Paths 0.2.2, pinned by sha512)
added next to this mod, built at the version its release would get
(`scripts/check_legacy_jar_coinstall.py`):

- Grading 0.4.0: NeoForge keeps the newer combined jar for `layeredslopegrading`
  and drops the old file. The job requires the log to show the combined file
  (both entries, at the new version) selected, the old one never loaded, and all
  43 GameTests passing (including "hooks registered exactly once").
- Dynamic Paths 0.2.2: NeoForge refuses to start with
  `Mod layeredslopedynamicpaths is present in multiple files: ...`, with no
  server start and no GameTests.

It also checks that the combined version is newer than every release tag here,
so an old Grading jar can never be the one NeoForge keeps.

## Client-side evidence

GameTests only run server-side, so none of the above can observe the
client-prediction half of `GradingTool`'s `if (!level.isClientSide())`
guard. `AcceptanceClient`/`AcceptanceServer` (`src/clientAcceptance/`,
compiled only with `-PclientAcceptance`, ported from
[Layered Blocks](https://github.com/brooswit-minecraft/layered-blocks)'
own client-acceptance pattern) cover that: a real disposable server +
real disposable client join over LAN, and the client drives
`MultiPlayerGameMode#useItemOn` directly — the actual production method
a mouse click calls, which fires the same `PlayerInteractEvent` as its
server counterpart. It proves a grading-eligible shovel click is
cancelled with no local block mutation and no local durability loss
(the click packet is still sent to the server unconditionally,
confirmed by reading `MultiPlayerGameMode#useItemOn`'s
`startPrediction` call), and that the server's authoritative push still
lands and syncs back to the client afterward. See
`tools/client-smoke/acceptance.py` and the `client-acceptance` CI job
(Xvfb + software GL, same as Layered Blocks').
