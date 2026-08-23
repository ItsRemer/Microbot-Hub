package net.runelite.client.plugins.microbot.zulrah.constants;

import net.runelite.api.coords.LocalPoint;

public enum ZulrahLocation
{
	NORTH(6720, 7616),
	EAST(8000, 7360),
	SOUTH(6720, 6208),
	WEST(5440, 7360);

	private static volatile LocalPoint northAnchor;
	private final int localX;
	private final int localY;

	public LocalPoint toLocalPoint()
	{
		return translate(this.localX, this.localY);
	}

	/**
	 * Calibrates all Zulrah and stand locations from the guaranteed north spawn
	 * at the start of an encounter. Private servers can host the arena at a
	 * different scene offset or in a non-top-level world view.
	 */
	public static void calibrate(final LocalPoint initialNorthLocation)
	{
		northAnchor = initialNorthLocation;
	}

	public static void resetCalibration()
	{
		northAnchor = null;
	}

	public static LocalPoint translate(final int standardLocalX, final int standardLocalY)
	{
		final LocalPoint anchor = northAnchor;
		if (anchor == null)
		{
			return new LocalPoint(standardLocalX, standardLocalY);
		}

		return anchor.plus(standardLocalX - NORTH.localX, standardLocalY - NORTH.localY);
	}

	public static ZulrahLocation valueOf(final LocalPoint localPoint)
	{
		if (localPoint == null)
		{
			return null;
		}

		for (final ZulrahLocation loc : values())
		{
			final LocalPoint expected = loc.toLocalPoint();
			if (expected.getX() == localPoint.getX() && expected.getY() == localPoint.getY())
			{
				return loc;
			}
		}
		return null;
	}

	private ZulrahLocation(final int localX, final int localY)
	{
		this.localX = localX;
		this.localY = localY;
	}
}
