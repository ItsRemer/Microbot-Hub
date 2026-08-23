package net.runelite.client.plugins.microbot.autogauntletprayer;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;

@ConfigGroup(AutoGauntletPrayerConfig.GROUP)
public interface AutoGauntletPrayerConfig extends Config
{
	String GROUP = "autoGauntletPrayer";

	@ConfigSection(
		name = "Runner",
		description = "Corrupted NoPrep run settings",
		position = 0
	)
	String runnerSection = "runnerSection";

	@ConfigSection(
		name = "Combat",
		description = "Hunllef combat settings",
		position = 1
	)
	String combatSection = "combatSection";

	@ConfigSection(
		name = "Display",
		description = "Status and diagnostics",
		position = 2
	)
	String displaySection = "displaySection";

	@ConfigItem(
		keyName = "autoRun",
		name = "Automatic runner",
		description = "Enter Corrupted-NoPrep, fight Hunllef, and collect the reward",
		section = runnerSection,
		position = 0
	)
	default boolean autoRun()
	{
		return true;
	}

	@ConfigItem(
		keyName = "loopRuns",
		name = "Loop runs",
		description = "Start another Corrupted-NoPrep run after collecting the reward",
		section = runnerSection,
		position = 1
	)
	default boolean loopRuns()
	{
		return true;
	}

	@ConfigItem(
		keyName = "autoPrayer",
		name = "Automatic prayer",
		description = "Automatically use the correct protection and offensive prayers",
		section = combatSection,
		position = 0
	)
	default boolean autoPrayer()
	{
		return true;
	}

	@Range(min = 25, max = 90)
	@ConfigItem(
		keyName = "eatAtPercent",
		name = "Eat at HP %",
		description = "Eat a paddlefish when health reaches this percentage",
		section = combatSection,
		position = 1
	)
	default int eatAtPercent()
	{
		return 65;
	}

	@Range(min = 15, max = 60)
	@ConfigItem(
		keyName = "comboEatAtPercent",
		name = "Combo eat at HP %",
		description = "At this health, eat a paddlefish and corrupted paddlefish together",
		section = combatSection,
		position = 2
	)
	default int comboEatAtPercent()
	{
		return 38;
	}

	@Range(min = 5, max = 70)
	@ConfigItem(
		keyName = "drinkAtPrayerPercent",
		name = "Drink at prayer %",
		description = "Drink an Egniol potion when prayer reaches this percentage",
		section = combatSection,
		position = 3
	)
	default int drinkAtPrayerPercent()
	{
		return 30;
	}

	@ConfigItem(
		keyName = "dodgeFloor",
		name = "Dodge floor",
		description = "Move away from warning and damaging floor panels",
		section = combatSection,
		position = 4
	)
	default boolean dodgeFloor()
	{
		return true;
	}

	@ConfigItem(
		keyName = "dodgeTornadoes",
		name = "Dodge tornadoes",
		description = "Kite tornadoes when they get close",
		section = combatSection,
		position = 5
	)
	default boolean dodgeTornadoes()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show status",
		description = "Show the current runner state, weapon, prayer, and hazards",
		section = displaySection,
		position = 0
	)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "diagnosticLogging",
		name = "Diagnostic logging",
		description = "Record runner state changes and important combat actions",
		section = displaySection,
		position = 1
	)
	default boolean diagnosticLogging()
	{
		return true;
	}
}
