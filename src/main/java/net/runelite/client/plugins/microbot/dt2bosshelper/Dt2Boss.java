package net.runelite.client.plugins.microbot.dt2bosshelper;

enum Dt2Boss
{
	NONE("None"),
	VARDORVIS("Vardorvis"),
	DUKE("Duke Sucellus"),
	LEVIATHAN("The Leviathan"),
	WHISPERER("The Whisperer");

	private final String displayName;

	Dt2Boss(String displayName)
	{
		this.displayName = displayName;
	}

	String getDisplayName()
	{
		return displayName;
	}

	static Dt2Boss fromNpc(int id, String name)
	{
		switch (id)
		{
			case 12223:
			case 12224:
				return VARDORVIS;
			case 12166:
			case 12167:
			case 12191:
			case 12192:
			case 12193:
			case 12194:
			case 12195:
			case 12196:
			case 12202:
				return DUKE;
			case 12214:
			case 12215:
			case 12219:
			case 12221:
				return LEVIATHAN;
			case 12203:
			case 12204:
			case 12205:
			case 12206:
			case 12207:
				return WHISPERER;
			default:
				break;
		}

		final String normalized = name == null ? ""
			: name.replaceAll("<[^>]*>", "").trim().toLowerCase();
		if (normalized.equals("vardorvis"))
		{
			return VARDORVIS;
		}
		if (normalized.equals("duke sucellus"))
		{
			return DUKE;
		}
		if (normalized.equals("the leviathan") || normalized.equals("leviathan"))
		{
			return LEVIATHAN;
		}
		if (normalized.equals("the whisperer") || normalized.equals("whisperer"))
		{
			return WHISPERER;
		}
		return NONE;
	}
}
