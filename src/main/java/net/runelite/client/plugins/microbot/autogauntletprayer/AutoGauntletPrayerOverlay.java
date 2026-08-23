package net.runelite.client.plugins.microbot.autogauntletprayer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public class AutoGauntletPrayerOverlay extends OverlayPanel
{
	private final AutoGauntletPrayerPlugin plugin;
	private final AutoGauntletPrayerConfig config;

	@Inject
	AutoGauntletPrayerOverlay(AutoGauntletPrayerPlugin plugin, AutoGauntletPrayerConfig config)
	{
		this.plugin = plugin;
		this.config = config;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showOverlay())
		{
			return null;
		}

		panelComponent.getChildren().add(TitleComponent.builder()
			.text("Corrupted Gauntlet")
			.color(Color.CYAN)
			.build());
		panelComponent.getChildren().add(line("State", plugin.getStatus()));
		panelComponent.getChildren().add(line("Prayer", plugin.getPrayerStatus()));
		panelComponent.getChildren().add(line("Weapon", plugin.getWeaponStatus()));
		panelComponent.getChildren().add(line("Hazards", plugin.getHazardStatus()));
		return super.render(graphics);
	}

	private static LineComponent line(String left, String right)
	{
		return LineComponent.builder().left(left).right(right).build();
	}
}
