# EnchantedCrates

A server-side Fabric mod project for EnchantedSMP, targeting Minecraft Java 26.3.

## Included in this first source package

- Fabric mod metadata and Gradle project.
- GitHub Actions workflow that attempts a Java 25 / Gradle 9.6 build.
- `/hbc <text>` broadcast command.
- Sender name appears above the announcement.
- Gold/orange bold title text, centered using Minecraft's title display.
- Compact title timing and message length limit to reduce screen coverage.
- Operator permission level 2+ support.
- Optional LuckPerms permission node: `enchantedcrates.broadcast`.
- `/crate help` placeholder command.

## Important status

This is **build 0.1.0**, not the finished crate system. The full crate editor GUIs, crate placement, reward storage, rarity weighting, digital keys, timers, holograms, preview/opening menus, `/key all`, and TAB placeholders are not implemented yet. They need to be added and tested in later source updates. Do not install this as a finished crates mod.

The 26.3 toolchain values are based on Fabric's current 26.3 development guidance. Minecraft 26.3 uses Mojang's unobfuscated names; Yarn mappings are not used. A successful GitHub Actions build is still required before treating the JAR as compatible.

## Build

Run from the project root:

```bash
gradle build
```

The output JAR should appear in:

```text
build/libs/
```

GitHub Actions runs the same build on each push and uploads the resulting JAR as a workflow artifact.

## Commands

- `/hbc <text>` — broadcast a centered title to all online players.
- `/crate help` — show current crate command status.

## Permissions

- `enchantedcrates.broadcast` — LuckPerms node for `/hbc`.
- Operators with permission level 2 or higher can also use `/hbc`.

If LuckPerms is not installed, only operators can use the broadcast command.
