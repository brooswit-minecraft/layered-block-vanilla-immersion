bump: minor

### Changed
- Read what each block becomes from Layered Blocks' shared list instead of two lists of its own. The grading tools and footsteps still work on the same blocks, and make the same layers, as before. This needs Layered Blocks 0.11.0 or newer.

### Added
- Let another mod or a data pack have its own ground worn down or graded: list the block's layers in Layered Blocks' shared list, and the block itself in the tag `layeredslopedynamicpaths:erodible` (footsteps and grading tools) or `layeredslopegrading:gradeable` (grading tools only).

### For other mods
- `LayeredMaterials.layeredFor` now knows the built-in blocks once a world's data is loaded, not already during setup. Ask it when you need the answer instead of keeping one from setup. Pairs registered from code are known at once, as before.
