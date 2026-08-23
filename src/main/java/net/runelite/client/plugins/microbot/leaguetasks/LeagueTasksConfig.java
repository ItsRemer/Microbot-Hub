package net.runelite.client.plugins.microbot.leaguetasks;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigInformation;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(LeagueTasksConfig.GROUP)
@ConfigInformation(
	"<b>Near-Reality League Tasks</b><br />"
		+ "Reads the live task database and completion bitset.<br />"
		+ "Automation begins with a small, verified safe-task set.<br />"
		+ "Manual Near-Reality teleports are recorded and coordinate-verified for reuse.")
public interface LeagueTasksConfig extends Config
{
	String GROUP = "nr-league-tasks";

	@ConfigSection(
		name = "Task engine",
		description = "League task scanning and automation",
		position = 0)
	String taskSection = "taskEngine";

	@ConfigSection(
		name = "Near-Reality teleports",
		description = "Learn reusable routes from the custom teleport interface",
		position = 1)
	String teleportSection = "teleports";

	@ConfigItem(
		keyName = "enableAutomation",
		name = "Enable automation",
		description = "Attempt only implemented tasks after completion tracking is verified",
		position = 0,
		section = taskSection)
	default boolean enableAutomation()
	{
		return false;
	}

	@ConfigItem(
		keyName = "allowEquipTasks",
		name = "Allow equip tasks",
		description = "Equip a required item when it is already in the inventory",
		position = 1,
		section = taskSection)
	default boolean allowEquipTasks()
	{
		return false;
	}

	@ConfigItem(
		keyName = "exportTaskSnapshot",
		name = "Export task snapshot",
		description = "Write current task metadata and completion state to the Near-Reality diagnostics folder",
		position = 3,
		section = taskSection)
	default boolean exportTaskSnapshot()
	{
		return true;
	}

	@ConfigItem(
		keyName = "allowShopPurchases",
		name = "Allow shop purchases",
		description = "Buy task requirements from the approved Universal Shop tabs only",
		position = 2,
		section = taskSection)
	default boolean allowShopPurchases()
	{
		return true;
	}

	@ConfigItem(
		keyName = "recordTeleports",
		name = "Learn manual teleports",
		description = "Record manual teleport-interface actions and save a route only after arrival is verified",
		position = 0,
		section = teleportSection)
	default boolean recordTeleports()
	{
		return true;
	}

	@ConfigItem(
		keyName = "discoverAllTeleports",
		name = "Discover all teleports",
		description = "Run one automatic pass through every available teleport, including potentially dangerous destinations",
		position = 1,
		section = teleportSection)
	default boolean discoverAllTeleports()
	{
		return false;
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Show task and teleport recorder status",
		position = 3,
		section = taskSection)
	default boolean showOverlay()
	{
		return true;
	}
}
