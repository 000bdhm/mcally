# Mcally

Multi-loader Minecraft mod workspace. The Fabric targets (26.4.1 and 1.21.11) have the first client feature (Towny relation markers above player nametags); NeoForge and Forge still have no-op entrypoints.

## Feature (Fabric, client-side)

On Towny servers, Mcally sends Towny status commands (rate-limited) on world join and every 40 minutes after a check completes, parses the replies, and draws one colored line above each player's nametag: `TOWN`, `NATION`, `ALLY`, or `ENEMY`. A player shows only one label: `ALLY` wins over `TOWN`, `ENEMY`, and `NATION`, so an allied player always says only `ALLY`. Neutral players and yourself get no extra line. Each label can be toggled, renamed, and recolored, and the line height can be adjusted in the settings screen. Disconnecting clears the stored relations.

Commands sent: `/town online`, `/town reslist`, `/nation online`, `/nation allylist`, `/nation enemylist`, `/town allylist`, `/town enemylist`, plus `/nation online <name>` for each allied/enemy nation and `/town online <name>` for each allied/enemy town. Replies of commands the mod runs are hidden from chat (normal chat and broadcasts stay visible). Chat progress lines (`checking Towny...`, `checked <stage>: <count>`, `synced (<players> players)`) are shown only when **Debug logs + chat lines** is on; when it is off (the default) the mod is fully silent in chat and writes nothing to the `mcally` logger.

Parsing is language-agnostic: the running query decides what a `<label> [N]: name, name` line means, so localized Towny labels (for example Turkish `Sakinler`, `Müttefikler`, `Kasabada Çevrimiçi`) work without translation tables.

The mod only syncs on Towny servers. It sends nothing unless the server's command tree exposes `/town` or `/towny`, so login, auth, and lobby servers receive no Towny commands; while the tree lacks them the mod just re-checks every 5 seconds, which picks up proxy switches to a Towny server. Press **Check now** on a non-Towny server (with chat lines on) and it says `Towny not found on this server`.

The sync is reactive: any reply that is not a list, title, zero-online line, or page footer (unknown/disabled command, no permission, not in a town/nation, no allies/enemies, in any language) is hidden and ends the current query after a short 300 ms grace window instead of waiting for the timeout; the grace window lets an unrelated system line pass without failing a query whose real reply follows, and follow-up error marker lines are hidden too. Paginated replies are followed by their next-page click command (or `<command> <next page>` when no click command is available), including localized `<<< current / total >>>` footers, capped at 20 pages and stopped if a footer points back at the same or an already-visited command. If `/town online <town>` fails for an allied/enemy town, the mod falls back to `/town reslist <town>` and treats those residents as allies/enemies.

Config file: `<minecraft config dir>/mcally.properties`, read on client start. With [Mod Menu](https://modrinth.com/mod/modmenu) installed, the same settings are editable from Mcally's config button in the Mod Menu list (saving reschedules the sync; turning auto-fetch off clears the markers). The screen's **Check now** button saves the current values and starts one sync immediately, even with auto-fetch off. Mod Menu is optional at runtime.

| Key | Default | Meaning |
| --- | --- | --- |
| `autoFetch` | `true` | Auto-sync on Towny servers; turn off for manual-only (Check now). |
| `syncLogs` | `false` | Debug logs (config, join, sync, commands, consumed answers) plus chat progress lines. Off by default, which makes the mod fully silent in chat. |
| `fetchDelaySeconds` | `3` | Delay after joining before the first sync. |
| `refreshSeconds` | `2400` | Repeat the sync this long after a check completes (40 minutes; `0` = once per join). Shown in the menu as minutes. |
| `commandGapMs` | `2000` | Minimum gap between sent commands (2 seconds). |
| `labelHeightPx` | `10` | Height of the extra nametag line above the vanilla nametag, in pixels (0–100). |
| `showTown`, `showNation`, `showAlly`, `showEnemy` | `true` | Toggle each marker type on/off. |
| `townLabel`, `nationLabel`, `allyLabel`, `enemyLabel` | `TOWN`, `NATION`, `ALLY`, `ENEMY` | Text shown for each marker type (blank falls back to the default). |
| `townColor`, `nationColor`, `allyColor`, `enemyColor` | `55FF55`, `55FFFF`, `6688FF`, `FF5555` | Marker text color as 6-digit hex RGB. |

Debug logging uses the `mcally` logger (search `mcally` in `logs/latest.log`): config loaded/updated, world join, sync start/finish with relation counts, every command sent, and every consumed Towny answer. Both the debug logs and the chat progress/summary lines are controlled by the **Debug logs + chat lines** (`syncLogs`) toggle; when it is off (default) the mod is fully silent in chat and the logger logs nothing. Command replies stay hidden either way.

Tests for the shared code (parser, relation store, config): `.\gradlew.bat test` from the repository root.

## Layout

```text
.
├── mod.properties              # shared mod id, name, version, license, authors, description
├── src/main/java               # loader-agnostic code shared by every target
├── src/test/java               # tests for the shared code (JUnit)
├── loaders/
│   ├── fabric/26.4.1/          # Fabric build for MC 26.4.1 / Java 25 (also the jar Quilt loads)
│   ├── fabric/1.21.11/         # Fabric build for MC 1.21.11 / Java 21 (also the jar Quilt loads)
│   ├── neoforge/26.4.1/        # NeoForge build
│   └── forge/26.4.1/           # Forge build
└── gradlew, gradlew.bat        # wrapper for the shared build
```

The shared Java sources are compiled into every loader jar through Gradle `srcDir`s, so they must not import loader or Minecraft classes. Loader-specific code stays inside its target. Both Fabric targets also compile `loaders/fabric/common/src/client/java`, so shared Fabric client code (client tick/sync glue, config screen, Mod Menu hook, render state and mixin) is edited once; only `McallyClientPlatform` and the version-specific renderer mixin differ per Fabric version.

## Targets

| Target | Minecraft | Loader | Java | Gradle | Build plugin |
| --- | --- | --- | --- | --- | --- |
| Fabric | 26.4.1 | Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1 | 25 | 9.9.4 | Fabric Loom 1.20.2 |
| Fabric | 1.21.11 | Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Mod Menu 17.0.1 (optional) | 21 | 9.9.4 | Fabric Loom 1.19.7 (`fabric-loom-remap`) |
| NeoForge | 26.4.1 | NeoForge 26.4.1.3-beta | 25 | 9.2.1 | ModDevGradle 2.0.150 |
| Forge | 26.4.1 | Forge 26.4.1-68.0.0 | 25 | 9.7.1 | ForgeGradle 7.0.42 |
| Quilt | 26.4.1 | Quilt Loader (loads the Fabric jar) | 25 | - | - |

Quilt loads Fabric mods, so there is no separate Quilt project. Quilt itself is not launch-tested here. The 1.21.11 Fabric target uses Mojang mappings because that version is still obfuscated; 26.4.1 needs none.

## About "all versions"

One jar cannot run on every Minecraft version or loader: loader metadata, Java version, mappings, and game APIs all change between versions. Every loader × Minecraft version combination needs its own target and build.

This workspace is the scaffold for that matrix. It currently enables 26.4.1 on every supported loader and 1.21.11 on Fabric; other loader/version combinations are added as sibling folders, for example `loaders/neoforge/1.21.11/`. Use the Gradle, Java, and plugin versions that the loader supported for that Minecraft version.

## Build

Requires JDK 25 for the shared/26.4.1 builds; the 1.21.11 Fabric target needs JDK 21 (Gradle toolchain auto-provisions it if missing). Gradle is bundled through the wrappers; no global Gradle install is needed.

Shared code only:

```powershell
.\gradlew.bat build
```

One loader target:

```powershell
cd loaders\fabric\26.4.1
.\gradlew.bat build
```

1.21.11 Fabric target (JDK 21):

```powershell
cd loaders\fabric\1.21.11
.\gradlew.bat build
```

Jars land in each target's `build/libs/`:

- `mcally-fabric-26.4.1-0.1.0.jar`
- `mcally-fabric-1.21.11-0.1.0.jar`
- `mcally-neoforge-26.4.1-0.1.0.jar`
- `mcally-forge-26.4.1-0.1.0.jar`

## Run

From a target folder, after the first build has prepared Minecraft:

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
```

Forge and NeoForge also register `runGameTestServer` and `runData`; Fabric registers `runClient` and `runServer`.

## Adding a target

1. Copy the closest existing target folder, for example `loaders/fabric/1.21.11` to `loaders/fabric/1.21.1`.
2. Change `rootProject.name` in the copied `settings.gradle`.
3. Update `minecraft_version` and loader/plugin versions in the copied `gradle.properties`; adjust the Java toolchain if that Minecraft era needs Java 8, 17, or 21.
4. Update the metadata template if the loader's metadata format changed.
5. Run that target's wrapper and commit once it builds.

## Editing mod metadata

Change `mod.properties` for the mod id, display name, version, license, authors, or description. The mod id is also the constant in the three entrypoint classes (`McallyFabric`, `McallyNeoForge`, `McallyForge`); rename those by hand if you change it.
