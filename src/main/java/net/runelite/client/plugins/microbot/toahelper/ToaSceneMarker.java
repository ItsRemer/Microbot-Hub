package net.runelite.client.plugins.microbot.toahelper;

import java.awt.Color;
import net.runelite.api.coords.LocalPoint;

final class ToaSceneMarker
{
	private final LocalPoint location;
	private final String label;
	private final Color color;
	private final int sizeX;
	private final int sizeY;

	ToaSceneMarker(LocalPoint location, String label, Color color, int size)
	{
		this(location, label, color, size, size);
	}

	ToaSceneMarker(LocalPoint location, String label, Color color, int sizeX, int sizeY)
	{
		this.location = location;
		this.label = label;
		this.color = color;
		this.sizeX = sizeX;
		this.sizeY = sizeY;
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

	int getSizeX()
	{
		return sizeX;
	}

	int getSizeY()
	{
		return sizeY;
	}
}
