/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved.
 */
package net.runelite.client.plugins.microbot.herblorebank;

public enum HerbloreBankMode
{
	CLEAN_GRIMY_HERBS("Clean grimy herbs"),
	MAKE_UNFINISHED("Make unfinished potions"),
	FINISH_POTIONS("Finish potions"),
	MAKE_SUPER_COMBAT("Make super combat potions");

	private final String label;

	HerbloreBankMode(String label)
	{
		this.label = label;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
