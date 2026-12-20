bump: minor

### Added
- Layered Block Vanilla Immersion: this jar now also contains Dynamic Paths (formerly the separate
  Layered Slopes Dynamic Paths mod), as a second mod entry with its unchanged mod id
  `layeredslopedynamicpaths`. One install gives both Grading and Dynamic Paths.
- New per-world switches file `layeredblockvanillaimmersion-server.toml` with `grading` and
  `dynamicPaths`, both `true` by default, to turn either feature off on its own.

### Changed
- Display name is now "Layered Block Vanilla Immersion" (Dynamic Paths shows as "Layered Block
  Vanilla Immersion: Dynamic Paths"). Mod ids, Java packages, the `Smoothing` API, config file
  names and keys, and the jar file name `layeredslopegrading-<version>.jar` are unchanged.
- Dynamic Paths' `erosionEnabled` now defaults to `true`, for worlds that don't have
  `layeredslopedynamicpaths-server.toml` yet. A value already in that file is kept, including the
  `false` the standalone mod wrote by default.
- Dynamic Paths now requires Layered Blocks 0.3.0 or newer (Grading already did).
- Remove the old `layeredslopedynamicpaths-*.jar` (and any older `layeredslopegrading-*.jar`)
  when installing this: NeoForge refuses to start with both, so hooks never run twice. See
  `docs/upgrade-from-grading-and-dynamic-paths.md`.
- Includes the Layered Blocks branding pass from the Dynamic Paths repo: docs and developer
  comments call the core mod Layered Blocks (formerly Layered Slopes); no behavior change.
