package net.runelite.client.plugins.microbot.dt2bosshelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(Dt2BossHelperConfig.GROUP)
public interface Dt2BossHelperConfig extends Config
{
	String GROUP = "dt2BossHelper";

	@ConfigSection(name = "Bosses", description = "Enable individual Desert Treasure II bosses", position = 0)
	String bossSection = "bossSection";

	@ConfigSection(name = "Mode", description = "Normal or Awakened encounter profile", position = 1)
	String modeSection = "modeSection";

	@ConfigSection(name = "Prayer", description = "Automatic protection-prayer control", position = 2)
	String prayerSection = "prayerSection";

	@ConfigSection(name = "Display", description = "Boss panel and scene guidance", position = 3)
	String displaySection = "displaySection";

	@ConfigSection(name = "Diagnostics", description = "Near Reality signal calibration", position = 4, closedByDefault = true)
	String diagnosticSection = "diagnosticSection";

	@ConfigItem(keyName = "vardorvis", name = "Vardorvis", description = "Head prayers, axes, spikes, and strangle warnings", section = bossSection, position = 0)
	default boolean vardorvis()
	{
		return true;
	}

	@ConfigItem(keyName = "duke", name = "Duke Sucellus", description = "Melee/magic prayer, gas, gaze, and awakened hazards", section = bossSection, position = 1)
	default boolean duke()
	{
		return true;
	}

	@ConfigItem(keyName = "leviathan", name = "The Leviathan", description = "Three-style volley prayer, bombs, buff radius, and tornado", section = bossSection, position = 2)
	default boolean leviathan()
	{
		return true;
	}

	@ConfigItem(keyName = "whisperer", name = "The Whisperer", description = "Ranged/magic prayer, tentacles, souls, and screech cover", section = bossSection, position = 3)
	default boolean whisperer()
	{
		return true;
	}

	@ConfigItem(keyName = "awakenedMode", name = "Awakened mode", description = "Use Awakened timings, labels, hazard radii, and mechanic warnings", section = modeSection, position = 0)
	default boolean awakenedMode()
	{
		return false;
	}

	@ConfigItem(keyName = "autoPrayer", name = "Automatic prayer", description = "Automatically activate protection prayers from boss animations and projectiles", section = prayerSection, position = 0)
	default boolean autoPrayer()
	{
		return true;
	}

	@ConfigItem(keyName = "restoreBaseline", name = "Restore baseline", description = "Return to Protect Melee after Vardorvis or Duke projectile attacks", section = prayerSection, position = 1)
	default boolean restoreBaseline()
	{
		return true;
	}

	@ConfigItem(keyName = "showPanel", name = "Show boss panel", description = "Show boss, mode, recommended prayer, incoming hit, and current instruction", section = displaySection, position = 0)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(keyName = "showScene", name = "Show scene guidance", description = "Highlight axes, spikes, gas, bombs, tentacles, cover, souls, buffs, and tornadoes", section = displaySection, position = 1)
	default boolean showScene()
	{
		return true;
	}

	@ConfigItem(keyName = "showProjectileTicks", name = "Projectile countdown", description = "Show ticks until the nearest incoming protectable projectile", section = displaySection, position = 2)
	default boolean showProjectileTicks()
	{
		return true;
	}

	@ConfigItem(keyName = "diagnosticLogging", name = "Record boss signals", description = "Log boss NPCs, animations, graphics, projectiles, and prayer actions for Near Reality calibration", section = diagnosticSection, position = 0)
	default boolean diagnosticLogging()
	{
		return true;
	}
}
