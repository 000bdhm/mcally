---
tags:
  - mcally
  - index
---

# Mcally Vault

Obsidian vault for the **Mcally** multi-loader Minecraft mod workspace (`D:\Documents\mcally`).

## Start here

- [[Architecture]] - folder layout and how shared code reaches each loader
- [[Targets]] - enabled loader x Minecraft version matrix and pinned versions
- [[Build & Run]] - commands, outputs, and how to add a new version target
- [[Roadmap]] - what is intentionally still missing

## Status

Fabric targets for MC 26.4.1 (Java 25) and 1.21.11 (Java 21) have the first client feature: Towny ally/town/nation/enemy markers above player nametags (shared parsing/state in `dev.mcally.relation`, client glue and mixins in each Fabric target), a Mod Menu settings screen, `mcally` logger output and shared JUnit tests. NeoForge and Forge are still no-op entrypoints. All targets build.
