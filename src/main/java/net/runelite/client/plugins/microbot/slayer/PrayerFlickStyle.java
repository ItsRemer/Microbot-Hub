package net.runelite.client.plugins.microbot.slayer;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Prayer flicking styles for slayer combat.
 * Based on AIOFighter's prayer styles.
 */
@Getter
@RequiredArgsConstructor
public enum PrayerFlickStyle {
    OFF("Off", "Prayer management disabled"),
    ALWAYS_ON("Always On", "Prayer stays on during combat"),
    LAZY_FLICK("Lazy Flick", "Safely flicks before the NPC launches its attack"),
    PERFECT_LAZY_FLICK("Perfect Lazy Flick", "Flicks one tick before the NPC launches its attack"),
    MIXED_LAZY_FLICK("Mixed Lazy Flick", "Varies between one- and two-tick attack-launch flicks"),
    PERFECT_FLICK("Perfect Flick", "1-tick flicks prayer continuously during combat");

    private final String name;
    private final String description;

    @Override
    public String toString() {
        return name;
    }
}
