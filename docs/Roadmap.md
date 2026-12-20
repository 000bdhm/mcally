---
tags:
  - mcally
  - roadmap
---

# Roadmap

## Done

- Shared metadata and shared source layout
- Fabric 26.4.1 target, builds and produces a loadable `fabric.mod.json` jar
- Fabric 1.21.11 target (Java 21, Mojang mappings, Mod Menu 17.0.1), builds the same client feature
- NeoForge 26.4.1 target, builds and produces `META-INF/neoforge.mods.toml`
- Forge 26.4.1 target, builds and produces `META-INF/mods.toml`
- Obsidian vault configured as the `mcally` vault in opencode
- Towny relation feature (confirmed scope): automatic fetch via Towny commands on join and periodic refresh
- Shared `dev.mcally.relation` code: relation store, Towny chat parser and command queue, properties config, JUnit tests
- Fabric 26.4.1 client implementation: command scheduler, chat capture, nametag extra-line mixin, config file
- Mod Menu 22.0.0-rc.2 settings screen for the same config options (optional at runtime)
- `mcally` logger output for config, join, sync, sent commands and parsed answers
- Command replies hidden from chat via Fabric `ClientReceiveMessageEvents.ALLOW_GAME`; chat shows only `synced (<players> players)`
- Reactive sync: error replies fail after a 300 ms grace window (so an unrelated system line does not poison the active query), extra error lines are hidden, paginated replies follow the next-page click command (20-page cap, loop guard), failed per-town online lookups fall back to `/town reslist <town>`
- Language-agnostic parsing: list lines are classified by the active query and any unexpected reply fails the query, so localized Towny (verified against Turkish output: `Sakinler`, `Müttefikler`, `Kasabada Çevrimiçi`, `Böyle bir komut yok.`) works without label tables
- Server detection: sync starts only when the server's command tree exposes `/town` or `/towny`; login, auth, and lobby servers get no Towny commands, and the tree is re-checked every 5s to catch a proxy switch to a Towny server
- `syncLogs` toggle in the config file and both Mod Menu screens (off by default = fully silent in chat and logger; on = debug logs plus chat progress/summary lines)
- Both Mod Menu settings screens expose: auto-sync/manual mode, fetch delay, refresh interval in minutes, command gap, marker height, and per-relation (TOWN/NATION/ALLY/ENEMY) on/off, custom label text, and hex color; ALLY wins over all other relations
- "Check now" button in both Mod Menu screens: saves the current values and starts one sync immediately, even with auto-fetch off
- Chat progress: `checking Towny...` / `checking Towny (manual)...` on start, one `checked <stage>: <count>` line per finished top-level query (including `unavailable` for failed ones), `synced (<players> players)` at the end; per-town lookups stay silent (all shown only while `syncLogs` is on)
- Shared test suite (32 JUnit tests) covering parser flow, errors/fallbacks, pagination caps, localized Towny output, progress aggregation, formatting codes, relation store priority, config load/save/validate

## Not started

- NeoForge and Forge ports of the client feature (NeoForge can use `RenderNameTagEvent`, Forge needs its own event/render hook)
- More Minecraft version targets and older-version NeoForge/Forge targets (see [[Targets]])
- Optional Quilt-specific target (if Fabric jar is not enough)
- Launch-testing `runClient` on each loader (Fabric mixin and marker positioning are compile-verified only)
- CI workflow and releases

## Open questions

- Which older Minecraft versions matter most (1.20.1, 1.21.1, 1.21.11)?
- `/nation online` has no roster fallback on Towny core (there is no `/nation reslist`); decide whether to derive it from the nation status screen.
