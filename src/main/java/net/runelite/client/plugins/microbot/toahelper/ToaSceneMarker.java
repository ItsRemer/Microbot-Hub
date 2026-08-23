package net.runelite.client.plugins.microbot.toahelper;

import java.awt.Color;
import net.runelite.api.coords.LocalPoint;

final class ToaSceneMarker
{
	private final LocalPoint location;
	private final String label;
	private final Color color;
	private final int size;

	ToaSceneMarker(LocalPoint location, String label, Color color, int size)
	{
		this.location = location;
		this.label = label;
		this.color = color;
		this.size = size;
	}

	LocalPoint getLocation()
	{
		return location;
	}

	String getLabel()
	{
		return label;
	}

	Color getColor()
	{
		return color;
	}

	int getSize()
	{
		return size;
	}
}
