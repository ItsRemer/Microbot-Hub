package net.runelite.client.plugins.microbot.toahelper;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

public class ToaSceneOverlay extends Overlay
{
	private final Client client;
	private final ToaHelperPlugin plugin;
	private final ToaHelperConfig config;

	@Inject
	ToaSceneOverlay(Client client, ToaHelperPlugin plugin, ToaHelperConfig config)
	{
		this.client = client;
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
		setPriority(OverlayPriority.HIGHEST);
		setNaughty();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showScene() || !plugin.shouldShowPanel())
		{
			return null;
		}

		final Stroke previousStroke = graphics.getStroke();
		try
		{
			for (ToaSceneMarker marker : plugin.getSceneMarkers())
			{
				renderMarker(graphics, marker);
			}
		}
		finally
		{
			graphics.setStroke(previousStroke);
		}
		return null;
	}

	private void renderMarker(Graphics2D graphics, ToaSceneMarker marker)
	{
		final Polygon polygon = marker.getSizeX() <= 1 && marker.getSizeY() <= 1
			? Perspective.getCanvasTilePoly(client, marker.getLocation())
			: Perspective.getCanvasTileAreaPoly(client, marker.getLocation(),
				marker.getSizeX(), marker.getSizeY(), -1, 0);
		if (polygon != null)
		{
			final Color color = marker.getColor();
			graphics.setStroke(new BasicStroke(3));
			graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 220));
			graphics.draw(polygon);
			graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 65));
			graphics.fill(polygon);
		}

		final Point point = Perspective.getCanvasTextLocation(client, graphics, marker.getLocation(), marker.getLabel(), 0);
		if (point != null)
		{
			graphics.setColor(Color.BLACK);
			graphics.drawString(marker.getLabel(), point.getX() + 1, point.getY() + 1);
			graphics.setColor(marker.getColor());
			graphics.drawString(marker.getLabel(), point.getX(), point.getY());
		}
	}
}
