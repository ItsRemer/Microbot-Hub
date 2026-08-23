package net.runelite.client.plugins.microbot.inferno;

import java.awt.Color;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

enum InfernoPrayerStyle
{
	NONE("Waiting", Color.LIGHT_GRAY, null, null),
	MAGIC("Protect Magic", Color.CYAN, Prayer.PROTECT_FROM_MAGIC, Rs2PrayerEnum.PROTECT_MAGIC),
	RANGE("Protect Range", Color.GREEN, Prayer.PROTECT_FROM_MISSILES, Rs2PrayerEnum.PROTECT_RANGE),
	MELEE("Protect Melee", Color.RED, Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE),
	UNBLOCKABLE("Stay behind shield", Color.ORANGE, null, null);

	private final String displayName;
	private final Color color;
	private final Prayer prayer;
	private final Rs2PrayerEnum microbotPrayer;

	InfernoPrayerStyle(String displayName, Color color, Prayer prayer, Rs2PrayerEnum microbotPrayer)
	{
		this.displayName = displayName;
		this.color = color;
		this.prayer = prayer;
		this.microbotPrayer = microbotPrayer;
	}

	String getDisplayName()
	{
		return displayName;
	}

	Color getColor()
	{
		return color;
	}

	Prayer getPrayer()
	{
		return prayer;
	}

	Rs2PrayerEnum getMicrobotPrayer()
	{
		return microbotPrayer;
	}
}
