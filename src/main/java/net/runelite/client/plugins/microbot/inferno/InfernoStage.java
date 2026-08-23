package net.runelite.client.plugins.microbot.inferno;

enum InfernoStage
{
	INACTIVE("Waiting for wave 67"),
	SINGLE_JAD("Wave 67 - single Jad"),
	TRIPLE_JAD("Wave 68 - triple Jads"),
	ZUK("Wave 69 - Zuk");

	private final String displayName;

	InfernoStage(String displayName)
	{
		this.displayName = displayName;
	}

	String getDisplayName()
	{
		return displayName;
	}
}
