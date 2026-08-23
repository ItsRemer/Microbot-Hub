/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved.
 */
package net.runelite.client.plugins.microbot.herblorebank;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup(HerbloreBankConfig.GROUP)
public interface HerbloreBankConfig extends Config
{
	String GROUP = "herblorebank";

	@ConfigItem(
		keyName = "mode",
		name = "Potion mode",
		description = "Clean herbs or make unfinished, finished, or four-ingredient super combat potions.",
		position = 0
	)
	default HerbloreBankMode mode()
	{
		return HerbloreBankMode.MAKE_UNFINISHED;
	}

	@Range(min = 1, max = 14)
	@ConfigItem(
		keyName = "batchSize",
		name = "Potion batch size",
		description = "Maximum potions per inventory. Super combat potions automatically cap at 7; set bank Withdraw-X to 7 for four one-click withdrawals.",
		position = 1
	)
	default int batchSize()
	{
		return 14;
	}

	@ConfigItem(
		keyName = "highestLevelFirst",
		name = "Highest level first",
		description = "When several bank recipes are possible, use the highest-level recipe first for better experience.",
		position = 2
	)
	default boolean highestLevelFirst()
	{
		return true;
	}

	@ConfigItem(
		keyName = "walkToBank",
		name = "Walk to a bank",
		description = "Walk to the nearest supported bank if no bank is already within interaction range.",
		position = 3
	)
	default boolean walkToBank()
	{
		return true;
	}
}
