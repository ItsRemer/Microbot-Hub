package net.runelite.client.plugins.microbot.inferno;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class InfernoPrayerOverlay extends OverlayPanel
{
	private final InfernoPrayerPlugin plugin;
	private final InfernoPrayerConfig config;

	@Inject
	InfernoPrayerOverlay(InfernoPrayerPlugin plugin, InfernoPrayerConfig config)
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

		panelComponent.setPreferredSize(new Dimension(245, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("Inferno Prayer v" + InfernoPrayerPlugin.version)
			.color(Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Stage")
			.right(plugin.getStage().getDisplayName())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Jads alive")
			.right(Integer.toString(plugin.getJadCount()))
			.build());

		final InfernoPrayerStyle threat = plugin.getLastThreat();
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Action")
			.right(threat.getDisplayName())
			.rightColor(threat.getColor())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Source")
			.right(plugin.getLastSource())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Active prayer")
			.right(plugin.getActiveProtectionPrayer())
			.build());

		if (plugin.getStage() == InfernoStage.ZUK)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Zuk hit: SHIELD (prayer cannot block)")
				.leftColor(Color.ORANGE)
				.build());
		}

		return super.render(graphics);
	}
}
