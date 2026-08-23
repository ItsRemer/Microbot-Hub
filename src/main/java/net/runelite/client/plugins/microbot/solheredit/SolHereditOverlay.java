package net.runelite.client.plugins.microbot.solheredit;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class SolHereditOverlay extends OverlayPanel
{
	private final SolHereditPlugin plugin;
	private final SolHereditConfig config;

	@Inject
	SolHereditOverlay(SolHereditPlugin plugin, SolHereditConfig config)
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
		if (!config.showPanel() || plugin.getSol() == null)
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(230, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("Sol Helper v" + SolHereditPlugin.version)
			.color(Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Attack")
			.right(plugin.getCurrentAttack().getDisplayName())
			.rightColor(plugin.getCurrentAttack().isRegular() ? Color.YELLOW : Color.WHITE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left(plugin.getGuidanceText())
			.leftColor(plugin.getCurrentAttack() == SolAttack.GRAPPLE ? Color.RED : Color.GREEN)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Safe tiles")
			.right(Integer.toString(plugin.getGuidanceTiles().size()))
			.build());

		if (plugin.getTripleTicksElapsed() >= 0)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Triple tick")
				.right(Integer.toString(plugin.getTripleTicksElapsed()))
				.build());
		}

		if (config.showAnimationId())
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Animation")
				.right(Integer.toString(plugin.getLastAnimation()))
				.build());
		}
		return super.render(graphics);
	}
}
