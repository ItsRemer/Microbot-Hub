package net.runelite.client.plugins.microbot.solheredit;

enum SolAttack
{
	UNKNOWN("Waiting for Sol", "Stay ready"),
	SPEAR_ONE("Spear 1", "Step back 1: edge or centre"),
	SPEAR_TWO("Spear 2", "Step back-diagonal 1"),
	SHIELD_ONE("Shield 1", "Step back 1"),
	SHIELD_TWO("Shield 2", "Step back 2"),
	TRIPLE_SHORT("Triple parry", "Protect Melee on each flash"),
	TRIPLE_LONG("Long triple parry", "Third parry is delayed"),
	GRAPPLE("Grapple", "Unequip the called slot"),
	DEATH("Defeated", "Fight complete");

	private final String displayName;
	private final String instruction;

	SolAttack(String displayName, String instruction)
	{
		this.displayName = displayName;
		this.instruction = instruction;
	}

	String getDisplayName()
	{
		return displayName;
	}

	String getInstruction()
	{
		return instruction;
	}

	boolean isRegular()
	{
		return this == SPEAR_ONE || this == SPEAR_TWO || this == SHIELD_ONE || this == SHIELD_TWO;
	}
}
