# Stopwatch

Paper plugin for Minecraft 1.17.1-26.3+ that adds a craftable stopwatch for races, parkour maps, and timed runs. Ported from [Vahgard's](https://github.com/vahgard) original DataPack.

Hold the stopwatch in your main hand, step over a start block to begin timing, and step over a finish block to log your result in chat.

## Requirements

- Paper (or a Paper fork like Purpur, Pufferfish, or Leaf) 1.17.1-26.3+
- Stopwatch Resource Pack (optional, from releases at Modrinth) for custom idle/active textures and the ticking sound. Without it, the stopwatch renders as a regular clock on all supported versions.

## Installation

1. Download the plugin JAR from [Releases](https://github.com/renwixx/stopwatchPlugin/releases).
2. Drop it into your server's `plugins/` folder.
3. Optionally install the resource pack on your server (or client) for custom textures and ticking sound.
4. Restart the server.

## How it works

1. Craft a stopwatch or get one with `/stopwatch give`.
2. Hold it in your main hand.
3. Step above a start block (`DIAMOND_BLOCK` by default) to start the timer.
4. Step above a finish block (`EMERALD_BLOCK` by default) to stop it and announce your time to nearby players.
5. Run `/stopwatch` (or `/stopwatch menu` / `/stopwatch info`) to see the active trigger blocks and change your personal settings (ticking sound on/off, volume, ActionBar on/off, time format, and color).

By default, moving, dropping, swapping, or switching away from an active stopwatch breaks the item. If you would rather just reset the timer without losing the stopwatch, set `destroy-on-break: false` in `config.yml`.

## Crafting

![Crafting recipe](https://cdn.modrinth.com/data/cached_images/80e5f3d4e893ae4dc926d5774ba88023bc7a60e9.png)

You can turn off crafting completely with `recipe.enabled: false`, or restrict it per player/group with the `stopwatch.craft` permission.

## Configuration

`plugins/stopwatch/config.yml`:

```yaml
locale:
  mode: auto          # auto = player client language, fixed = default for everyone
  default: en

blocks:
  start:
    - DIAMOND_BLOCK
  finish:
    - EMERALD_BLOCK
  depth: 1            # 0 = directly underfoot, 1 = one block below the floor

recipe:
  enabled: true

destroy-on-break: true

update-frequency-ticks: 2
message-distance: 32
resource-pack-manager: "minecraft"

sound:
  tick-enabled: true
  tick-volume: 0.25
  tick-interval-ticks: 8

actionbar:
  enabled: true
  format: FULL        # FULL, COMPACT, SECONDS, TICKS
  color: GREEN        # GREEN, AQUA, YELLOW, GOLD, WHITE, RED
```

Notes on localization and lore:
- Built-in languages are `en`, `ru`, and `uk` (stored in `plugins/stopwatch/lang/`). Drop any additional `<code>.yml` file into that folder and it will be picked up automatically in `auto` mode.
- Trigger block names in item lore use client-side Minecraft translation keys, so every player sees the block names in their own game language even after you change `blocks.start` or `blocks.finish`.
- Existing stopwatches in inventories, chests, and ground pickups update their lore automatically after `/stopwatch reload`.

## Commands

- `/stopwatch`, `/stopwatch menu`, `/stopwatch info` - open the info and personal settings GUI (`stopwatch.use`)
- `/stopwatch give [player]` - give a stopwatch to yourself or an online player (`stopwatch.admin`)
- `/stopwatch reload` - reload config, language files, recipe, and refresh existing stopwatch lore (`stopwatch.admin`)

## Permissions

- `stopwatch.use` (default: `true`) - use the stopwatch and open the settings menu
- `stopwatch.craft` (default: `true`) - craft the stopwatch
- `stopwatch.admin` (default: `op`) - use `/stopwatch reload` and `/stopwatch give`

## Building from source

```bash
./gradlew clean build
```

Local test servers via `run-paper`:

```bash
./gradlew runServer117
./gradlew runServer120
./gradlew runServer121
./gradlew runServer263
```

## Credits

Original DataPack by [Vahgard](https://github.com/vahgard).
