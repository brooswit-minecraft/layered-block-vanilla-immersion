bump: minor

### Removed
- The `/dtsmooth <pos> <direction>` test command. It is now in a separate test
  mod that the build makes for QA and CI and that is never released. Pickaxe
  and shovel grading, Dynamic Paths, both switches and the `Smoothing` service
  other mods use are unchanged. The mod has no commands of its own.
