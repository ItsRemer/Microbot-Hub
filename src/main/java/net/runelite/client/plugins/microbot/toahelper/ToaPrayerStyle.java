package net.runelite.client.plugins.microbot.toahelper;

import java.awt.Color;
import net.runelite.api.Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

enum ToaPrayerStyle
{
	NONE("Waiting", Color.LIGHT_GRAY, null, null),
	MAGIC("Protect Magic", Color.CYAN, Prayer.PROTECT_FROM_MAGIC, Rs2PrayerEnum.PROTECT_MAGIC),
	RANGE("Protect Range", new Color(90, 220, 90), Prayer.PROTECT_FROM_MISSILES, Rs2PrayerEnum.PROTECT_RANGE),
	MELEE("Protect Melee", new Color(255, 100, 100), Prayer.PROTECT_FROM_MELEE, Rs2PrayerEnum.PROTECT_MELEE);

	private final String displayName;
	private final Color color;
	private final Prayer prayer;
	private final Rs2PrayerEnum microbotPrayer;

	ToaPrayerStyle(String displayName, Color color, Prayer prayer, Rs2PrayerEnum microbotPrayer)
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

	static ToaPrayerStyle forAkkhaNpc(int npcId)
	{
		switch (npcId)
		{
			case 11790:
				return MELEE;
			case 11791:
				return RANGE;
			case 11792:
				return MAGIC;
			default:
				return NONE;
		}
	}
}
