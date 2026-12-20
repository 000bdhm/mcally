---
tags:
  - mcally
  - build
---

# Build & Run

Requires JDK 25 for the shared/26.4.1 builds; the 1.21.11 Fabric target requires JDK 21. Gradle comes from the bundled wrappers.

## Everything

```powershell
.\build.bat
```

Runs the shared tests, builds all four loader targets, and copies the fresh 1.21.11 Fabric jar to the Modrinth profile when that profile folder exists. Full Gradle output is written to `build.log` at the repo root, overwritten on each run.

## Shared code only

```powershell
cd D:\Documents\mcally
.\gradlew.bat build
```

## One loader target

```powershell
cd D:\Documents\mcally\loaders\fabric\26.4.1   # or fabric\1.21.11, neoforge\26.4.1, forge\26.4.1
.\gradlew.bat build
```

Jars land in `build/libs/`:

- `mcally-fabric-26.4.1-0.1.0.jar`
- `mcally-fabric-1.21.11-0.1.0.jar`
- `mcally-neoforge-26.4.1-0.1.0.jar`
- `mcally-forge-26.4.1-0.1.0.jar`

## Run

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
```

Forge and NeoForge also register `runGameTestServer` and `runData`.

## First build cost

NeoForge and Forge decompile/patch Minecraft on first setup (several minutes). Later builds reuse the cache.

## Notes

- Do not put `.gitkeep` in `src/main/resources` or `src/main/java`: Fabric `sourcesJar` fails on duplicate files.
- Quilt is not launch-tested; it loads the Fabric jar.
