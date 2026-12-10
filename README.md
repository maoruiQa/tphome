# TP Home

Set homes where you stand and teleport back to them — with cooldowns, item-based acceleration, emergency teleports, death recovery, player teleport requests and an in-game GUI.

[![Modrinth](https://img.shields.io/badge/Modrinth-TP%20HOME-1bd96a)](https://modrinth.com/mod/tphome)
[![CurseForge](https://img.shields.io/badge/CurseForge-TP%20HOME-f16436)](https://www.curseforge.com/minecraft/mc-mods/tp-home)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

This repository contains the Minecraft 26.x ports:

| Folder | Loader | Minecraft | Requires |
|---|---|---|---|
| [`tphome-neoforge-26.4`](tphome-neoforge-26.4) | NeoForge 26.4.0.x (beta) | 26.4 | — |
| [`tphome-fabric-26.4`](tphome-fabric-26.4) | Fabric Loader ≥ 0.20.1 | 26.4 | [Fabric API](https://modrinth.com/mod/fabric-api) |
| [`tphome-neoforge-26.3`](tphome-neoforge-26.3) | NeoForge 26.3.0.x (beta) | 26.3 | — |
| [`tphome-fabric-26.3`](tphome-fabric-26.3) | Fabric Loader ≥ 0.19.5 | 26.3 | [Fabric API](https://modrinth.com/mod/fabric-api) |
| [`tphome-neoforge-26.2`](tphome-neoforge-26.2) | NeoForge 26.2.0.x (beta) | 26.2 | — |
| [`tphome-fabric-26.2`](tphome-fabric-26.2) | Fabric Loader ≥ 0.19.3 | 26.2 | [Fabric API](https://modrinth.com/mod/fabric-api) |

The mod must be installed on **both the server and the client**.

## Features

- **Multiple homes** per player, with a configurable limit (`/sethomelimit`).
- **Cooldowns** that persist across restarts: per-home visit cooldown, a short lock after creating a home, and an optional teleport delay that cancels when you move.
- **Acceleration**: halve a cooldown by spending Ender Pearls, Gold Ingots or Amethyst Shards.
- **Emergency teleport**: skip the cooldown by paying diamonds, at the cost of temporary debuffs.
- **Death recovery**: `/godeath` returns you to your last death location.
- **Player teleport requests**: `/tpa`, `/tpaccept`, `/tpdeny`.
- **GUI**: a *TP Home* button in the player inventory opens menus for all of the above. A one-time guide points it out the first time you open your inventory.
- **Dimension rules**: admins can block cross-dimension or End teleports.

## Commands

| Command | Description |
|---|---|
| `/sethome <name>` | Save your current position as a home |
| `/gohome <name>` | Teleport to a home |
| `/homelist` | List your homes and their cooldowns |
| `/deletehome <name>` | Delete a home |
| `/godeath` | Teleport to your last death location |
| `/tpa <player>` · `/tpaccept` · `/tpdeny` | Player teleport requests |
| `/acceleratehome <name> <recipe>` | Reduce a home cooldown with items |
| `/emergencyhome <name>` | Emergency teleport (costs diamonds) |
| `/cooldowninfo` | Show your active cooldowns |
| `/tphomemsg on\|off` | Toggle the join tips |

Operator-only (permission level 2): `/sethomelimit`, `/setcooldown`, `/setfeature`, `/setemergency`, `/setendrule`, `/resetallconfigs`, `/listcustomlimits`.

Homes are stored per world in `<world>/tphome/homes.json`. On NeoForge, settings live in `config/tphome-common.toml`.

## Building

Requirements: **JDK 25** (Minecraft 26.x targets Java 25; every project uses a Java 25 Gradle toolchain).

```sh
cd tphome-neoforge-26.4   # or any other project folder
./gradlew build           # Windows: gradlew.bat build
```

The jar is written to `build/libs/`. Use `./gradlew runClient` to start a development client.

## Porting notes (26.3 → 26.4)

- `Screen.extractRenderState` now takes only `GuiGraphicsExtractor`; mouse position and partial ticks come from `graphics.mouseX()/mouseY()/partialTicks()`.
- Command arguments must be Minecraft's serializable arguments (`net.minecraft.commands.arguments.StringArgument`, `IntegerArgument`, `BooleanArgument`, `DoubleArgument`) instead of raw Brigadier types.
- `requires(...)` must use `Commands.hasPermission(CommandPermissionLevels.…)` instead of a lambda.
- NeoForge (FML 13): `ModConfig.Type.COMMON` became `LOCAL`; the file name is pinned to `tphome-common.toml` so existing configs keep working.
- Text colors passed to `GuiGraphicsExtractor.text(...)` need an explicit alpha channel (`0xFFRRGGBB`); a color without alpha is drawn fully transparent. This also affected 26.2 and 26.3, where the GUI titles, subtitles and hints were invisible; those projects are fixed here too.

## License

TP Home is free software, licensed under the [GNU General Public License v3.0](LICENSE).
