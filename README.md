A simple yet customizable Paper plugin (1.17.1–1.21.4+) that adds a craftable, fully functional stopwatch. Perfect for races, parkour, and any time-based server events.

The stopwatch starts and stops automatically when a player holding it steps above configurable trigger blocks.

## ✨ Features

* **Automatic Timer:** Starts above configurable start block(s) (default: **Diamond Block**) and finishes above finish block(s) (default: **Emerald Block**), with configurable check depth.
* **Custom Assets:** Features a unique item model, custom textures for active/idle states, and a ticking sound (**[Resource Pack required](https://modrinth.com/resourcepack/stopwatchrp/)**).
* **Per-Player GUI Menu (`/stopwatch`):** Shows the server's active start/finish blocks, depth, and break rules, and lets each player customize their own ticking sound, volume, ActionBar display, time format (`FULL`, `COMPACT`, `SECONDS`, `TICKS`), and timer color.
* **Multi-Language Support:** Automatically detects each player's Minecraft client language (`en`, `ru`, `uk`, plus any custom `lang/*.yml` files), and translates block names in item lore natively into every player's client language.
* **Configurable Fair-Play Behavior:** Moving, swapping, or dropping an active stopwatch can either break the item or simply reset the timer (`destroy-on-break`).
* **Spherical Broadcasts:** Announces start, finish, and break events to nearby players within a configurable radius, localized per recipient.

## 🚀 How to Use

1. Craft the stopwatch (or receive it via `/stopwatch give`).
2. Hold it in your main hand.
3. Step above a start block (**Diamond Block** by default) to start the timer.
4. Step above a finish block (**Emerald Block** by default) to finish. Your result will be announced in chat!
5. Run `/stopwatch` (or `/stopwatch menu` / `/stopwatch info`) to view the current trigger blocks and customize your sound & ActionBar preferences.

## ⚙️ Installation

1. Requires **Paper** (or a Paper fork such as Purpur / Pufferfish / Leaf) **1.17.1 – 1.21.4+**.
2. Download `stopwatchplugin-<version>.jar` from [Releases](https://github.com/renwixx/stopwatchPlugin/releases).
3. Place it into your server's `plugins` folder.
4. Download and install the accompanying **[resource pack](https://modrinth.com/resourcepack/stopwatchrp/)** on your server for custom textures and ticking sounds.
5. Restart your server.

## 🛠️ Crafting

![Crafting recipe](https://cdn.modrinth.com/data/cached_images/80e5f3d4e893ae4dc926d5774ba88023bc7a60e9.png)

Crafting can be disabled via `recipe.enabled: false` in `config.yml` or restricted with the `stopwatch.craft` permission.

## 🛠️ Configuration & Management

### Configuration (`config.yml`)

```yaml
locale:
  mode: auto          # auto = per-player client language, fixed = use 'default' for everyone
  default: en

blocks:
  start:
    - DIAMOND_BLOCK
  finish:
    - EMERALD_BLOCK
  depth: 1            # 0 = directly underfoot, 1 = 1 block below floor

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

### Commands

* **`/stopwatch`** / **`/stopwatch menu`** / **`/stopwatch info`** — Opens the Stopwatch info & personal settings GUI. Requires `stopwatch.use`.
* **`/stopwatch give [player]`** — Gives a stopwatch to yourself or the specified online player. Requires `stopwatch.admin`.
* **`/stopwatch reload`** — Reloads `config.yml`, language files, recipe, and refreshes existing stopwatch lore. Requires `stopwatch.admin`.

### Permissions

* `stopwatch.use` *(default: `true`)* — Allows using the stopwatch and opening the settings GUI.
* `stopwatch.craft` *(default: `true`)* — Allows crafting the stopwatch.
* `stopwatch.admin` *(default: `op`)* — Allows running `/stopwatch reload` and `/stopwatch give`.

---

### ❤️ Special Thanks

Special thanks to [Vahgard](https://github.com/vahgard), who made the original DataPack!
