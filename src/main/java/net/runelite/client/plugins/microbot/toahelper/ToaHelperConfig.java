package net.runelite.client.plugins.microbot.toahelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(ToaHelperConfig.GROUP)
public interface ToaHelperConfig extends Config
{
	String GROUP = "toaBossHelper";

	@ConfigSection(
		name = "Boss rooms",
		description = "Enable helpers for individual boss rooms; puzzle rooms are never handled",
		position = 0
	)
	String bossSection = "bossSection";

	@ConfigSection(
		name = "Prayer",
		description = "Protection-prayer assistance",
		position = 1
	)
	String prayerSection = "prayerSection";

	@ConfigSection(
		name = "Display",
		description = "Boss status and scene guidance",
		position = 2
	)
	String displaySection = "displaySection";

	@ConfigSection(
		name = "Diagnostics",
		description = "Near Reality signal logging for live calibration",
		position = 3,
		closedByDefault = true
	)
	String diagnosticSection = "diagnosticSection";

	@ConfigItem(keyName = "akkha", name = "Akkha", description = "Prayer, numbered Memory Blast stand tiles, shadows, and unstable orb paths", section = bossSection, position = 0)
	default boolean akkha()
	{
		return true;
	}

	@ConfigItem(keyName = "baba", name = "Ba-Ba", description = "Melee prayer, rockfall cover, and boulder guidance", section = bossSection, position = 1)
	default boolean baba()
	{
		return true;
	}

	@ConfigItem(keyName = "kephri", name = "Kephri", description = "Magic prayer, dung target, scarab, and swarm guidance", section = bossSection, position = 2)
	default boolean kephri()
	{
		return true;
	}

	@ConfigItem(keyName = "zebak", name = "Zebak", description = "Projectile prayer, roar rocks, waves, and enrage guidance", section = bossSection, position = 3)
	default boolean zebak()
	{
		return true;
	}

	@ConfigItem(keyName = "wardens", name = "Wardens", description = "Projectile prayer, phase, safe floor-slam line, and special guidance", section = bossSection, position = 4)
	default boolean wardens()
	{
		return true;
	}

	@ConfigItem(keyName = "autoPrayer", name = "Automatic prayer", description = "Automatically activate the recommended protection prayer and restore it after prayer-disable attacks", section = prayerSection, position = 0)
	default boolean autoPrayer()
	{
		return true;
	}

	@ConfigItem(keyName = "akkhaEnrageMagic", name = "Akkha enrage Magic", description = "Keep Protect from Magic active during Akkha's unstable-orb enrage", section = prayerSection, position = 1)
	default boolean akkhaEnrageMagic()
	{
		return true;
	}

	@ConfigItem(keyName = "showPanel", name = "Show boss panel", description = "Show room, phase, prayer, incoming hit, and current instruction", section = displaySection, position = 0)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(keyName = "showScene", name = "Show scene guidance", description = "Show concise stand guidance, cover, weak boulders, swarms, waves, and unstable orb paths", section = displaySection, position = 1)
	default boolean showScene()
	{
		return true;
	}

	@ConfigItem(keyName = "showProjectileTicks", name = "Projectile countdown", description = "Show the nearest incoming protectable projectile and its arrival ticks", section = displaySection, position = 2)
	default boolean showProjectileTicks()
	{
		return true;
	}

	@ConfigItem(keyName = "diagnosticLogging", name = "Record boss signals", description = "Log relevant NPCs, animations, graphics, projectiles, room changes, and prayer actions", section = diagnosticSection, position = 0)
	default boolean diagnosticLogging()
	{
		return true;
	}
}
