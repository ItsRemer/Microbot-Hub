# Sol Heredit Helper

Near Reality-aware assistance for the Sol Heredit encounter.

## Features

- Recognizes Sol Heredit by NPC ID or name.
- Tracks Spear 1/2 and Shield 1/2 and highlights the appropriate safe tiles.
- Builds safe tiles from live local coordinates so they render inside Near Reality's instanced arena.
- Shows between-attack hover tiles based on Sol's previous regular attack.
- Calls out the equipment slot targeted by Grapple.
- Highlights Solarflare true tiles.
- Can manage Protect from Melee for the short and long triple-parry animations.
- Records Sol animations, hitsplats, projectiles, graphics, overhead text, and prayer actions under `[SolHereditTrace]` for Near Reality timing calibration.

## Prayer timing

Near Reality's client reports the short triple at prayer-action ticks 1, 4, and 7, with damage displayed one tick after the corresponding server commit. The long triple uses ticks 1, 4, and 8. The helper clears an early overhead when the animation starts, re-enables Protect from Melee before each server commit, and switches it off immediately afterward so the next parry remains blockable. Use the prayer timing adjustment setting if a future Near Reality update shifts these events.

The automatic triple-parry feature only operates while Sol is present and one of his two triple animations is active.
