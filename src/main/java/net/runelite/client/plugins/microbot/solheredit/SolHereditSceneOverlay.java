package net.runelite.client.plugins.microbot.solheredit;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Stroke;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SolHereditSceneOverlay extends Overlay
{
	private static final Logger log = LoggerFactory.getLogger(SolHereditSceneOverlay.class);

	private final Client client;
	private final SolHereditPlugin plugin;
	private final SolHereditConfig config;
	private int lastDiagnosticTick = -1;

	@Inject
	SolHereditSceneOverlay(Client client, SolHereditPlugin plugin, SolHereditConfig config)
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
		final NPC sol = plugin.getSol();
		if (sol == null)
		{
			return null;
		}

		final List<LocalPoint> safeTiles = config.showSafeTiles()
			? plugin.getGuidanceTiles()
			: java.util.Collections.emptyList();
		final Stroke previousStroke = graphics.getStroke();
		int safePolygons = 0;
		try
		{
			if (!safeTiles.isEmpty())
			{
				safePolygons = renderSafeTiles(graphics, safeTiles);
			}
			if (config.highlightSolarflare())
			{
				renderSolarflares(graphics, plugin.getSolarflares());
			}
		}
		finally
		{
			graphics.setStroke(previousStroke);
		}

		final int tick = client.getTickCount();
		if (config.diagnosticLogging() && tick != lastDiagnosticTick)
		{
			lastDiagnosticTick = tick;
			log.info("[SolHereditTrace] tick={} OVERLAY layer=ABOVE_SCENE showSafe={} tiles={} polygons={} worldView={}",
				tick, config.showSafeTiles(), safeTiles.size(), safePolygons,
				sol.getWorldView() == null ? null : sol.getWorldView().getId());
		}

		if (!safeTiles.isEmpty() && safePolygons == 0)
		{
			renderProjectionWarning(graphics, safeTiles.size());
		}
		return null;
	}

	private int renderSafeTiles(Graphics2D graphics, List<LocalPoint> tiles)
	{
		final Color color = config.safeTileColor();
		int polygons = 0;
		for (LocalPoint localPoint : tiles)
		{
			final Polygon polygon = Perspective.getCanvasTilePoly(client, localPoint);
			if (polygon != null)
			{
				polygons++;
				graphics.setStroke(new BasicStroke(4));
				graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 220));
				graphics.draw(polygon);
				graphics.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 120));
				graphics.fill(polygon);
			}

			final Point textLocation = Perspective.getCanvasTextLocation(client, graphics, localPoint, "SAFE", 0);
			if (textLocation != null)
			{
				graphics.setColor(Color.BLACK);
				graphics.drawString("SAFE", textLocation.getX() + 1, textLocation.getY() + 1);
				graphics.setColor(Color.WHITE);
				graphics.drawString("SAFE", textLocation.getX(), textLocation.getY());
			}
		}
		return polygons;
	}

	private void renderProjectionWarning(Graphics2D graphics, int tileCount)
	{
		final String warning = "SOL OVERLAY: " + tileCount + " safe tiles, projection failed";
		final int x = Math.max(10, client.getViewportXOffset() + 20);
		final int y = Math.max(30, client.getViewportYOffset() + 35);
		graphics.setColor(new Color(0, 0, 0, 210));
		graphics.fillRect(x - 6, y - 18, graphics.getFontMetrics().stringWidth(warning) + 12, 24);
		graphics.setColor(Color.MAGENTA);
		graphics.drawString(warning, x, y);
	}

	private void renderSolarflares(Graphics2D graphics, List<NPC> flares)
	{
		for (NPC flare : flares)
		{
			final Polygon polygon = Perspective.getCanvasTileAreaPoly(client, flare.getLocalLocation(), 1);
			if (polygon == null)
			{
				continue;
			}
			graphics.setStroke(new BasicStroke(3));
			graphics.setColor(new Color(255, 40, 40, 220));
			graphics.draw(polygon);
			graphics.setColor(new Color(255, 40, 40, 70));
			graphics.fill(polygon);
		}
	}
}
