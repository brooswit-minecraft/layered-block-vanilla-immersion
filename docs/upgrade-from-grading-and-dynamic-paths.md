# Upgrading to Layered Block Vanilla Immersion

Layered Block Vanilla Immersion replaces two separate mods with one jar:

| Before | After |
|---|---|
| Layered Slope Grading, `layeredslopegrading-<v>.jar` (mod id `layeredslopegrading`, last standalone release 0.4.0) | Layered Block Vanilla Immersion, `layeredslopegrading-<v>.jar` (one jar, two mod entries: `layeredslopegrading` and `layeredslopedynamicpaths`) |
| Layered Slopes Dynamic Paths, `layeredslopedynamicpaths-<v>.jar` (mod id `layeredslopedynamicpaths`, last standalone release 0.2.2) | |

Both features are on by default and can be switched off separately. Your existing config
files are not rewritten.

## Steps for pack makers and server operators

1. Back up the world.
2. Remove **both** old jars from `mods/`, on the server and on every client:
   - `layeredslopegrading-0.4.0.jar` (or any earlier `layeredslopegrading-*.jar` from the
     layered-slope-grading releases before Layered Block Vanilla Immersion)
   - `layeredslopedynamicpaths-*.jar`
3. Add the Layered Block Vanilla Immersion jar (`layeredslopegrading-<new version>.jar`). Its
   version is above both old mods' last releases.
4. Keep Layered Blocks (mod id `layeredslopes`) at 0.3.0 or newer. Grading already required
   0.3.0; standalone Dynamic Paths accepted 0.2.0, so a pack that only had Dynamic Paths may need
   to update Layered Blocks too.
5. Start the server once. Per world, in `<world>/serverconfig/`:
   - `layeredslopedynamicpaths-server.toml` is kept exactly as it was (same name, keys and
     values).
   - `layeredblockvanillaimmersion-server.toml` is created with `grading = true` and
     `dynamicPaths = true`.
   - Files in the pack's `defaultconfigs/` folder are used for new worlds as before, including a
     `defaultconfigs/layeredblockvanillaimmersion-server.toml` if you ship one.
6. Check what each world will do using the table below, and change a switch if needed.

## The switches

`layeredblockvanillaimmersion-server.toml`:

| Key | Default | When `false` |
|---|---|---|
| `grading` | `true` | Right-clicking with a pickaxe or shovel behaves as in vanilla (shovels make paths again). The `Smoothing` service that other mods use, and the op-only `/dtsmooth` debug command, keep working. |
| `dynamicPaths` | `true` | No footfall or landing erosion, whatever `layeredslopedynamicpaths-server.toml` says. |

Dynamic Paths runs only while `dynamicPaths = true` **and** `erosionEnabled = true` in
`layeredslopedynamicpaths-server.toml`. Its `walkErosion`, `landingErosion` and `walk.*` /
`landing.*` tuning keys work exactly as before.

`erosionEnabled` now defaults to `true`, but NeoForge applies a default only to a key that is
missing from the file. So:

| Starting point for a world | Grading after upgrade | Dynamic Paths after upgrade |
|---|---|---|
| New world | On | On |
| Had Grading only (no `layeredslopedynamicpaths-server.toml`) | On, as before | **On** (new). Set `dynamicPaths = false` if you don't want it. |
| Had Dynamic Paths with `erosionEnabled = false` (the old default, written into the file on first start) | **On** (new). Set `grading = false` if you don't want it. | Off, as before. Set `erosionEnabled = true` to turn it on. |
| Had Dynamic Paths with `erosionEnabled = true` | On (new if Grading wasn't installed) | On, as before |

An old `erosionEnabled = false` is kept even though the new default is `true`: the mod can't
tell a value you chose from one the old mod wrote by default, so it never overrides what is in
the file.

## If an old jar is left in `mods/`

The server (or client) refuses to start. NeoForge finds the same mod id in two files and stops
at load with a duplicate-mod error naming `layeredslopegrading` or `layeredslopedynamicpaths` and
both file names, in a form like:

```
Mod layeredslopegrading is present in multiple files: layeredslopegrading-0.4.0.jar, layeredslopegrading-<new version>.jar
```

(older NeoForge loader versions word it as `Found duplicate mods:` followed by
`Mod ID: 'layeredslopegrading' from mod files: ...`; the CI check
`scripts/check_duplicate_mod_refusal.py` accepts either). Remove the old jar and start again.
Because loading stops before any mod runs, the old and new copies' hooks can never both be
active: no doubled grading clicks, no footfall eroding twice.

## What players see

The mod list shows two entries from one file: "Layered Block Vanilla Immersion" and "Layered
Block Vanilla Immersion: Dynamic Paths". Blocks, items and saved worlds are unaffected: neither
mod adds blocks or items of its own, and no world data is migrated.

## Going back

Put the two old jars back and remove the new one. The old Dynamic Paths jar reads
`layeredslopedynamicpaths-server.toml` as before (note that `erosionEnabled` keeps whatever value
the file holds, which may now be `true` for a world first started with the new jar). The old jars
ignore `layeredblockvanillaimmersion-server.toml`.

## For mods that depend on Grading or Dynamic Paths

Nothing has to change now. Both mod ids, the Java packages
`io.github.brooswitminecraft.layeredslopegrading` and
`io.github.brooswitminecraft.layeredslopedynamicpaths`, the `Smoothing` /
`SmoothingAuthorizationEvent` / `LayeredMaterials` API and the jar file name are unchanged, and
`[[dependencies]]` ranges with an open upper bound (such as `[0.2.0,)`) are still satisfied. Pins
to an old release keep downloading that old release. When this repository is renamed, the old
release URLs keep working through GitHub's redirect; update them to the new slug when you next
bump the pin.
