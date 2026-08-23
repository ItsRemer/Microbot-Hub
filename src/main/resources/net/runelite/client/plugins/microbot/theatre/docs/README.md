# Theatre of Blood

Community port of the all-in-one Theatre of Blood helper originally written for xKylee's externals.  The plugin bundles every room overlay and the nylo prayer helper.

## Features
- Maiden blood, spawn, and red tracking
- Bloat timers, tile highlights, and stomp warnings
- Fully interactive Nylo helper with pillar HP, alive count, and wave timing overlays
- Sotetseg maze helpers plus automated prayer queue UI
- Xarpus and Verzik attack indicators, webs, shadows, and prayer widgets
- Configurable automatic protection prayers for Maiden, Bloat, Nylocas Vasilias, Sotetseg, and Verzik

Automatic prayer follows the current boss NPC form through Microbot's all-world-view scene snapshot every game tick, so dynamic instances and NPC transformations do not leave stale state. Personal Sotetseg and Verzik projectiles override the room's baseline prayer until impact, and the controller re-enables protection after a prayer-disabling hit. Xarpus is intentionally excluded because its spit attack is typeless.

## Credits

The original creator that created the plugin for OpenOSRS
