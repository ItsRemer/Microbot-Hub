package net.runelite.client.plugins.microbot.dt2bosshelper;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class Dt2BossOverlay extends OverlayPanel
{
	private final Dt2BossHelperPlugin plugin;
	private final Dt2BossHelperConfig config;

	@Inject
	Dt2BossOverlay(Dt2BossHelperPlugin plugin, Dt2BossHelperConfig config)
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
		if (!config.showPanel() || !plugin.isEncounterActive())
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(300, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("DT2 Boss Helper v" + Dt2BossHelperPlugin.version)
			.color(config.awakenedMode() ? new Color(210, 80, 255) : Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Boss")
			.right(plugin.getBoss().getDisplayName())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Mode")
			.right(config.awakenedMode() ? "Awakened" : "Normal")
			.rightColor(config.awakenedMode() ? new Color(225, 120, 255) : Color.WHITE)
			.build());

		final Dt2PrayerStyle prayer = plugin.getRecommendedPrayer();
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
				.left("Last animation")
				.right(Integer.toString(plugin.getLastAnimation()))
				.build());
		}
		return super.render(graphics);
	}

	private static Color instructionColor(String instruction)
	{
		final String upper = instruction == null ? "" : instruction.toUpperCase();
		return upper.contains("MOVE") || upper.contains("HIDE") || upper.contains("DODGE")
			|| upper.contains("TENTACLE") || upper.contains("SPIKE") || upper.contains("GAZE")
			? new Color(255, 120, 80) : Color.WHITE;
	}
}
