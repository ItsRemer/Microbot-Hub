package net.runelite.client.plugins.microbot.leaguetasks;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportService;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

public final class LeagueTasksOverlay extends OverlayPanel
{
	private final LeagueTasksConfig config;
	private final LeagueTaskService taskService;
	private final LeagueTaskScript taskScript;

	@Inject
	LeagueTasksOverlay(
		LeagueTasksPlugin plugin,
		LeagueTasksConfig config,
		LeagueTaskService taskService,
		LeagueTaskScript taskScript)
	{
		super(plugin);
		this.config = config;
		this.taskService = taskService;
		this.taskScript = taskScript;
		setPosition(OverlayPosition.TOP_LEFT);
		setSnappable(true);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showOverlay())
		{
			return null;
		}

		panelComponent.getChildren().add(TitleComponent.builder()
			.text("NR League Tasks")
			.color(new Color(0x00FF66))
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Active tasks")
			.right(taskService.getCompletedCount() + "/" + taskService.getTasks().size())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Stored complete")
			.right(taskService.getStoredCompletedCount()
				+ "/" + taskService.getExpectedCompletedCount())
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Task catalog")
			.right(taskService.isCatalogSelectionVerified() ? "Verified" : taskService.getCatalogSource())
			.rightColor(taskService.isCatalogSelectionVerified() ? Color.GREEN : Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("League points")
			.right(Integer.toString(taskService.getPoints()))
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Completion map")
			.right(taskService.isCompletionMappingVerified() ? "Verified" : "Needs task menu")
			.rightColor(taskService.isCompletionMappingVerified() ? Color.GREEN : Color.ORANGE)
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Automation")
			.right(config.enableAutomation() ? taskScript.getStatus() : "Off")
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Known teleports")
			.right(Integer.toString(NearRealityTeleportService.getKnownDestinationNames().size()))
			.build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Teleport recorder")
			.right(NearRealityTeleportService.isCatalogDiscoveryActive()
				? NearRealityTeleportService.getCatalogDiscoveryStatus()
				: NearRealityTeleportService.isRecording() ? "Recording" : "Ready")
			.rightColor(NearRealityTeleportService.isCatalogDiscoveryActive()
				|| NearRealityTeleportService.isRecording() ? Color.YELLOW : Color.LIGHT_GRAY)
			.build());
		return super.render(graphics);
	}
}
