# Nexus Mods release checklist

The page itself is made and changed by hand, on Nexus's website, by the account's owner. New versions can be
sent by `.github/workflows/nexus-publish.yml`, which uses Nexus's official [upload API][nexus-api]. It is off
(`nexus_publishing=disabled`) until the steps in [publishing-setup.md](publishing-setup.md) are done. Until
then, and whenever it isn't used, follow this list.

Rules last read on December 23, 2026. Read the two linked pages again before the first upload, because new
AI rules apply in full from January 2, 2027.

## Before the first page

- [ ] The release exists on GitHub and is the one to list.
- [ ] Layered Blocks 0.11.0 or newer is on Nexus, as this mod needs: [mod 1624](https://www.nexusmods.com/minecraft/mods/1624) had 0.8.0 when last checked.
- [ ] It is 0.6.0 or newer, so the `/dtsmooth` test command isn't in it. See
      `docs/curseforge-publishing.md`.
- [ ] The account's owner has read Nexus's terms and [file submission guidelines][rules].
- [ ] Every claim in the description is true of this version. Nexus prohibits misleading descriptions.

## Get the exact file

- [ ] Download `layeredslopegrading-<version>.jar` from the GitHub release. Don't rebuild it.
- [ ] Check its sha256 against the one GitHub shows beside the file. For 0.6.0 it is
      `fd59d5a740e6fb540278af21c15c0945d3ea0a41f88a383cce8c826ad836f354`.
- [ ] If the upload form takes a `.jar`, upload that file as it is. If it wants an archive, put only the
      untouched jar in a `.zip`. Nexus recommends zip or 7z over rar, and refuses password-protected files.
      Nexus also refuses "additional archives inside the mod structure". If it quarantines the zip because of
      the jar, ask its support; don't repack the jar.

## Fill in the page

Paste the fields, requirements, summary and description from [nexus-listing.md](nexus-listing.md), which follows
the points below.

- [ ] Game: Minecraft. Name: Layered Block Vanilla Immersion. Version: the same as on GitHub.
- [ ] Near the top, say "Minecraft 1.21.1, NeoForge 21.1.250 or newer", and to install it on the server and every client.
- [ ] Required mods: Layered Blocks 0.11.0 or newer, as a Nexus requirement: mod 1624. Don't upload its
      jar here.
- [ ] Near the top, say that both features change terrain and are on by default: pickaxes and shovels move layers,
      and walking wears the ground into paths. Name the two switches in `layeredblockvanillaimmersion-server.toml`.
- [ ] Say that this one jar replaces Layered Slope Grading and Layered Slopes Dynamic Paths, and that the old
      Dynamic Paths jar has to be removed or the game won't start.
- [ ] Changelog: the GitHub release notes. License: MIT. Link the GitHub repository as the source.
- [ ] A full GitHub release goes under Main files. For a GitHub prerelease, put "alpha" or "beta" in the
      file's name and description, and don't replace the current main file with it.
- [ ] Permissions: Nexus's new "AI Training/Tool Usage" and "Forks/Parallel Versions" choices start at
      "Ask Me". Choose them on purpose and keep them consistent with the MIT license.
- [ ] Pictures are real screenshots of this version.

## Tag the AI use

Nexus requires disclosure and allows AI-made mods when the tag is right. Its [AI policy][ai] has three tags.

- [ ] **AI-Generated Content: yes.** Nexus uses it where "AI produced the majority of the code", which is
      the case for this mod.
- [ ] **AI Media: yes** if the page text or any picture was made with AI. Nexus counts "AI promotional art,
      thumbnails, videos, mod page descriptions". This repository's README was
      written with AI.
- [ ] **AI Assisted: no.** That tag is for "Developer-led code, content, or mod assets, with limited AI
      involvement" and asks for evidence of it.
- [ ] Say it in the description too, for example: "Most of this mod's code and this page's text were written
      with AI coding tools, directed and tested by the author." Change it if it isn't accurate.

## Publish and check

- [ ] The account's owner reads the whole page, then publishes it.
- [ ] After the virus scan, download the file from the page and compare the jar's sha256 again.
- [ ] Install that download and Layered Blocks on a clean NeoForge 1.21.1 server and client, and start both.
- [ ] In a pull request, add the page's link to the README, its number to `nexus_mod_id` and the file's API File
      ID (Files tab, "Advanced") to `nexus_file_id` in `distribution.properties`.

## Each later release

The workflow sends the zip, name, description, category, changelog and required mods. It never archives the
previous file. By hand:

- [ ] Update the version, file and SHA-256 in [nexus-listing.md](nexus-listing.md).
- [ ] Repeat "Get the exact file" and "Publish and check".
- [ ] Upload the new version, move the previous main file to old files, and add the changelog.
- [ ] Check that the tags and requirements are still right.

[nexus-api]: https://www.nexusmods.com/news/15454
[rules]: https://help.nexusmods.com/article/28-file-submission-guidelines
[ai]: https://help.nexusmods.com/article/180-ai-policy-changes-2026
