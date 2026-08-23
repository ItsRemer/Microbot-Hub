package net.runelite.client.plugins.microbot.solheredit;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(SolHereditConfig.GROUP)
public interface SolHereditConfig extends Config
{
	String GROUP = "solHereditHelper";

	@ConfigSection(
		name = "Fight helper",
		description = "Sol Heredit movement and hazard guidance",
		position = 0
	)
	String fightSection = "fightSection";

	@ConfigSection(
		name = "Prayer",
		description = "Triple-parry prayer assistance",
		position = 1
	)
	String prayerSection = "prayerSection";

	@ConfigSection(
		name = "Diagnostics",
		description = "Near Reality timing diagnostics",
		position = 2,
		closedByDefault = true
	)
	String diagnosticSection = "diagnosticSection";

	@ConfigItem(
		keyName = "showSafeTiles",
		name = "Show safe tiles",
		description = "Highlight tiles that avoid Sol's current regular attack",
		section = fightSection,
		position = 0
	)
	default boolean showSafeTiles()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showPanel",
		name = "Show fight panel",
		description = "Show the current attack and movement instruction",
		section = fightSection,
		position = 1
	)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightSolarflare",
		name = "Highlight Solarflare",
		description = "Highlight the Solarflare NPC and its true tile",
		section = fightSection,
		position = 2
	)
	default boolean highlightSolarflare()
	{
		return true;
	}

	@ConfigItem(
		keyName = "safeTileColor",
		name = "Safe tile color",
		description = "Color used for suggested movement tiles",
		section = fightSection,
		position = 3
	)
	@Alpha
	default Color safeTileColor()
	{
		return new Color(0, 255, 100, 90);
	}

	@ConfigItem(
		keyName = "autoTriplePrayer",
		name = "Auto triple parry",
		description = "Manage Protect from Melee on Sol's three parry hits",
		section = prayerSection,
		position = 0
	)
	default boolean autoTriplePrayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "prayerTimingAdjustment",
		name = "Prayer timing adjustment",
		description = "Shift all automatic parry clicks by this many game ticks",
		section = prayerSection,
		position = 1
	)
	@Range(min = -1, max = 1)
	default int prayerTimingAdjustment()
	{
		return 0;
	}

	@ConfigItem(
		keyName = "diagnosticLogging",
		name = "Record fight timing",
		description = "Log Sol animations, hits, projectiles, text, and prayer timing for Near Reality calibration",
		section = diagnosticSection,
		position = 0
	)
	default boolean diagnosticLogging()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showAnimationId",
		name = "Show animation ID",
		description = "Show Sol's current animation ID on the fight panel",
		section = diagnosticSection,
		position = 1
	)
	default boolean showAnimationId()
	{
		return false;
	}
}
