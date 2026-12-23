# History of the projects merged into this repo

This repo builds **Layered Block Vanilla Immersion**, which combines two mods that
used to ship as separate jars:

- Layered Slope Grading (mod id `layeredslopegrading`) -- this repo's own history.
- Layered Slopes Dynamic Paths (mod id `layeredslopedynamicpaths`) -- imported with its
  full git history from `brooswit-minecraft/layered-slopes-dynamic-paths`. Its Java
  sources kept their original paths, so `git log --follow` works on them directly.

`layered-slopes-dynamic-paths/` keeps that project's last standalone README and its
already-released changelog fragments (v0.1.0 to v0.2.2) for reference. They are not
read by any build or release step. Its build scaffolding, CI and scripts were removed
after the import because this repo's own copies now build both mods; `git log` on this
directory shows them.

See `docs/upgrade-from-grading-and-dynamic-paths.md` for the upgrade steps.
