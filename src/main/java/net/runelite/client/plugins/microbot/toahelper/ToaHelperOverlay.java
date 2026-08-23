package net.runelite.client.plugins.microbot.toahelper;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class ToaHelperOverlay extends OverlayPanel
{
	private final ToaHelperPlugin plugin;
	private final ToaHelperConfig config;

	@Inject
	ToaHelperOverlay(ToaHelperPlugin plugin, ToaHelperConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		setLayer(OverlayLayer.ALWAYS_ON_TOP);
		setNaughty();
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showPanel() || !plugin.shouldShowPanel())
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(285, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("TOA Boss Helper v" + ToaHelperPlugin.version)
			.color(Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Room")
			.right(plugin.getRoom().getDisplayName())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Phase")
			.right(plugin.getPhase())
			.build());

		final ToaPrayerStyle prayer = plugin.getRecommendedPrayer();
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Prayer")
			.right(prayer.getDisplayName())
			.rightColor(prayer.getColor())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Active")
			.right(plugin.getActivePrayer())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Source")
			.right(plugin.getRecommendationSource())
			.build());

		if (config.showProjectileTicks() && plugin.getIncomingTicks() >= 0)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Incoming")
				.right(plugin.getIncomingLabel() + " · " + plugin.getIncomingTicks() + "t")
				.build());
		}

		panelComponent.getChildren().add(LineComponent.builder()
			.left(plugin.getInstruction())
			.leftColor(instructionColor(plugin.getInstruction()))
			.build());

		if (config.diagnosticLogging())
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Animation")
				.right(Integer.toString(plugin.getLastAnimation()))
				.build());
		}
		return super.render(graphics);
	}

	private static Color instructionColor(String instruction)
	{
		final String upper = instruction == null ? "" : instruction.toUpperCase();
		return upper.contains("SLAM") || upper.contains("DUNG") || upper.contains("ROAR")
			|| upper.contains("ROCK") || upper.contains("WAVE") || upper.contains("GAP")
			? new Color(255, 120, 80) : Color.WHITE;
	}
}
