---
tags:
  - mcally
  - targets
---

# Targets

| Target | Minecraft | Loader | Java | Gradle | Build plugin |
| --- | --- | --- | --- | --- | --- |
| Fabric | 26.4.1 | Fabric Loader 0.20.1, Fabric API 0.170.0+26.4.1 | 25 | 9.9.4 | Fabric Loom 1.20.2 |
| Fabric | 1.21.11 | Fabric Loader 0.20.1, Fabric API 0.141.7+1.21.11, Mod Menu 17.0.1 (optional) | 21 | 9.9.4 | Fabric Loom 1.19.7 (`fabric-loom-remap`) |
| NeoForge | 26.4.1 | NeoForge 26.4.1.3-beta | 25 | 9.2.1 | ModDevGradle 2.0.150 |
| Forge | 26.4.1 | Forge 26.4.1-68.0.0 | 25 | 9.7.1 | ForgeGradle 7.0.42 |
| Quilt | 26.4.1 | Quilt Loader loads the Fabric jar | 25 | - | - |

## Why separate targets

One jar cannot run on every Minecraft version or loader: metadata format, Java version, mappings, and game APIs change between versions. "All loaders x all versions" is a matrix of separate targets. 26.4.1 is enabled on every loader and 1.21.11 on Fabric; other versions are added as sibling folders such as `loaders/neoforge/1.21.11/`.

The 1.21.11 Fabric target uses Mojang mappings (`loom.officialMojangMappings()`) and the remapping Loom plugin because 1.21.11 is still obfuscated; 26.4.1 ships unobfuscated and needs neither. Its mixin targets `AvatarRenderer` (in `net.minecraft.client.renderer.entity.player` in 1.21.11) instead of the 26.4.1 `EntityRenderer` hooks.

## Adding a version

1. Copy the closest existing target folder.
2. Update `rootProject.name` in `settings.gradle`.
3. Set that era's Minecraft, loader, plugin, Gradle, and Java versions in `gradle.properties` / `build.gradle`.
4. Adjust metadata templates if the loader changed format.
5. Build with the target's wrapper before committing.

See [[Build & Run]].
