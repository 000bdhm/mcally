---
tags:
  - mcally
  - architecture
---

# Architecture

- `mod.properties` holds shared metadata (mod id `mcally`, name, version, license, authors, description). Root and loader builds read it.
- `src/main/java` and `src/main/resources` are loader-agnostic shared code. Each loader build adds them as extra `srcDir`s, so shared code must not import Minecraft or loader classes.
- `src/test/java` holds JUnit 6 tests for shared code (root Gradle build only).
- `loaders/<loader>/<minecraft_version>/` is one self-contained Gradle build per loader and Minecraft version. See [[Targets]].
- Fabric client-only code lives in `loaders/fabric/<mc>/src/client/java/dev/mcally/fabric/client/`; its mixin config is `loaders/fabric/<mc>/src/main/resources/mcally.mixins.json`. Each Fabric build also adds `loaders/fabric/common/src/main/java` and `loaders/fabric/common/src/client/java` to its main/client source sets, so both Fabric versions share one copy of `McallyFabric`, `McallyFabricClient`, `McallyConfigScreen`, `McallyModMenu`, `RelationRenderState` and `EntityRenderStateMixin`. Per version, only `McallyClientPlatform` (the few divergent Minecraft calls: chat send, screen switch, command-root lookup) and the rendering mixin (26.4.1 mixins `EntityRenderer`, 1.21.11 mixins `AvatarRenderer`) differ.
- Forge and NeoForge builds already compile the root `src/main/java` shared code and have no duplicated feature files: their only own sources are loader-specific entrypoints (`McallyForge`, `McallyNeoForge`), and their build scripts/metadata use different plugins and formats, so they cannot be merged.
- Root Gradle build compiles and tests only shared code; it does not build loader jars.

## Entrypoints

| Loader | Class | Metadata |
| --- | --- | --- |
| Fabric | `dev.mcally.fabric.McallyFabric` (main), `dev.mcally.fabric.client.McallyFabricClient` (client) | `fabric.mod.json` |
| NeoForge | `dev.mcally.neoforge.McallyNeoForge` | `META-INF/neoforge.mods.toml` |
| Forge | `dev.mcally.forge.McallyForge` | `META-INF/mods.toml` |

Quilt loads the Fabric jar; it has no separate entrypoint.
