package net.runelite.client.plugins.microbot.toahelper;

import java.util.Arrays;

enum ToaBossRoom
{
	NONE("Outside boss room", new int[0], new int[0]),
	AKKHA("Akkha", new int[]{11789, 11790, 11791, 11792, 11793, 11794, 11795, 11797, 11798}, new int[]{14676}),
	BABA("Ba-Ba", new int[]{11778, 11779, 11780}, new int[]{15188}),
	KEPHRI("Kephri", new int[]{11719, 11720, 11721, 11722}, new int[]{14164}),
	ZEBAK("Zebak", new int[]{11730, 11731, 11732, 11733, 11734}, new int[]{15700}),
	WARDENS("Wardens", new int[]{
		11746, 11747, 11748, 11749, 11750, 11751, 11752, 11753, 11754, 11755,
		11756, 11757, 11758, 11759, 11760, 11761, 11762, 11763, 11764, 11765,
		11766, 11767, 11768, 11769, 11770, 11771, 11772, 11773, 11774, 11775,
		11776, 11777
	}, new int[]{15184, 15696});

	private final String displayName;
	private final int[] npcIds;
	private final int[] templateRegions;

	ToaBossRoom(String displayName, int[] npcIds, int[] templateRegions)
	{
		this.displayName = displayName;
		this.npcIds = npcIds;
		this.templateRegions = templateRegions;
	}

	String getDisplayName()
	{
		return displayName;
	}

	boolean containsNpc(int id)
	{
		return Arrays.stream(npcIds).anyMatch(candidate -> candidate == id);
	}

	boolean containsRegion(int id)
	{
		return Arrays.stream(templateRegions).anyMatch(candidate -> candidate == id);
	}

	static ToaBossRoom fromNpc(int id, String rawName)
	{
		// Warden phantoms share the demi-boss names, so IDs always win over names.
		for (ToaBossRoom room : values())
		{
			if (room != NONE && room.containsNpc(id))
			{
				return room;
			}
		}

		if (rawName == null)
		{
			return NONE;
		}
		final String name = rawName.replaceAll("<[^>]*>", "").trim().toLowerCase();
		if (name.contains("warden") || name.endsWith("phantom"))
		{
			return WARDENS;
		}
		if (name.equals("akkha") || name.equals("akkha's shadow"))
		{
			return AKKHA;
		}
		if (name.equals("ba-ba"))
		{
			return BABA;
		}
		if (name.equals("kephri"))
		{
			return KEPHRI;
		}
		if (name.equals("zebak") || name.equals("zebak's tail"))
		{
			return ZEBAK;
		}
		return NONE;
	}

	static ToaBossRoom fromRegions(int[] regions)
	{
		if (regions == null)
		{
			return NONE;
		}
		for (ToaBossRoom room : values())
		{
			for (int region : regions)
			{
				if (room.containsRegion(region))
				{
					return room;
				}
			}
		}
		return NONE;
	}
}
