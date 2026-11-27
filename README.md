# Only So Many Potions

Minecraft 1.12.2 Forge mod (`onlysomanypotions`, MIT) that limits active beneficial lasting potion buffs to a configurable **Potion Slot** allowance and adds independent, persistent **Healing Cooldown**, optional **Drinking Cooldown**, and **Mana Cooldown** restrictions with item-slot cooldown sweeps and a standalone configurable HUD.

## Documentation And Links

- Player-facing description: [MOD-PAGE.md](MOD-PAGE.md)
- Release history: [CHANGELOG.md](CHANGELOG.md)
- License: [LICENSE](LICENSE)
- Third-party template notices: [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)

## Mod Identity And Installation

- **Mod ID:** `onlysomanypotions`
- **Install side:** Required on both server and clients. The server authoritatively enforces **Potion Slots** and cooldowns per player; client HUD settings stay local and never change server rules.
- **Required dependencies:** Forge `14.23.5.2847+` and [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixinbooter) `12.1+` (bundled in Cleanroom; install MixinBooter separately on standard Forge). Shipping metadata uses inclusive minimums with no upper bounds; compatibility was verified on the tested baseline, not every later release.
- **Optional integrations:**
  - [Electroblob's Wizardry](https://www.curseforge.com/minecraft/mc-mods/electroblobs-wizardry) and [Just Another Wizardry Mana System](https://www.curseforge.com/minecraft/mc-mods/just-another-wizardry-mana-system) (shared **Mana Cooldown** across configured mana flasks, no compile-time dependency).
  - [Statusworks](https://www.curseforge.com/minecraft/mc-mods/statusworks) (automatic `COMPACT` **Effect Panel** counter mode when `effect.displayMode = AUTO`).
  - Verified coexistence with [Potion Core](https://www.curseforge.com/minecraft/mc-mods/potion-core), [Default Potion Tweaks](https://www.curseforge.com/minecraft/mc-mods/default-potion-tweaks), and [Just Another Food System](https://www.curseforge.com/minecraft/mc-mods/just-another-food-system).

## Configuration

Configuration is split into two files under `config/onlysomanypotions/`:

- **`gameplay.cfg` (server-authoritative, synced to clients for HUD display):**
  - `effectCapEnabled` (default `true`), `maxCountedEffects` (default `2`, range `1`-`64`)
  - `drinkingCooldownSeconds` (default `0`, range `0`-`3600`, `0` disables)
  - `healingCooldownSeconds` (default `30`, range `0`-`3600`, `0` disables)
  - `manaCooldownSeconds` (default `30`, range `0`-`3600`, `0` disables)
  - `includedEffects` (default `[]`), `excludedEffects` (default `[]`) - `Potion` registry IDs overriding default **Counted Effect** classification for **Potion Sources** only
  - `wizardryManaIntegration` (default `true`), `supportedManaConsumables` (default `ebwizardry:small_mana_flask`, `ebwizardry:medium_mana_flask`, `ebwizardry:large_mana_flask`)
  - `diagnosticMode` (default `false`) - structured transition logging for troubleshooting without idle per-tick log spam
- **`client-hud.cfg` (client-only, also editable in-game via `Mods -> Only So Many Potions -> Config`):**
  - `hudEnabled` (default `true`), `itemCooldownOverlayEnabled` (default `true`), `keepPanelsOnScreen` (default `true`)
  - `effect.enabled` (default `true`), `effect.displayMode` (`AUTO` / `FULL` / `COMPACT`, default `AUTO`), `effect.showTimers`, `effect.showSlotCounter`, plus anchor, `HUD Pixel` offsets, scale, icon size, spacing, layout, growth direction, opacity, and `#RRGGBB` timer color
  - `cooldown.enabled` (default `false`), plus matching independent layout and appearance keys
  - Includes a live sample-entry preview and a HUD-only **Reset HUD** action that leaves `gameplay.cfg` untouched

## Operator Commands

Permission level 2 (`/osmp`):

- `/osmp inspect [player]` - prints occupied **Potion Slots**, each active **Potion Contribution** and remaining potion-derived ticks/seconds, active cooldown timers, and resolved **Supported Mana Consumables**.
- `/osmp resetcooldowns [player] [all|drinking|healing|mana]` - clears selected cooldowns immediately, saves, and syncs to the client without changing active effects or **Potion Slots**.

## Scope Boundaries

- Restricts players only (including creative mode for testing); mobs are untouched.
- Tracks **Potion Contributions** separately from **Non-Potion Sources** (spells, beacons, equipment, food, commands); non-potion buffs, healing, and unrelated mana restoration are never counted or blocked.
- Adds no blocks, items, recipes, or public Java API.
- Custom third-party items that apply effects or healing outside standard Minecraft potion paths are not intercepted unless configured as a **Supported Mana Consumable**.

## License And Attribution

Licensed under the [MIT License](LICENSE) by `mahghuuuls`. Build setup derived from `CleanroomMC/ForgeDevEnv`; see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).
