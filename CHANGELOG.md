# Changelog

All notable user-facing changes to Only So Many Potions are documented in this file.

## [1.0.0] - 2026-11-27

### Added

- Source-specific **Potion Slot** cap (`maxCountedEffects = 2` by default) across drinkable, splash, and lingering potions, with per-effect **Potion Contribution** tracking that leaves **Non-Potion Sources** (spells, beacons, food, equipment, commands) unrestricted.
- Configurable `includedEffects` and `excludedEffects` overrides for **Potion Sources** in `config/onlysomanypotions/gameplay.cfg`.
- Independent persistent **Healing Cooldown** (`30s` default, recipient-scoped on potion Instant Health when health actually increases), optional **Drinking Cooldown** (`0s` default, configurable up to `3600s`, excluding water and effectless brewing intermediates), and **Mana Cooldown** (`30s` default across configured mana consumables).
- Cooldown persistence across death, dimension changes, reconnects, and server restarts with wall-clock offline countdown.
- Client-side right-click prediction for blocked potions and mana flasks so blocked attempts keep the hand still and show a localized action-bar message while preserving server authority.
- Vanilla-style translucent item-slot cooldown sweep overlay (`itemCooldownOverlayEnabled = true` by default) on affected drinkable potions, drinkable/splash/lingering Instant Health potions, and configured mana flasks.
- Standalone client HUD (`config/onlysomanypotions/client-hud.cfg`) with zero-use auto-hide on the **Effect Panel**, Statusworks-style compact duration formatting (`3m`, `45s`), `AUTO` / `FULL` / `COMPACT` Effect Panel display modes, optional **Cooldown Panel** (`false` by default), independent panel anchors/offsets/scales/wrapping/clamping, and an in-game HUD configuration screen (`Mods -> Only So Many Potions -> Config`) with live sample-entry preview and HUD-only reset.
- Operator commands `/osmp inspect [player]` and `/osmp resetcooldowns [player] [all|drinking|healing|mana]`, plus disabled-by-default `diagnosticMode` structured transition logging.

### Compatibility

- Requires Forge `14.23.5.2847+` and MixinBooter `12.1+` (inclusive minimums, no upper bounds).
- Optional **Mana Cooldown** integration with Electroblob's Wizardry (`4.3.19`) and Just Another Wizardry Mana System (`1.5.0`), defaulting to `ebwizardry:small_mana_flask`, `ebwizardry:medium_mana_flask`, and `ebwizardry:large_mana_flask`.
- Automatic compact **Effect Panel** pill mode when Statusworks (`1.4.0`) is installed (`effect.displayMode = AUTO`).
- Verified coexistence with Potion Core (`1.9`), Default Potion Tweaks (`1.1.1`), and Just Another Food System (`1.2.0`).
