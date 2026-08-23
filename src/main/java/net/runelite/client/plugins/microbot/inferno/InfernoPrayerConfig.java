package net.runelite.client.plugins.microbot.inferno;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(InfernoPrayerConfig.GROUP)
public interface InfernoPrayerConfig extends Config
{
	String GROUP = "infernoPrayerHelper";

	@ConfigSection(
		name = "Automatic prayer",
		description = "Prayer handling for the final Inferno waves",
		position = 0
	)
	String prayerSection = "prayerSection";

	@ConfigSection(
		name = "Display",
		description = "On-screen status",
		position = 1
	)
	String displaySection = "displaySection";

	@ConfigSection(
		name = "Diagnostics",
		description = "Near Reality encounter logging",
		position = 2,
		closedByDefault = true
	)
	String diagnosticSection = "diagnosticSection";

	@ConfigItem(
		keyName = "autoPrayer",
		name = "Automatic prayer",
		description = "Automatically switch protection prayers for supported final-wave attacks",
		section = prayerSection,
		position = 0
	)
	default boolean autoPrayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "handleJads",
		name = "Handle Jads",
		description = "Handle the single Jad, triple Jads, and the Jad during Zuk",
		section = prayerSection,
		position = 1
	)
	default boolean handleJads()
	{
		return true;
	}

	@ConfigItem(
		keyName = "handleJadMelee",
		name = "Handle Jad melee",
		description = "Use Protect from Melee if a Jad performs its melee animation",
		section = prayerSection,
		position = 2
	)
	default boolean handleJadMelee()
	{
		return true;
	}

	@ConfigItem(
		keyName = "handleZukAdds",
		name = "Handle Zuk adds",
		description = "Handle the final ranger, mager, and Zuk healer attacks; Zuk's own attack is unprotectable",
		section = prayerSection,
		position = 3
	)
	default boolean handleZukAdds()
	{
		return true;
	}

	@ConfigItem(
		keyName = "zukFallbackPrayer",
		name = "Zuk fallback prayer",
		description = "Keep the only active add's protection prayer on between its attacks",
		section = prayerSection,
		position = 4
	)
	default boolean zukFallbackPrayer()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showPanel",
		name = "Show status panel",
		description = "Show the detected wave, attack, source, and protection prayer",
		section = displaySection,
		position = 0
	)
	default boolean showPanel()
	{
		return true;
	}

	@ConfigItem(
		keyName = "diagnosticLogging",
		name = "Record Inferno timing",
		description = "Log relevant NPC animations, projectiles, wave changes, and prayer actions",
		section = diagnosticSection,
		position = 0
	)
	default boolean diagnosticLogging()
	{
		return true;
	}
}
