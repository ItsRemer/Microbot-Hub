# TOA Boss Helper

Near Reality helper for the five Tombs of Amascut boss encounters. It deliberately contains no puzzle-room detection, solving, walking, or interaction logic.

## Supported rooms

- **Akkha:** matches protection prayer to Akkha's form, warns for memory blast and detonate, highlights shadows, and projects the next two tiles of moving unstable orbs.
- **Ba-Ba:** keeps Protect from Melee active, warns for rockfall and Mind the Gap, highlights rubble/sarcophagus cover, and identifies the cracked boulder.
- **Kephri:** keeps Protect from Magic active, warns when the local player is selected for dung, highlights swarms and combat-scarab styles, and marks observed dung explosions.
- **Zebak:** switches prayer from the projectile aimed at the local player, warns for Great Roar and Tidal Waves, and highlights spawned rocks and wave NPCs.
- **Wardens:** switches and restores prayer from attack animations/projectiles, identifies P1/P2/P3, warns for the three floor-slam sections and energy siphons, and marks observed bomb/under-tile graphics.

## Near Reality design

Boss NPC IDs and names are the primary room signal because instance coordinates may rotate or relocate. Official template region IDs are used only when no boss actor is currently available. All client-state discovery runs on the client thread. Scene overlays render immutable local-point snapshots rather than traversing the live entity cache.

The boss invocations are handled by reacting to observed mechanics instead of assuming a fixed interval: faster Akkha specials, extra Ba-Ba hazards, enlarged Kephri attacks, Zebak's faster enrage, and Overclocked/Insanity Wardens therefore use the same live animation/projectile path. Invocation selection itself is not changed or automated.

Diagnostic logging is enabled by default for initial server calibration. Relevant lines use the `[ToaBossHelperTrace]` prefix. Disable **Record boss signals** after a clean run through all five rooms.

## Reference material

- [Tombs of Amascut/Strategies](https://oldschool.runescape.wiki/w/Tombs_of_Amascut/Strategies)
- [RuneLite generated game values](https://github.com/runelite/runelite/tree/master/runelite-api/src/main/java/net/runelite/api/gameval)
- [LlemonDuck Tombs of Amascut utilities](https://github.com/LlemonDuck/tombs-of-amascut)

The helper never moves the player, attacks an NPC, solves a puzzle, or changes gear.
