# layered-slopes-dynamic-paths

Layered Slopes Dynamic Paths — mob and player footfall/landing erosion of
layered and layerable blocks, extracted from Dynamic Terrain, for NeoForge
1.21.1. Repository renamed from `layered-slope-dynamic-paths` for naming
consistency with the other Layered Slopes compatibility mods (MINECRAFT-556);
the shipped mod ID, package, registry and config namespaces are deliberately
unchanged — see Compatibility note below.

NeoForge 1.21.1, Java 21. Mod ID: `layeredslopedynamicpaths` (unchanged; see
Compatibility note). MIT licensed.

Depends on [Layered Blocks](https://github.com/brooswit-minecraft/layered-blocks) (formerly
Layered Slopes; blocks only; no Dynamic Terrain, Dynamic Vehicles or DIV dependency).

## Compatibility note

This repository and its GitHub display name changed; the shipped mod ID
(`layeredslopedynamicpaths`), Java package, config keys, registry/resource/
data namespaces, migration checks and networking IDs did not. Existing
worlds and modpacks keep recognizing this mod exactly as before — do not
install this alongside any build still published under the old repository
as a separate mod; they are the same mod.

## What it does

Every tick, living entities near a player are checked for two independent erosion sources:

- **Walking**: an on-ground entity moving faster than `walkMinSpeed` (0.5 m/s by default) reports its
  mass x ground speed as a bounded, monotonic chance of removing one layer from the block under
  its feet (`entity.getOnPos()`, so partial-height layered contact resolves correctly).
- **Landing**: an entity's PRE-contact fall speed (sampled every tick before movement resolves,
  never the already-zeroed post-landing velocity) is captured the instant it next touches ground,
  and reports mass x impact speed as its own independently-tuned bounded, monotonic chance.

Both sources call the same `LayerErosion.erode`: a full "layerable" block (dirt, stone, grass,
...; see `PathMaterials`) converts to its registered Layered Blocks variant one layer down; an
already-layered block loses exactly one layer, or vanishes to air at its last layer. A successful
erosion of grass always settles it to plain (layered) dirt -- footfall disturbs, it never
preserves a grass top.

Erosion never redistributes material to a neighbouring block (unlike Dynamic Terrain's own
erosion, which this mod does not depend on): a removed layer simply disappears. Server-authoritative,
deterministic-testable via an injected `RandomSource`, and bounded to a per-player radius scan
with explicit de-duplication so an entity visible to more than one nearby player is only
considered once per tick.

Config (`erosionEnabled`, `walkErosion`, `landingErosion`) defaults erosion off, matching Dynamic
Terrain's own terrain-altering defaults, so existing worlds are unaffected until explicitly opted in.

Each probability model's rate/reference/cap is a separate, independently tunable server-config
value -- retuning one model never affects the other:
- Walking (`WalkMath`): `walkBaseChance`, `walkReferenceMassKg`, `walkReferenceSpeed`,
  `walkMinSpeed`, `walkMaxChance`.
- Landing (`LandingMath`): `landingBaseChance`, `landingReferenceMassKg`,
  `landingReferenceImpactSpeed`, `landingMinImpactSpeed`, `landingMaxChance`.

## Migration from Dynamic Terrain

Dynamic Terrain's own entity-movement erosion (`EntityErosion`/`EntityMath`, and the
`entityErosion` config key) is removed by the paired Dynamic Terrain change
([legacy-dynamic-terrain#45](https://github.com/brooswit-minecraft/legacy-dynamic-terrain/pull/45)): Dynamic
Terrain itself no longer runs any footfall erosion once upgraded past that change, so installing
this mod alongside an upgraded Dynamic Terrain does **not** double-erode -- there is nothing left
on Dynamic Terrain's side to duplicate this mod's effect.

An existing world's `entityErosion` preference has no automatic config migration -- the key is
simply removed from Dynamic Terrain, with no code in this mod reading or carrying forward its
value. (This is unlike the MINECRAFT-500 Layered Block Generation (formerly Smooth Slopes) split, which *does* auto-migrate its
`worldgenSmoothing` key from Dynamic Terrain's legacy config on first write -- see smooth-slopes'
own README/`MigrationPolicy`/`LegacyConfigMigration`. That precedent does not apply here: a single
boolean doesn't map onto this mod's two independently-tunable `walkErosion`/`landingErosion` keys,
so this split is a manual, documented migration instead.) If `entityErosion` was explicitly set to
`false`, carry that preference forward by
setting this mod's own `walkErosion` and `landingErosion` to `false` (or leave `erosionEnabled`
at its default `false`, which already disables both). If `entityErosion` was left at its default
`true`, this mod's own defaults (`erosionEnabled`/`walkErosion`/`landingErosion`) already match
Dynamic Terrain's prior terrain-altering-system convention of defaulting off until explicitly
opted in server-side.

Installing this mod alone (no Dynamic Terrain at all) requires only Layered Blocks and behaves
identically to the extracted behavior, upgraded or not.

## Building

Requires a JDK 21 with `javac` on `JAVA_HOME`.

```sh
./gradlew build
```

Run the GameTest suite (boots a real NeoForge server with this mod and Layered Blocks installed):

```sh
./gradlew runGameTestServer
```

## Releasing

Every PR that touches `src/` must add exactly one fragment under
`changelog.d/` (see `changelog.d/README.md`). Pushing to `main` with new
fragments tags a GitHub release automatically; nothing is committed back by
hand.
