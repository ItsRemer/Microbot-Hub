package net.runelite.client.plugins.microbot.leaguetasks;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.GameObject;
import net.runelite.api.MenuAction;
import net.runelite.api.Skill;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.ComponentID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportService;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportResult;
import net.runelite.client.plugins.microbot.shortestpath.ShortestPathPlugin;
import net.runelite.client.plugins.microbot.shortestpath.Transport;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.bank.enums.BankLocation;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.gameobject.Rs2GameObject;
import net.runelite.client.plugins.microbot.util.grounditem.Rs2GroundItem;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.magic.Rs2Magic;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.magic.Rs2Spellbook;
import net.runelite.client.plugins.microbot.util.npc.Rs2Npc;
import net.runelite.client.plugins.microbot.util.npc.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.tabs.Rs2Tab;
import net.runelite.client.plugins.microbot.util.tile.Rs2Tile;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;
import net.runelite.client.plugins.skillcalculator.skills.MagicAction;

@Slf4j
public final class LeagueTaskScript extends Script
{
	private static final long ACTION_COOLDOWN_MS = 600;
	private static final long LOOP_DELAY_MS = 250;
	private static final long RETRY_BACKOFF_MS = 60_000;
	private static final int MAX_ATTEMPTS_PER_TASK = 2;
	private static final int WORK_DESTINATION_RADIUS = 48;
	private static final int FREMENNIK_STRANGE_FLOOR_OBJECT_ID = 16544;
	private static final int NR_FREMENNIK_SHORTCUT_AGILITY_LEVEL = 81;
	private static final String PREFERRED_COOKING_DESTINATION =
		"Thieving: Rogues' Den";
	private static final WorldPoint DRAYNOR_FISHING_SPOT =
		new WorldPoint(3086, 3231, 0);
	private static final WorldPoint CATHERBY_BIG_NET_SPOT =
		new WorldPoint(2838, 3431, 0);
	private static final WorldPoint LUMBRIDGE_FLY_FISHING_SPOT =
		new WorldPoint(3238, 3241, 0);
	private static final WorldPoint KARAMBWANJI_SPOT =
		new WorldPoint(2791, 3019, 0);
	private static final WorldPoint MASTER_FARMER_SPOT =
		new WorldPoint(3081, 3250, 0);
	private static final WorldPoint AL_KHARID_TANNER =
		new WorldPoint(3274, 3191, 0);
	private static final WorldPoint EDGEVILLE_UNICORN_SPOT =
		new WorldPoint(3084, 3454, 0);
	private static final WorldPoint LEAGUE_HOME_FURNACE =
		new WorldPoint(3108, 3495, 0);
	private static final WorldPoint LEAGUE_HOME_SPINNING_WHEEL =
		new WorldPoint(3077, 3517, 0);
	private static final WorldPoint LEAGUE_HOME_BAKERY_STALL =
		new WorldPoint(3078, 3483, 0);
	private static final WorldPoint LEAGUE_HOME_FLAX =
		new WorldPoint(3073, 3509, 0);
	private static final WorldPoint FELDIP_CRIMSON_SWIFT_AREA =
		new WorldPoint(2594, 2899, 0);
	private static final WorldPoint FELDIP_TROPICAL_WAGTAIL_SEARCH_AREA =
		new WorldPoint(2557, 2912, 0);
	private static final WorldPoint RELLEKKA_BIRD_HUNTER_AREA =
		new WorldPoint(2724, 3773, 0);
	private static final WorldPoint BRIMSTAIL_CAVE_ENTRANCE =
		new WorldPoint(2403, 3419, 0);
	private static final WorldPoint BRIMSTAIL_CAVE_INTERIOR =
		new WorldPoint(2409, 9817, 0);
	private static final WorldPoint MORTTON_SNAIL_AREA =
		new WorldPoint(3445, 3284, 0);
	private static final WorldPoint STANKERS_AREA =
		new WorldPoint(2576, 3464, 0);
	private static final WorldPoint VARROCK_DUMMY_AREA =
		new WorldPoint(3252, 3431, 0);
	private static final WorldPoint PORT_SARIM_MASTER_AREA =
		new WorldPoint(3045, 3190, 0);
	private static final WorldPoint ELIDINIS_STATUETTE_AREA =
		new WorldPoint(3427, 2930, 0);
	private static final WorldPoint CITHAREDE_ABBEY_CABBAGE =
		new WorldPoint(3406, 2801, 0);
	private static final WorldPoint ARDOUGNE_KNIGHT_AREA =
		new WorldPoint(2662, 3305, 0);
	private static final WorldPoint GNOME_CHILD_AREA =
		new WorldPoint(2465, 3496, 0);
	private static final int[] PICKPOCKET_COIN_POUCH_IDS = {
		ItemID.PICKPOCKET_COIN_POUCH_BANDIT2,
		ItemID.PICKPOCKET_COIN_POUCH_DESERTBANDIT,
		ItemID.PICKPOCKET_COIN_POUCH_KNIGHT,
		ItemID.PICKPOCKET_COIN_POUCH_BANDIT,
		ItemID.PICKPOCKET_COIN_POUCH_GNOME,
		ItemID.PICKPOCKET_COIN_POUCH_ELF,
		ItemID.PICKPOCKET_COIN_POUCH_VYRE
	};
	private static final int[] SNELM_SHELL_IDS = {
		ItemID.SHELLROUND_SWAMP,
		ItemID.SHELLROUND_RED_BLACK,
		ItemID.SHELLROUND_YELLOW,
		ItemID.SHELLROUND_BLUE,
		ItemID.SHELLROUND_ORANGE,
		ItemID.SHELLPOINT_SWAMP,
		ItemID.SHELLPOINT_RED_BLACK,
		ItemID.SHELLPOINT_YELLOW,
		ItemID.SHELLPOINT_BLUE
	};
	private static final int[] SNELM_IDS = {
		ItemID.SNELM_ROUND_SWAMP,
		ItemID.SNELM_ROUND_RED_BLACK,
		ItemID.SNELM_ROUND_YELLOW,
		ItemID.SNELM_ROUND_BLUE,
		ItemID.SNELM_ROUND_ORANGE,
		ItemID.SNELM_POINT_SWAMP,
		ItemID.SNELM_POINT_RED_BLACK,
		ItemID.SNELM_POINT_YELLOW,
		ItemID.SNELM_POINT_BLUE
	};
	private static final int[] BIRD_TRAP_FULL_IDS = {
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_COLOURED,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_JUNGLE,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_POLAR,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_DESERT,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_WOODLAND
	};
	private static final int[] BIRD_TRAP_STATE_IDS = {
		ObjectID.HUNTING_OJIBWAY_TRAP_BROKEN,
		ObjectID.HUNTING_OJIBWAY_TRAP,
		ObjectID.HUNTING_OJIBWAY_TRAP_FAILING,
		ObjectID.HUNTING_OJIBWAY_TRAP_TRAPPING_COLOURED,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_COLOURED,
		ObjectID.HUNTING_OJIBWAY_TRAP_TRAPPING_JUNGLE,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_JUNGLE,
		ObjectID.HUNTING_OJIBWAY_TRAP_TRAPPING_POLAR,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_POLAR,
		ObjectID.HUNTING_OJIBWAY_TRAP_TRAPPING_DESERT,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_DESERT,
		ObjectID.HUNTING_OJIBWAY_TRAP_TRAPPING_WOODLAND,
		ObjectID.HUNTING_OJIBWAY_TRAP_FULL_WOODLAND
	};
	private static final int[][] BIRD_TRAP_PLACEMENT_OFFSETS = {
		{0, 0},
		{2, 0},
		{0, 2},
		{-2, 0},
		{0, -2},
		{2, 2},
		{-2, 2},
		{2, -2},
		{-2, -2}
	};
	private static final int[] BIRD_HUNTER_DISPOSABLE_ITEMS = {
		ItemID.SPIT_RAW_BIRD_MEAT,
		ItemID.BONES
	};
	private static final String[] FARMING_PATCH_DESTINATIONS = {
		"Farming: Catherby Herb Patch",
		"Farming: Falador Herb Patch",
		"Farming: Ardougne Herb Patch"
	};
	private static final Map<String, DirectTask> DIRECT_TELEPORT_TASKS =
		buildDirectTeleportTasks();
	private static final Map<String, BankTask> BANK_TASKS = buildBankTasks();
	private static final Map<String, CombatTask> COMBAT_TASKS = buildCombatTasks();
	private static final Map<String, ShopTask> SHOP_TASKS = buildShopTasks();
	private static final Set<String> SERVER_DISABLED_TASKS =
		Collections.singleton("receive a gift from arnold");

	private final LeagueTasksConfig config;
	private final LeagueTaskService taskService;
	private final ChatMessageManager chatMessageManager;
	private final Map<Integer, Integer> attempts = new HashMap<>();
	private final Map<Integer, Long> retryAfter = new HashMap<>();
	private final Set<Integer> successfulThisSession = new HashSet<>();
	private final Map<Integer, Integer> combatKillProgress = new HashMap<>();
	private final Map<Integer, Integer> bankItemQuantities = new HashMap<>();
	private volatile String status = "Scanner ready";
	private volatile boolean bankSnapshotLoaded;
	private long lastActionAt;
	private long lastIdleDiagnosticsAt;
	private boolean teleportDiscoveryAttempted;
	private int lastAnnouncedTaskTrackingId = -1;
	private int activeCombatTrackingId = -1;
	private boolean serverTransportRequirementsPatched;

	@Inject
	LeagueTaskScript(
		LeagueTasksConfig config,
		LeagueTaskService taskService,
		ChatMessageManager chatMessageManager)
	{
		this.config = config;
		this.taskService = taskService;
		this.chatMessageManager = chatMessageManager;
	}

	public boolean start()
	{
		mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(
			this::executeSafely, 0, LOOP_DELAY_MS, TimeUnit.MILLISECONDS);
		return true;
	}

	public String getStatus()
	{
		return status;
	}

	private void executeSafely()
	{
		try
		{
			execute();
		}
		catch (RuntimeException ex)
		{
			setStatus("Paused after error");
			log.warn("League task automation step failed", ex);
		}
	}

	private void execute()
	{
		if (!super.run())
		{
			setStatus("Waiting for client");
			return;
		}
		if (!Microbot.isLoggedIn())
		{
			setStatus("Waiting for login");
			return;
		}
		if (config.discoverAllTeleports() && !teleportDiscoveryAttempted)
		{
			teleportDiscoveryAttempted = true;
			setStatus("Cataloging teleports");
			boolean completed = NearRealityTeleportService.discoverAllTeleports();
			setStatus(completed
				? NearRealityTeleportService.getCatalogDiscoveryStatus()
				: "Teleport crawl: " + NearRealityTeleportService.getCatalogDiscoveryStatus());
			return;
		}
		if (NearRealityTeleportService.isCatalogDiscoveryActive())
		{
			setStatus(NearRealityTeleportService.getCatalogDiscoveryStatus());
			return;
		}
		if (!config.enableAutomation())
		{
			setStatus(taskService.isCatalogLoaded() ? "Scanner ready" : "Waiting for task data");
			return;
		}
		if (!taskService.isLiveMenuVerified())
		{
			setStatus("Open League Tasks: All / All / All / Incomplete / All");
			return;
		}
		if (System.currentTimeMillis() - lastActionAt < ACTION_COOLDOWN_MS)
		{
			return;
		}
		if (!bankSnapshotLoaded)
		{
			boolean scanned = refreshBankSnapshot();
			lastActionAt = System.currentTimeMillis();
			if (!scanned)
			{
				setStatus("Unable to scan bank for ready tasks");
			}
			return;
		}

		LeagueTaskSnapshot candidate = findCandidate(taskService.getIncompleteTasks());
		if (candidate == null)
		{
			logIdleTaskCoverage(taskService.getIncompleteTasks());
			long retryAt = retryAfter.values().stream()
				.filter(value -> value > System.currentTimeMillis())
				.min(Long::compareTo)
				.orElse(0L);
			if (retryAt > 0)
			{
				setStatus("Waiting to retry implemented tasks");
			}
			else
			{
				setStatus("No implemented ready task");
			}
			return;
		}

		announceCurrentTask(candidate);
		setStatus("Running: " + candidate.getName());
		CombatTask candidateCombatTask =
			COMBAT_TASKS.get(normalize(candidate.getName()));
		boolean combatTaskActive = candidateCombatTask != null;
		if (combatTaskActive)
		{
			activeCombatTrackingId = candidate.getTrackingId();
		}
		boolean invoked = perform(candidate);
		if (invoked)
		{
			successfulThisSession.add(candidate.getTrackingId());
			attempts.remove(candidate.getTrackingId());
			retryAfter.remove(candidate.getTrackingId());
			combatKillProgress.remove(candidate.getTrackingId());
			if (activeCombatTrackingId == candidate.getTrackingId())
			{
				activeCombatTrackingId = -1;
			}
		}
		else if (combatTaskActive)
		{
			/*
			 * A temporary target, path, or attack failure must not teleport the
			 * player away to the next combat candidate. Keep this task active
			 * and retain any confirmed kills so the next cycle resumes it.
			 */
			attempts.remove(candidate.getTrackingId());
			retryAfter.remove(candidate.getTrackingId());
			log.info("League combat task retained after transient failure: '{}'",
				candidate.getName());
		}
		else
		{
			int attemptCount = attempts.merge(candidate.getTrackingId(), 1, Integer::sum);
			if (attemptCount >= MAX_ATTEMPTS_PER_TASK)
			{
				retryAfter.put(
					candidate.getTrackingId(),
					System.currentTimeMillis() + RETRY_BACKOFF_MS);
			}
		}
		lastActionAt = System.currentTimeMillis();
		setStatus((invoked ? "Attempted: " : "Could not complete: ") + candidate.getName());
		if (invoked)
		{
			log.info("League task handler completed action for '{}'", candidate.getName());
		}
		else
		{
			log.info("League task handler could not complete action for '{}'", candidate.getName());
		}
	}

	private LeagueTaskSnapshot findCandidate(List<LeagueTaskSnapshot> incomplete)
	{
		long now = System.currentTimeMillis();
		if (activeCombatTrackingId >= 0)
		{
			for (LeagueTaskSnapshot task : incomplete)
			{
				if (task.getTrackingId() == activeCombatTrackingId)
				{
					String activeName = normalize(task.getName());
					if (!SERVER_DISABLED_TASKS.contains(activeName)
						&& isCombatTaskReady(activeName))
					{
						return task;
					}
					break;
				}
			}
			combatKillProgress.remove(activeCombatTrackingId);
			activeCombatTrackingId = -1;
		}
		for (LeagueTaskSnapshot task : incomplete)
		{
			String name = normalize(task.getName());
			if (SERVER_DISABLED_TASKS.contains(name))
			{
				continue;
			}
			int trackingId = task.getTrackingId();
			if (successfulThisSession.contains(trackingId))
			{
				continue;
			}
			if (attempts.getOrDefault(trackingId, 0) >= MAX_ATTEMPTS_PER_TASK)
			{
				long retryAt = retryAfter.getOrDefault(trackingId, now);
				if (now < retryAt)
				{
					continue;
				}
				attempts.remove(trackingId);
				retryAfter.remove(trackingId);
			}
			if (name.equals("turn off your run")
				|| name.equals("eat an onion") && Rs2Inventory.hasItem("Onion")
				|| config.allowEquipTasks() && task.getEquipItemId() > 0
					&& Rs2Inventory.hasItem(task.getEquipItemId())
				|| isBasicSkillingTaskReady(name)
				|| isDirectTaskReady(name)
				|| isBankTaskReady(name)
				|| isCombatTaskReady(name)
				|| isShopTaskReady(name)
				|| isUtilityTaskReady(name))
			{
				return task;
			}
		}
		return null;
	}

	private void announceCurrentTask(LeagueTaskSnapshot task)
	{
		if (task == null || task.getTrackingId() == lastAnnouncedTaskTrackingId)
		{
			return;
		}
		lastAnnouncedTaskTrackingId = task.getTrackingId();
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(
				"<col=00ffff>[League Tasks]</col> Current task: "
					+ task.getName())
			.build());
	}

	private void logIdleTaskCoverage(List<LeagueTaskSnapshot> incomplete)
	{
		long now = System.currentTimeMillis();
		if (now - lastIdleDiagnosticsAt < 30_000)
		{
			return;
		}
		lastIdleDiagnosticsAt = now;

		List<String> implementedButBlocked = new ArrayList<>();
		List<String> unimplemented = new ArrayList<>();
		for (LeagueTaskSnapshot task : incomplete)
		{
			String name = normalize(task.getName());
			if (SERVER_DISABLED_TASKS.contains(name))
			{
				continue;
			}
			boolean implemented = name.equals("turn off your run")
				|| name.equals("eat an onion")
				|| isBasicSkillingTask(name)
				|| DIRECT_TELEPORT_TASKS.containsKey(name)
				|| BANK_TASKS.containsKey(name)
				|| COMBAT_TASKS.containsKey(name)
				|| SHOP_TASKS.containsKey(name)
				|| isUtilityTask(name)
				|| config.allowEquipTasks() && task.getEquipItemId() > 0;
			List<String> target = implemented
				? implementedButBlocked
				: unimplemented;
			if (target.size() < 12)
			{
				target.add(task.getName());
			}
		}
		log.info("League idle coverage: incomplete={} implementedBlockedSample={} "
				+ "unimplementedSample={}",
			incomplete.size(),
			implementedButBlocked,
			unimplemented);
	}

	private boolean perform(LeagueTaskSnapshot task)
	{
		String name = normalize(task.getName());
		if (SERVER_DISABLED_TASKS.contains(name))
		{
			return false;
		}
		if (name.equals("turn off your run"))
		{
			/*
			 * If run is already off, turn it on first so the second bounded
			 * attempt can actually perform the task instead of reporting a
			 * successful no-op.
			 */
			return Rs2Player.toggleRunEnergy(!Rs2Player.isRunEnabled());
		}
		if (name.equals("eat an onion"))
		{
			return Rs2Inventory.interact("Onion", "Eat");
		}
		if (config.allowEquipTasks() && task.getEquipItemId() > 0
			&& Rs2Inventory.hasItem(task.getEquipItemId()))
		{
			return Rs2Inventory.wear(task.getEquipItemId());
		}
		if (isBasicSkillingTask(name))
		{
			return performBasicSkillingTask(name);
		}

		DirectTask directTask = DIRECT_TELEPORT_TASKS.get(name);
		if (directTask != null)
		{
			return requirementsMet(directTask.skill, directTask.level)
				&& prepareRequiredEquipment(
					directTask.requiredItemName, directTask.requiredItemId)
				&& teleportTo(directTask.destination);
		}

		BankTask bankTask = BANK_TASKS.get(name);
		if (bankTask != null)
		{
			return performBankTask(bankTask);
		}

		CombatTask combatTask = COMBAT_TASKS.get(name);
		if (combatTask != null)
		{
			return performCombatTask(combatTask, task.getTrackingId());
		}

		ShopTask shopTask = SHOP_TASKS.get(name);
		if (shopTask != null)
		{
			return performShopTask(shopTask);
		}
		if (isUtilityTask(name))
		{
			return performUtilityTask(name);
		}

		return false;
	}

	private boolean teleportTo(String destination)
	{
		if (Rs2Bank.isOpen())
		{
			Rs2Bank.closeBank();
			sleep(400);
		}
		setStatus("Teleporting: " + destination);
		NearRealityTeleportResult result =
			NearRealityTeleportService.teleport(destination, 12_000);
		log.info("League task teleport '{}' result={}", destination, result);
		if (result.isSuccess())
		{
			// Region-entry tasks are awarded asynchronously after arrival.
			sleep(1_200);
		}
		return result.isSuccess();
	}

	private boolean travelTo(String destination)
	{
		WorldPoint current = Rs2Player.getWorldLocation();
		WorldPoint arrival = NearRealityTeleportService.getArrival(destination).orElse(null);
		if (current != null
			&& arrival != null
			&& current.getPlane() == arrival.getPlane()
			&& current.distanceTo2D(arrival) <= WORK_DESTINATION_RADIUS)
		{
			log.info("League task travel skipped: already near '{}' player={} arrival={}",
				destination, current, arrival);
			return true;
		}
		return teleportTo(destination);
	}

	private boolean performBankTask(BankTask task)
	{
		if (!travelTo(task.destination))
		{
			return false;
		}

		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.getPlane() != task.bankTile.getPlane()
			|| current.distanceTo2D(task.bankTile) > 6)
		{
			setStatus("Walking to bank: " + task.destination);
			boolean arrived = Rs2Walker.walkTo(task.bankTile, 4);
			current = Rs2Player.getWorldLocation();
			if (!arrived && (current == null
				|| current.getPlane() != task.bankTile.getPlane()
				|| current.distanceTo2D(task.bankTile) > 6))
			{
				log.info("League bank walk failed destination='{}' target={} player={}",
					task.destination, task.bankTile, current);
				return false;
			}
		}

		setStatus("Opening bank: " + task.destination);
		boolean opened = Rs2Bank.openBank();
		log.info("League bank interaction destination='{}' target={} player={} opened={}",
			task.destination, task.bankTile, Rs2Player.getWorldLocation(), opened);
		if (opened)
		{
			captureOpenBankSnapshot();
			// Leave enough time for the server task trigger before closing the interface.
			sleep(1_200);
			Rs2Bank.closeBank();
		}
		return opened;
	}

	private boolean performCombatTask(CombatTask task, int trackingId)
	{
		// These handlers intentionally cover only low-risk, non-Wilderness targets.
		if (Rs2Player.getHealthPercentage() > 0 && Rs2Player.getHealthPercentage() < 35)
		{
			log.info("Skipping combat task at {} because health is {}%",
				task.destination, Math.round(Rs2Player.getHealthPercentage()));
			return false;
		}
		if (!requirementsMet(task.skill, task.level)
			|| !prepareRequiredEquipment(task.requiredItemName, task.requiredItemId))
		{
			return false;
		}
		applyNearRealityTransportRequirements();
		if (!travelTo(task.destination))
		{
			return false;
		}
		for (WorldPoint waypoint : task.waypoints)
		{
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current != null
				&& current.getPlane() == waypoint.getPlane()
				&& current.distanceTo2D(waypoint) <= 8)
			{
				continue;
			}
			setStatus("Walking safe route to: " + task.npcNames[0]);
			boolean walked = Rs2Walker.walkTo(waypoint, 5);
			current = Rs2Player.getWorldLocation();
			if (!walked && (current == null
				|| current.getPlane() != waypoint.getPlane()
				|| current.distanceTo2D(waypoint) > 8))
			{
				log.info("League combat waypoint failed destination='{}' "
						+ "npc={} waypoint={} player={}",
					task.destination, task.npcNames[0], waypoint, current);
				return false;
			}
		}
		if (task.targetTile != null)
		{
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.getPlane() != task.targetTile.getPlane()
				|| current.distanceTo2D(task.targetTile) > 12)
			{
				setStatus("Walking to: " + task.npcNames[0]);
				boolean walked = Rs2Walker.walkTo(task.targetTile, 6);
				current = Rs2Player.getWorldLocation();
				if (!walked && (current == null
					|| current.getPlane() != task.targetTile.getPlane()
					|| current.distanceTo2D(task.targetTile) > 12))
				{
					return false;
				}
			}
		}

		int completedKills = Math.min(
			combatKillProgress.getOrDefault(trackingId, 0),
			task.killCount);
		for (int kill = completedKills + 1; kill <= task.killCount; kill++)
		{
			setStatus("Attacking: " + task.npcNames[0]
				+ (task.killCount > 1 ? " " + kill + "/" + task.killCount : ""));
			if (!defeatCombatTarget(task))
			{
				return false;
			}
			combatKillProgress.put(trackingId, kill);
			log.info("League combat progress: destination={} npc={} kills={}/{}",
				task.destination, task.npcNames[0], kill, task.killCount);
			sleep(600);
		}
		return true;
	}

	private boolean defeatCombatTarget(CombatTask task)
	{
		long acquisitionDeadline = System.currentTimeMillis()
			+ Math.max(30_000L, task.timeoutMs);

		while (combatAutomationActive()
			&& System.currentTimeMillis() < acquisitionDeadline)
		{
			Rs2NpcModel npc = findEngagedNpc(task.npcNames);
			if (npc != null)
			{
				setStatus("Fighting: " + task.npcNames[0]);
				if (waitForCombatTarget(npc))
				{
					return true;
				}
				continue;
			}

			/*
			 * Rs2Npc.attack deliberately rejects calls while the player is in
			 * combat. Wait out an existing fight instead of interpreting that
			 * guard as a task failure.
			 */
			if (Rs2Combat.inCombat())
			{
				setStatus("Finishing current combat");
				sleep(400);
				continue;
			}

			npc = findAttackableNpc(task.npcNames);
			if (npc == null)
			{
				sleep(500);
				continue;
			}
			if (!Rs2Npc.hasLineOfSight(npc))
			{
				setStatus("Approaching: " + task.npcNames[0]);
				Rs2Walker.walkTo(npc.getWorldLocation(), 2);
				sleep(400);
				continue;
			}

			Rs2NpcModel selectedNpc = npc;
			if (!Rs2Npc.attack(selectedNpc))
			{
				log.info("League combat attack deferred: destination={} npc={} "
						+ "player={} inCombat={}",
					task.destination, task.npcNames[0],
					Rs2Player.getWorldLocation(), Rs2Combat.inCombat());
				sleep(500);
				continue;
			}

			boolean engaged = sleepUntil(
				() -> combatTargetDefeated(selectedNpc)
					|| selectedNpc.isInteractingWithPlayer()
					|| findEngagedNpc(task.npcNames) != null,
				5_000);
			if (combatTargetDefeated(selectedNpc))
			{
				return true;
			}
			if (!engaged)
			{
				continue;
			}

			Rs2NpcModel fightingNpc = findEngagedNpc(task.npcNames);
			if (fightingNpc == null)
			{
				fightingNpc = selectedNpc;
			}
			setStatus("Fighting: " + task.npcNames[0]);
			if (waitForCombatTarget(fightingNpc))
			{
				return true;
			}
		}

		log.info("League combat target acquisition timed out: destination={} "
				+ "npc={} player={} inCombat={}",
			task.destination, task.npcNames[0],
			Rs2Player.getWorldLocation(), Rs2Combat.inCombat());
		return false;
	}

	private boolean waitForCombatTarget(Rs2NpcModel npc)
	{
		long inactiveSince = -1L;
		while (combatAutomationActive())
		{
			if (combatTargetDefeated(npc))
			{
				return true;
			}

			if (npc.isInteractingWithPlayer() || Rs2Combat.inCombat())
			{
				inactiveSince = -1L;
			}
			else
			{
				if (inactiveSince < 0L)
				{
					inactiveSince = System.currentTimeMillis();
				}
				else if (System.currentTimeMillis() - inactiveSince >= 3_000L)
				{
					return combatTargetDefeated(npc);
				}
			}
			sleep(250);
		}
		return false;
	}

	private boolean combatAutomationActive()
	{
		return Microbot.isLoggedIn()
			&& config.enableAutomation()
			&& !Thread.currentThread().isInterrupted();
	}

	private static boolean combatTargetDefeated(Rs2NpcModel npc)
	{
		return npc != null
			&& (npc.isDead()
				|| npc.getHealthScale() > 0 && npc.getHealthRatio() == 0);
	}

	private Rs2NpcModel findEngagedNpc(String... names)
	{
		Actor interacting = Rs2Player.getInteracting();
		if (interacting instanceof Rs2NpcModel)
		{
			Rs2NpcModel npc = (Rs2NpcModel) interacting;
			if (npcNameMatches(npc.getName(), names))
			{
				return npc;
			}
		}
		return Rs2Npc.getNpcsForPlayer(
				npc -> npcNameMatches(npc.getName(), names))
			.findFirst()
			.orElse(null);
	}

	private Rs2NpcModel findAttackableNpc(String... names)
	{
		for (String name : names)
		{
			Rs2NpcModel npc = Rs2Npc.getAttackableNpcs(name, true)
				.findFirst()
				.orElse(null);
			if (npc == null)
			{
				npc = Rs2Npc.getAttackableNpcs(name, false)
					.findFirst()
					.orElse(null);
			}
			if (npc != null)
			{
				return npc;
			}
		}
		return null;
	}

	private static boolean npcNameMatches(String npcName, String... names)
	{
		if (npcName == null)
		{
			return false;
		}
		String normalizedNpcName = normalize(npcName);
		for (String name : names)
		{
			String normalizedName = normalize(name);
			if (normalizedNpcName.equals(normalizedName)
				|| normalizedNpcName.contains(normalizedName))
			{
				return true;
			}
		}
		return false;
	}

	private void applyNearRealityTransportRequirements()
	{
		if (serverTransportRequirementsPatched
			|| ShortestPathPlugin.getPathfinderConfig() == null)
		{
			return;
		}

		int patched = 0;
		Map<WorldPoint, Set<Transport>> transports =
			ShortestPathPlugin.getTransports();
		if (transports == null)
		{
			return;
		}
		for (Set<Transport> routes : transports.values())
		{
			if (routes == null)
			{
				continue;
			}
			for (Transport route : routes)
			{
				if (route == null
					|| route.getObjectId() != FREMENNIK_STRANGE_FLOOR_OBJECT_ID)
				{
					continue;
				}
				int[] requiredLevels = route.getSkillLevels();
				int agilityIndex = Skill.AGILITY.ordinal();
				if (requiredLevels != null
					&& requiredLevels.length > agilityIndex
					&& requiredLevels[agilityIndex]
						< NR_FREMENNIK_SHORTCUT_AGILITY_LEVEL)
				{
					requiredLevels[agilityIndex] =
						NR_FREMENNIK_SHORTCUT_AGILITY_LEVEL;
					patched++;
				}
			}
		}
		if (patched > 0)
		{
			ShortestPathPlugin.getPathfinderConfig()
				.invalidateTransportRefreshCache();
			serverTransportRequirementsPatched = true;
			log.info("League server transport override: object={} "
					+ "agilityRequirement={} patchedRoutes={}",
				FREMENNIK_STRANGE_FLOOR_OBJECT_ID,
				NR_FREMENNIK_SHORTCUT_AGILITY_LEVEL,
				patched);
		}
	}

	private Rs2NpcModel findNpc(String... names)
	{
		for (String name : names)
		{
			Rs2NpcModel npc = Rs2Npc.getNpc(name, true);
			if (npc == null)
			{
				npc = Rs2Npc.getNpc(name);
			}
			if (npc != null)
			{
				return npc;
			}
		}
		return null;
	}

	private boolean performShopTask(ShopTask task)
	{
		if (!task.equip)
		{
			return false;
		}
		if (Rs2Equipment.isWearing(task.itemId))
		{
			setStatus("Re-equipping: " + task.itemName);
			if (!Rs2Equipment.unEquip(task.itemId)
				|| !sleepUntil(() -> Rs2Inventory.hasItem(task.itemId), 3_000))
			{
				return false;
			}
		}
		return prepareRequiredEquipment(task.itemName, task.itemId);
	}

	private boolean prepareRequiredEquipment(String itemName, int itemId)
	{
		if (itemId <= 0)
		{
			return true;
		}
		if (Rs2Equipment.isWearing(itemId))
		{
			return true;
		}
		if (!config.allowEquipTasks())
		{
			return false;
		}

		if (!ensureInventoryItem(itemName, itemId, 1))
		{
			return false;
		}

		setStatus("Equipping: " + itemName);
		boolean invoked = Rs2Inventory.wear(itemId);
		if (!invoked)
		{
			return false;
		}
		boolean equipped = sleepUntil(() -> Rs2Equipment.isWearing(itemId), 4_000);
		if (equipped)
		{
			sleep(600);
		}
		return equipped;
	}

	private boolean ensureInventoryItem(String itemName, int itemId, int quantity)
	{
		return ensureInventoryItems(new ShopRequirement(itemName, itemId, quantity));
	}

	private boolean ensureInventoryItems(ShopRequirement... requirements)
	{
		boolean needsItems = false;
		for (ShopRequirement requirement : requirements)
		{
			if (currentItemQuantity(requirement.itemId) >= requirement.quantity)
			{
				continue;
			}
			needsItems = true;
		}
		if (!needsItems)
		{
			return true;
		}

		if (!bankSnapshotLoaded && !refreshBankSnapshot())
		{
			return false;
		}

		boolean needsBankWithdrawal = false;
		for (ShopRequirement requirement : requirements)
		{
			int currentQuantity = currentItemQuantity(requirement.itemId);
			if (currentQuantity >= requirement.quantity)
			{
				continue;
			}
			int bankQuantity = knownBankQuantity(requirement.itemId);
			if (currentQuantity + bankQuantity < requirement.quantity
				&& (!config.allowShopPurchases()
					|| !UniversalShopPolicy.mayProcureItem(requirement.itemId)
					|| NearRealityUniversalShopService.isKnownUnavailable(
						requirement.itemName)))
			{
				return false;
			}
			needsBankWithdrawal |= bankQuantity > 0;
		}

		if (needsBankWithdrawal)
		{
			if (!travelTo("League Home") || !Rs2Bank.openBank())
			{
				return false;
			}
			try
			{
				captureOpenBankSnapshot();
				for (ShopRequirement requirement : requirements)
				{
					int inventoryQuantity =
						currentItemQuantity(requirement.itemId);
					if (inventoryQuantity >= requirement.quantity)
					{
						continue;
					}

					int bankQuantity = knownBankQuantity(requirement.itemId);
					if (bankQuantity > 0)
					{
						int withdrawQuantity = Math.min(
							requirement.quantity - inventoryQuantity,
							bankQuantity);
						setStatus("Withdrawing: " + requirement.itemName);
						boolean withdrew = withdrawBankQuantity(
							requirement.itemId,
							withdrawQuantity,
							bankQuantity);
						if (!withdrew)
						{
							return false;
						}
						boolean quantityArrived = sleepUntil(
							() -> Rs2Inventory.itemQuantity(
								requirement.itemId) >= inventoryQuantity
								+ withdrawQuantity,
							4_000);
						if (!quantityArrived)
						{
							log.warn(
								"League bank withdrawal was not received: item={} itemId={} expected={}",
								requirement.itemName,
								requirement.itemId,
								inventoryQuantity + withdrawQuantity);
							return false;
						}
						updateKnownBankQuantity(
							requirement.itemId,
							Rs2Bank.count(requirement.itemId));
					}
				}
			}
			finally
			{
				Rs2Bank.closeBank();
			}
		}

		boolean stillMissing = false;
		for (ShopRequirement requirement : requirements)
		{
			if (Rs2Inventory.itemQuantity(requirement.itemId)
				>= requirement.quantity)
			{
				continue;
			}
			stillMissing = true;
			if (!config.allowShopPurchases()
				|| !UniversalShopPolicy.mayProcureItem(requirement.itemId)
				|| NearRealityUniversalShopService.isKnownUnavailable(
					requirement.itemName))
			{
				return false;
			}
		}
		if (!stillMissing)
		{
			return true;
		}

		WorldPoint current = Rs2Player.getWorldLocation();
		WorldPoint home = NearRealityTeleportService.getArrival("League Home").orElse(null);
		boolean nearHomeArrival = home != null
			&& current != null
			&& current.getPlane() == home.getPlane()
			&& current.distanceTo2D(home) <= 12;
		if (!nearHomeArrival && !NearRealityUniversalShopService.isNearShop()
			&& !teleportTo("League Home"))
		{
			return false;
		}

		setStatus("Opening Universal Shop");
		if (!NearRealityUniversalShopService.open())
		{
			return false;
		}
		try
		{
			for (ShopRequirement requirement : requirements)
			{
				while (Rs2Inventory.itemQuantity(requirement.itemId) < requirement.quantity)
				{
					setStatus("Buying: " + requirement.itemName);
					int missing = requirement.quantity
						- Rs2Inventory.itemQuantity(requirement.itemId);
					if (!NearRealityUniversalShopService.buyUpTo(
						requirement.itemName,
						requirement.itemId,
						missing))
					{
						return false;
					}
				}
			}
			return true;
		}
		finally
		{
			NearRealityUniversalShopService.close();
		}
	}

	private int currentItemQuantity(int itemId)
	{
		int inventoryQuantity = Rs2Inventory.itemQuantity(itemId);
		if (inventoryQuantity == 0 && Rs2Equipment.isWearing(itemId))
		{
			return 1;
		}
		return inventoryQuantity;
	}

	private boolean refreshBankSnapshot()
	{
		if (!travelTo("League Home"))
		{
			return false;
		}

		setStatus("Scanning bank for ready tasks");
		if (!Rs2Bank.openBank())
		{
			return false;
		}
		try
		{
			captureOpenBankSnapshot();
			return bankSnapshotLoaded;
		}
		finally
		{
			Rs2Bank.closeBank();
		}
	}

	private void captureOpenBankSnapshot()
	{
		Map<Integer, Integer> snapshot = new HashMap<>();
		for (Rs2ItemModel item : Rs2Bank.bankItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				snapshot.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		synchronized (bankItemQuantities)
		{
			bankItemQuantities.clear();
			bankItemQuantities.putAll(snapshot);
			bankSnapshotLoaded = true;
		}
		log.info("League bank snapshot captured: itemTypes={} totalQuantity={}",
			snapshot.size(),
			snapshot.values().stream().mapToInt(Integer::intValue).sum());
	}

	private int knownBankQuantity(int itemId)
	{
		synchronized (bankItemQuantities)
		{
			return bankItemQuantities.getOrDefault(itemId, 0);
		}
	}

	private void updateKnownBankQuantity(int itemId, int quantity)
	{
		synchronized (bankItemQuantities)
		{
			if (quantity > 0)
			{
				bankItemQuantities.put(itemId, quantity);
			}
			else
			{
				bankItemQuantities.remove(itemId);
			}
		}
	}

	void resetBankSnapshot()
	{
		synchronized (bankItemQuantities)
		{
			bankItemQuantities.clear();
			bankSnapshotLoaded = false;
		}
	}

	private boolean withdrawBankQuantity(
		int itemId,
		int quantity,
		int availableQuantity)
	{
		if (quantity <= 0)
		{
			return true;
		}

		Rs2ItemModel bankItem = Rs2Bank.getBankItem(itemId);
		boolean safelyWithdrawAll = bankItem != null
			&& (bankItem.isStackable() || availableQuantity <= quantity);
		if (safelyWithdrawAll)
		{
			return Rs2Bank.withdrawAll(itemId);
		}

		int targetQuantity = Rs2Inventory.itemQuantity(itemId) + quantity;
		while (Rs2Inventory.itemQuantity(itemId) < targetQuantity)
		{
			int before = Rs2Inventory.itemQuantity(itemId);
			if (!Rs2Bank.withdrawOne(itemId)
				|| !sleepUntil(
					() -> Rs2Inventory.itemQuantity(itemId) > before,
					3_000))
			{
				log.warn(
					"League bank withdrawal stalled: itemId={} before={} target={}",
					itemId,
					before,
					targetQuantity);
				return false;
			}
		}
		return true;
	}

	private boolean withdrawBankItemIfPresent(
		String itemName,
		int itemId,
		int quantity)
	{
		if (Rs2Inventory.itemQuantity(itemId) >= quantity)
		{
			return true;
		}
		if (!bankSnapshotLoaded && !refreshBankSnapshot())
		{
			return false;
		}
		int missing = quantity - Rs2Inventory.itemQuantity(itemId);
		if (knownBankQuantity(itemId) < missing)
		{
			return false;
		}
		if (!travelTo("League Home"))
		{
			return false;
		}

		setStatus("Checking bank for: " + itemName);
		if (!Rs2Bank.openBank())
		{
			return false;
		}
		try
		{
			captureOpenBankSnapshot();
			int bankQuantity = knownBankQuantity(itemId);
			if (bankQuantity < missing)
			{
				return false;
			}

			int withdrawQuantity = Math.min(missing, bankQuantity);
			setStatus("Withdrawing: " + itemName);
			boolean withdrew = withdrawBankQuantity(
				itemId,
				withdrawQuantity,
				bankQuantity)
				&& sleepUntil(
					() -> Rs2Inventory.itemQuantity(itemId) >= quantity,
					4_000);
			updateKnownBankQuantity(itemId, Rs2Bank.count(itemId));
			return withdrew;
		}
		finally
		{
			Rs2Bank.closeBank();
		}
	}

	private boolean performBasicSkillingTask(String name)
	{
		switch (name)
		{
			case "butter a potato":
				return butterPotato();
			case "bury 6 bones":
				return buryBones(6);
			case "burn some oak logs":
				return burnOakLogs();
			case "clean a grimy guam":
				return cleanHerbs(
					"Grimy guam leaf",
					ItemID.UNIDENTIFIED_GUAM,
					ItemID.GUAM_LEAF,
					1);
			case "clean 25 grimy guam leafs":
				return cleanHerbs(
					"Grimy guam leaf",
					ItemID.UNIDENTIFIED_GUAM,
					ItemID.GUAM_LEAF,
					25);
			case "clean 15 grimy tarromin":
				return cleanHerbs(
					"Grimy tarromin",
					ItemID.UNIDENTIFIED_TARROMIN,
					ItemID.TARROMIN,
					15);
			case "clean 50 grimy cadantine":
				return cleanHerbs(
					"Grimy cadantine",
					ItemID.UNIDENTIFIED_CADANTINE,
					ItemID.CADANTINE,
					50);
			case "cook a rabbit in tirannwn":
				return cookRabbitInTirannwn();
			case "cook shrimp":
				return cookAtPreferredLocation(
					"Raw shrimps",
					ItemID.RAW_SHRIMP,
					1,
					"Shrimps",
					ItemID.SHRIMP,
					"Cooking shrimp");
			case "create an antipoison":
				return makePotion(
					"Marrentill",
					ItemID.MARENTILL,
					"Grimy marrentill",
					ItemID.UNIDENTIFIED_MARENTILL,
					ItemID.MARRENTILLVIAL,
					"Unicorn horn dust",
					ItemID.UNICORN_HORN_DUST,
					ItemID._3DOSEANTIPOISON,
					false);
			case "craft a fire rune":
				return craftRune(
					ObjectID.ABYSS_EXIT_TO_FIRE,
					ItemID.FIRERUNE,
					"fire");
			case "cook 50 tuna":
				return cookFiftyTuna();
			case "cut a ruby":
				return cutGem(
					"Uncut ruby",
					ItemID.UNCUT_RUBY,
					ItemID.RUBY,
					1);
			case "drink a strength potion":
				return makePotion(
					"Tarromin",
					ItemID.TARROMIN,
					"Grimy tarromin",
					ItemID.UNIDENTIFIED_TARROMIN,
					ItemID.TARROMINVIAL,
					"Limpwurt root",
					ItemID.LIMPWURT_ROOT,
					ItemID._3DOSE1STRENGTH,
					true);
			case "dye a cape purple":
				return dyePurpleCape();
			case "fletch an oak shortbow":
				return fletchCountedWoodProduct(
					"Oak logs",
					ItemID.OAK_LOGS,
					"Oak",
					"Lumbridge",
					"Oak shortbow",
					ItemID.UNSTRUNG_OAK_SHORTBOW,
					1,
					1);
			case "fletch some arrow shafts":
				return fletchCountedWoodProduct(
					"Logs",
					ItemID.LOGS,
					"Tree",
					"Lumbridge",
					"Arrow shafts",
					ItemID.ARROW_SHAFT,
					15,
					15);
			case "fletch 1000 arrow shafts":
				return fletchCountedWoodProduct(
					"Logs",
					ItemID.LOGS,
					"Tree",
					"Lumbridge",
					"Arrow shafts",
					ItemID.ARROW_SHAFT,
					1_000,
					15);
			case "fletch 25 maple longbow (u)":
				return fletchCountedWoodProduct(
					"Maple logs",
					ItemID.MAPLE_LOGS,
					"Maple tree",
					"Woodcutting: Seers Village",
					"Maple longbow",
					ItemID.UNSTRUNG_MAPLE_LONGBOW,
					25,
					1);
			case "fletch 25 oak stocks":
				return fletchCountedWoodProduct(
					"Oak logs",
					ItemID.OAK_LOGS,
					"Oak",
					"Lumbridge",
					"Oak stock",
					ItemID.XBOWS_CROSSBOW_STOCK_OAK,
					25,
					1);
			case "fletch 50 willow longbow (u)":
				return fletchCountedWoodProduct(
					"Willow logs",
					ItemID.WILLOW_LOGS,
					"Willow",
					"Draynor Village",
					"Willow longbow",
					ItemID.UNSTRUNG_WILLOW_LONGBOW,
					50,
					1);
			case "fletch a willow shortbow (u)":
				return fletchCountedWoodProduct(
					"Willow logs",
					ItemID.WILLOW_LOGS,
					"Willow",
					"Draynor Village",
					"Willow shortbow",
					ItemID.UNSTRUNG_WILLOW_SHORTBOW,
					1,
					1);
			case "make an attack potion":
				return makePotion(
					"Guam leaf",
					ItemID.GUAM_LEAF,
					"Grimy guam leaf",
					ItemID.UNIDENTIFIED_GUAM,
					ItemID.GUAMVIAL,
					"Eye of newt",
					ItemID.EYE_OF_NEWT,
					ItemID._3DOSE1ATTACK,
					false);
			case "pick 6 flax":
				return pickFlax(6);
			case "smelt a bronze bar":
				return processAtHomeObject(
					new ShopRequirement("Copper ore", ItemID.COPPER_ORE, 1),
					new ShopRequirement("Tin ore", ItemID.TIN_ORE, 1),
					LEAGUE_HOME_FURNACE,
					"Furnace",
					"Use",
					"Bronze bar",
					ItemID.BRONZE_BAR,
					"Smelting a bronze bar");
			case "smelt an iron bar":
				return processAtHomeObject(
					"Iron ore",
					ItemID.IRON_ORE,
					1,
					LEAGUE_HOME_FURNACE,
					"Furnace",
					"Use",
					"Iron bar",
					ItemID.IRON_BAR,
					"Smelting an iron bar");
			case "spin a ball of wool":
				return processAtHomeObject(
					"Wool",
					ItemID.WOOL,
					1,
					LEAGUE_HOME_SPINNING_WHEEL,
					"Spinning wheel",
					"Spin",
					"Ball of wool",
					ItemID.BALL_OF_WOOL,
					"Spinning a ball of wool");
			case "steal some bread":
				return stealBread();
			case "successfully cut a red topaz":
				return cutGem(
					"Uncut red topaz",
					ItemID.UNCUT_RED_TOPAZ,
					ItemID.RED_TOPAZ,
					5);
			case "catch an anchovy":
				return catchAnchovy();
			case "light a torch":
				return lightTorch();
			case "catch 10 cod":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Big Net",
					"Big fishing net",
					ItemID.BIG_NET,
					ItemID.RAW_COD,
					10,
					new int[]{
						ItemID.RAW_COD,
						ItemID.RAW_MACKEREL,
						ItemID.RAW_BASS,
						ItemID.SEAWEED
					});
			case "catch 20 mackerel":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Big Net",
					"Big fishing net",
					ItemID.BIG_NET,
					ItemID.RAW_MACKEREL,
					20,
					new int[]{
						ItemID.RAW_COD,
						ItemID.RAW_MACKEREL,
						ItemID.RAW_BASS,
						ItemID.SEAWEED
					});
			case "catch 100 swordfish":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Harpoon",
					"Harpoon",
					ItemID.HARPOON,
					ItemID.RAW_SWORDFISH,
					100,
					new int[]{ItemID.RAW_TUNA, ItemID.RAW_SWORDFISH},
					"Cage");
			case "catch 100 tuna":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Harpoon",
					"Harpoon",
					ItemID.HARPOON,
					ItemID.RAW_TUNA,
					100,
					new int[]{ItemID.RAW_TUNA, ItemID.RAW_SWORDFISH},
					"Cage");
			case "catch 50 tuna":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Harpoon",
					"Harpoon",
					ItemID.HARPOON,
					ItemID.RAW_TUNA,
					50,
					new int[]{ItemID.RAW_TUNA, ItemID.RAW_SWORDFISH},
					"Cage");
			case "catch 75 lobsters":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Cage",
					"Lobster pot",
					ItemID.LOBSTER_POT,
					ItemID.RAW_LOBSTER,
					75,
					new int[]{ItemID.RAW_LOBSTER});
			case "catch 75 trout":
				return catchFish(
					"Lumbridge",
					LUMBRIDGE_FLY_FISHING_SPOT,
					"Lure",
					"Fly fishing rod",
					ItemID.FLY_FISHING_ROD,
					ItemID.RAW_TROUT,
					75,
					new int[]{ItemID.RAW_TROUT, ItemID.RAW_SALMON},
					"Bait",
					new ShopRequirement("Feather", ItemID.FEATHER, 200));
			case "catch a karambwanji":
				return catchFish(
					"Shilo Village",
					KARAMBWANJI_SPOT,
					"Net",
					"Small fishing net",
					ItemID.NET,
					ItemID.TBWT_RAW_KARAMBWANJI,
					1,
					new int[]{ItemID.TBWT_RAW_KARAMBWANJI});
			case "obtain a casket from fishing":
				return catchFish(
					"Fishing: Catherby",
					CATHERBY_BIG_NET_SPOT,
					"Big Net",
					"Big fishing net",
					ItemID.BIG_NET,
					ItemID.CASKET,
					1,
					new int[]{
						ItemID.RAW_COD,
						ItemID.RAW_MACKEREL,
						ItemID.RAW_BASS,
						ItemID.SEAWEED
					});
			case "craft leather chaps":
				return craftLeatherChaps();
			case "snare a bird":
				return snareBirds(
					"Hunter: Feldip Hills",
					FELDIP_CRIMSON_SWIFT_AREA,
					0,
					1,
					"Crimson swift");
			case "catch a crimson swift in the feldip hills":
				return snareBirds(
					"Hunter: Feldip Hills",
					FELDIP_CRIMSON_SWIFT_AREA,
					ObjectID.HUNTING_OJIBWAY_TRAP_FULL_JUNGLE,
					1,
					"Crimson swift");
			case "snare 5 crimson swifts":
				return snareBirds(
					"Hunter: Feldip Hills",
					FELDIP_CRIMSON_SWIFT_AREA,
					ObjectID.HUNTING_OJIBWAY_TRAP_FULL_JUNGLE,
					5,
					"Crimson swift");
			case "snare 15 tropical wagtails":
				return snareBirds(
					"Hunter: Feldip Hills",
					FELDIP_TROPICAL_WAGTAIL_SEARCH_AREA,
					ObjectID.HUNTING_OJIBWAY_TRAP_FULL_COLOURED,
					15,
					"Tropical wagtail");
			case "catch a cerulean twitch":
				return snareBirds(
					"Rock Crabs",
					RELLEKKA_BIRD_HUNTER_AREA,
					ObjectID.HUNTING_OJIBWAY_TRAP_FULL_POLAR,
					1,
					"Cerulean twitch");
			case "plant seeds in an allotment patch":
				return plantAllotmentSeeds();
			case "rake a flower patch":
				return rakeFlowerPatch();
			case "chop some logs":
			case "chop some logs with a steel axe":
				return chopNormalLogs();
			case "burn some normal logs":
				return burnNormalLogs();
			case "mine 5 tin ore":
				return mineOre(
					"Tin ore",
					ItemID.TIN_ORE,
					new int[]{ObjectID.TINROCK1, ObjectID.TINROCK2},
					5,
					ItemID.IRON_PICKAXE,
					"Iron pickaxe");
			case "mine some clay":
				return mineOre(
					"Clay",
					ItemID.CLAY,
					new int[]{ObjectID.CLAYROCK1, ObjectID.CLAYROCK2},
					1,
					ItemID.IRON_PICKAXE,
					"Iron pickaxe");
			case "mine some ore with a steel pickaxe":
				return mineOre(
					"Tin ore",
					ItemID.TIN_ORE,
					new int[]{ObjectID.TINROCK1, ObjectID.TINROCK2},
					1,
					ItemID.STEEL_PICKAXE,
					"Steel pickaxe");
			case "mine some ore with a rune pickaxe":
				return mineOre(
					"Tin ore",
					ItemID.TIN_ORE,
					new int[]{ObjectID.TINROCK1, ObjectID.TINROCK2},
					1,
					ItemID.RUNE_PICKAXE,
					"Rune pickaxe");
			default:
				return false;
		}
	}

	private boolean catchAnchovy()
	{
		if (!ensureInventoryItem("Small fishing net", ItemID.NET, 1)
			|| !travelTo("Draynor Village"))
		{
			return false;
		}

		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(DRAYNOR_FISHING_SPOT) > 8)
		{
			setStatus("Walking to Draynor fishing spot");
			if (!Rs2Walker.walkTo(DRAYNOR_FISHING_SPOT, 4))
			{
				current = Rs2Player.getWorldLocation();
				if (current == null || current.distanceTo2D(DRAYNOR_FISHING_SPOT) > 8)
				{
					return false;
				}
			}
		}

		Rs2NpcModel fishingSpot = Rs2Npc.getNearestNpcWithAction("Small Net");
		if (fishingSpot == null)
		{
			return false;
		}

		setStatus("Fishing for an anchovy");
		int before = Rs2Inventory.itemQuantity(ItemID.RAW_ANCHOVIES);
		boolean caught = Rs2Npc.interact(fishingSpot, "Small Net")
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.RAW_ANCHOVIES) > before,
				60_000);
		if (caught)
		{
			stopCurrentSkillingAction();
		}
		return caught;
	}

	private boolean catchFish(
		String destination,
		WorldPoint fishingTile,
		String action,
		String toolName,
		int toolId,
		int catchItemId,
		int requiredCatches,
		int[] disposableCatchIds,
		ShopRequirement... extraRequirements)
	{
		return catchFish(
			destination,
			fishingTile,
			action,
			toolName,
			toolId,
			catchItemId,
			requiredCatches,
			disposableCatchIds,
			null,
			extraRequirements);
	}

	private boolean catchFish(
		String destination,
		WorldPoint fishingTile,
		String action,
		String toolName,
		int toolId,
		int catchItemId,
		int requiredCatches,
		int[] disposableCatchIds,
		String requiredCompanionAction,
		ShopRequirement... extraRequirements)
	{
		ShopRequirement[] requirements =
			new ShopRequirement[extraRequirements.length + 1];
		requirements[0] = new ShopRequirement(toolName, toolId, 1);
		System.arraycopy(
			extraRequirements,
			0,
			requirements,
			1,
			extraRequirements.length);
		if (!ensureInventoryItems(requirements) || !travelTo(destination))
		{
			return false;
		}

		if (fishingTile != null)
		{
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.getPlane() != fishingTile.getPlane()
				|| current.distanceTo2D(fishingTile) > 10)
			{
				setStatus("Walking to fishing spot");
				boolean walked = Rs2Walker.walkTo(fishingTile, 5);
				current = Rs2Player.getWorldLocation();
				if (!walked && (current == null
					|| current.getPlane() != fishingTile.getPlane()
					|| current.distanceTo2D(fishingTile) > 10))
				{
					return false;
				}
			}
		}

		int caught = 0;
		while (caught < requiredCatches)
		{
			if (Rs2Inventory.isFull())
			{
				stopCurrentSkillingAction();
				Rs2Inventory.dropAll(disposableCatchIds);
				if (!sleepUntil(() -> !Rs2Inventory.isFull(), 4_000))
				{
					log.info("League fishing has no disposable inventory space: "
							+ "destination={} caught={}/{}",
						destination, caught, requiredCatches);
					return false;
				}
			}

			Rs2NpcModel fishingSpot = requiredCompanionAction == null
				? Rs2Npc.getNearestNpcWithAction(action)
				: Rs2Npc.getNpcs(npc ->
					npcHasAction(npc, action)
						&& npcHasAction(npc, requiredCompanionAction))
					.findFirst()
					.orElse(null);
			if (fishingSpot == null)
			{
				log.info("League fishing spot unavailable: destination={} action={} "
						+ "companionAction={} player={}",
					destination,
					action,
					requiredCompanionAction,
					Rs2Player.getWorldLocation());
				return false;
			}

			int before = Rs2Inventory.itemQuantity(catchItemId);
			setStatus("Fishing: " + caught + "/" + requiredCatches);
			log.info("League fishing spot selected: destination={} npcId={} npcIndex={} "
					+ "action={} companionAction={} tile={}",
				destination,
				fishingSpot.getId(),
				fishingSpot.getIndex(),
				action,
				requiredCompanionAction,
				fishingSpot.getWorldLocation());
			boolean invoked = Rs2Npc.interact(fishingSpot, action);
			boolean progressed = invoked && sleepUntil(
				() -> Rs2Inventory.itemQuantity(catchItemId) > before
					|| Rs2Inventory.isFull(),
				60_000);
			int after = Rs2Inventory.itemQuantity(catchItemId);
			if (after > before)
			{
				caught += after - before;
				log.info("League fishing progress: destination={} itemId={} "
						+ "caught={}/{} inventoryQuantity={}",
					destination,
					catchItemId,
					caught,
					requiredCatches,
					after);
			}
			else if (!progressed || !Rs2Inventory.isFull())
			{
				return false;
			}
		}

		stopCurrentSkillingAction();
		return true;
	}

	private boolean cookFiftyTuna()
	{
		int rawTunaBanked = bankFishingItemsAndCountRawTuna();
		if (rawTunaBanked < 0)
		{
			return false;
		}
		if (rawTunaBanked < 50
			&& !fishRawTunaToBank(50))
		{
			return false;
		}

		int cooked = 0;
		while (cooked < 50)
		{
			rawTunaBanked = bankCookingItemsAndCountRawTuna();
			if (rawTunaBanked < 0)
			{
				return false;
			}
			if (rawTunaBanked == 0)
			{
				if (!fishRawTunaToBank(50 - cooked))
				{
					return false;
				}
				continue;
			}

			if (!openTaskBank(true))
			{
				return false;
			}
			int batchSize;
			try
			{
				captureOpenBankSnapshot();
				batchSize = Math.min(
					50 - cooked,
					Math.min(
						rawTunaBanked,
						Rs2Inventory.emptySlotCount()));
				if (batchSize <= 0
					|| !withdrawBankQuantity(
						ItemID.RAW_TUNA,
						batchSize,
						rawTunaBanked)
					|| !sleepUntil(
						() -> Rs2Inventory.itemQuantity(
							ItemID.RAW_TUNA) >= batchSize,
						6_000))
				{
					return false;
				}
				updateKnownBankQuantity(
					ItemID.RAW_TUNA,
					Rs2Bank.count(ItemID.RAW_TUNA));
			}
			finally
			{
				Rs2Bank.closeBank();
			}

			int cookedThisBatch = cookRawTunaInventory();
			if (cookedThisBatch <= 0)
			{
				return false;
			}
			cooked += cookedThisBatch;
			log.info(
				"League tuna cooking progress: cooked={}/50 batch={} rawRemaining={}",
				cooked,
				cookedThisBatch,
				Rs2Inventory.itemQuantity(ItemID.RAW_TUNA));
		}
		return true;
	}

	private boolean fishRawTunaToBank(int targetBankQuantity)
	{
		if (!ensureInventoryItem("Harpoon", ItemID.HARPOON, 1))
		{
			return false;
		}
		int banked = bankFishingItemsAndCountRawTuna();
		if (banked < 0)
		{
			return false;
		}

		while (banked < targetBankQuantity)
		{
			if (Rs2Inventory.isFull())
			{
				banked = bankFishingItemsAndCountRawTuna();
				if (banked < 0 || Rs2Inventory.isFull())
				{
					return false;
				}
			}
			if (!travelTo("Fishing: Catherby"))
			{
				return false;
			}

			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null
				|| current.distanceTo2D(CATHERBY_BIG_NET_SPOT) > 10)
			{
				setStatus("Walking to the Catherby tuna spot");
				boolean walked = Rs2Walker.walkTo(
					CATHERBY_BIG_NET_SPOT,
					5);
				current = Rs2Player.getWorldLocation();
				if (!walked && (current == null
					|| current.distanceTo2D(CATHERBY_BIG_NET_SPOT) > 10))
				{
					return false;
				}
			}

			while (!Rs2Inventory.isFull()
				&& banked + Rs2Inventory.itemQuantity(ItemID.RAW_TUNA)
					< targetBankQuantity)
			{
				Rs2NpcModel fishingSpot = Rs2Npc.getNpcs(npc ->
					npcHasAction(npc, "Harpoon")
						&& npcHasAction(npc, "Cage"))
					.findFirst()
					.orElse(null);
				if (fishingSpot == null)
				{
					return false;
				}

				int before = Rs2Inventory.itemQuantity(ItemID.RAW_TUNA);
				setStatus("Fishing raw tuna for cooking: "
					+ (banked + before) + "/" + targetBankQuantity);
				boolean progressed = Rs2Npc.interact(fishingSpot, "Harpoon")
					&& sleepUntil(
						() -> Rs2Inventory.itemQuantity(
							ItemID.RAW_TUNA) > before
							|| Rs2Inventory.isFull(),
						60_000);
				if (!progressed)
				{
					return false;
				}
			}

			stopCurrentSkillingAction();
			banked = bankFishingItemsAndCountRawTuna();
			if (banked < 0)
			{
				return false;
			}
		}
		return true;
	}

	private int bankFishingItemsAndCountRawTuna()
	{
		return bankItemsAndCountRawTuna(false);
	}

	private int bankCookingItemsAndCountRawTuna()
	{
		return bankItemsAndCountRawTuna(true);
	}

	private int bankItemsAndCountRawTuna(boolean preferCookingDen)
	{
		if (!openTaskBank(preferCookingDen))
		{
			return -1;
		}
		try
		{
			captureOpenBankSnapshot();
			setStatus("Staging full tuna batches");
			Rs2Bank.depositAllExcept(ItemID.COINS, ItemID.HARPOON);
			boolean inventoryStaged = sleepUntil(
				() -> Rs2Inventory.emptySlotCount() >= 26,
				6_000);
			if (!inventoryStaged)
			{
				log.warn(
					"League tuna inventory staging left only {} empty slot(s)",
					Rs2Inventory.emptySlotCount());
				return -1;
			}

			captureOpenBankSnapshot();
			return knownBankQuantity(ItemID.RAW_TUNA);
		}
		finally
		{
			Rs2Bank.closeBank();
		}
	}

	private int cookRawTunaInventory()
	{
		if (!Rs2Inventory.hasItem(ItemID.RAW_TUNA))
		{
			return -1;
		}
		GameObject cookingObject = preparePreferredCookingObject();
		if (cookingObject == null)
		{
			return -1;
		}

		int rawBefore = Rs2Inventory.itemQuantity(ItemID.RAW_TUNA);
		int cookedBefore = Rs2Inventory.itemQuantity(ItemID.TUNA);
		setStatus("Cooking tuna");
		boolean started = startCookingBatch(
			ItemID.RAW_TUNA,
			cookingObject,
			"Tuna",
			rawBefore);
		if (!started
			|| !sleepUntil(
				() -> !Rs2Inventory.hasItem(ItemID.RAW_TUNA),
				120_000))
		{
			stopCurrentSkillingAction();
			return -1;
		}

		stopCurrentSkillingAction();
		return Rs2Inventory.itemQuantity(ItemID.TUNA) - cookedBefore;
	}

	private boolean cookAtPreferredLocation(
		String inputName,
		int inputId,
		int quantity,
		String processingOption,
		int outputId,
		String actionStatus)
	{
		if (!ensureInventoryItem(inputName, inputId, quantity))
		{
			return false;
		}
		GameObject cookingObject = preparePreferredCookingObject();
		if (cookingObject == null)
		{
			return false;
		}

		int before = Rs2Inventory.itemQuantity(outputId);
		int inputBefore = Rs2Inventory.itemQuantity(inputId);
		setStatus(actionStatus);
		return startCookingBatch(
				inputId,
				cookingObject,
				processingOption,
				inputBefore)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(outputId) > before,
				10_000);
	}

	private boolean cookRabbitInTirannwn()
	{
		if (!ensureInventoryItem("Raw rabbit", ItemID.RAW_RABBIT, 5)
			|| !travelTo("Lletya"))
		{
			return false;
		}
		GameObject cookingObject =
			Rs2GameObject.getGameObject("Range", true, 48);
		if (cookingObject == null || !walkNearObject(cookingObject))
		{
			log.warn("No reachable Tirannwn range was found near the Lletya teleport");
			return false;
		}

		int cookedBefore = Rs2Inventory.itemQuantity(ItemID.COOKED_RABBIT);
		int rawBefore = Rs2Inventory.itemQuantity(ItemID.RAW_RABBIT);
		setStatus("Cooking a rabbit in Tirannwn");
		return startCookingBatch(
				ItemID.RAW_RABBIT,
				cookingObject,
				"Rabbit",
				rawBefore)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.COOKED_RABBIT)
					> cookedBefore,
				30_000);
	}

	private boolean startCookingBatch(
		int inputId,
		GameObject cookingObject,
		String processingOption,
		int inputBefore)
	{
		boolean isFire = Rs2GameObject.getCompositionName(cookingObject)
			.map(name -> name.equalsIgnoreCase("Fire"))
			.orElse(false);
		boolean invoked;
		if (isFire)
		{
			invoked = Rs2Inventory.use(inputId)
				&& sleepUntil(
					() -> Rs2Inventory.getSelectedItemId() == inputId,
					1_500)
				&& Rs2GameObject.interact(cookingObject);
		}
		else
		{
			invoked = Rs2GameObject.interact(cookingObject, "Cook");
		}
		if (!invoked
			|| !sleepUntil(
				() -> Rs2Widget.isProductionWidgetOpen()
					|| Rs2Inventory.itemQuantity(inputId) < inputBefore,
				5_000))
		{
			return false;
		}
		if (Rs2Widget.isProductionWidgetOpen()
			&& !Rs2Widget.handleProcessingInterface(processingOption))
		{
			return false;
		}
		return sleepUntil(
			() -> Rs2Inventory.itemQuantity(inputId) < inputBefore,
			12_000);
	}

	private boolean openTaskBank(boolean preferCookingDen)
	{
		if (preferCookingDen
			&& hasKnownDestination(PREFERRED_COOKING_DESTINATION)
			&& travelTo(PREFERRED_COOKING_DESTINATION)
			&& Rs2Bank.openBank())
		{
			return true;
		}
		return travelTo("League Home") && Rs2Bank.openBank();
	}

	private GameObject preparePreferredCookingObject()
	{
		if (hasKnownDestination(PREFERRED_COOKING_DESTINATION)
			&& travelTo(PREFERRED_COOKING_DESTINATION))
		{
			GameObject fire = Rs2GameObject.getGameObject("Fire", true, 32);
			if (walkNearObject(fire))
			{
				fire = Rs2GameObject.getGameObject("Fire", true, 12);
				if (fire != null)
				{
					return fire;
				}
			}
			log.warn("Rogues' Den cooking fire was unavailable; falling back "
				+ "to the League Home range");
		}

		if (!travelTo("League Home"))
		{
			return null;
		}
		GameObject range = Rs2GameObject.getGameObject("Range", true, 16);
		return walkNearObject(range)
			? Rs2GameObject.getGameObject("Range", true, 12)
			: null;
	}

	private boolean walkNearObject(GameObject object)
	{
		if (object == null || object.getWorldLocation() == null)
		{
			return false;
		}
		WorldPoint target = object.getWorldLocation();
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current != null
			&& current.getPlane() == target.getPlane()
			&& current.distanceTo2D(target) <= 7)
		{
			return true;
		}

		Rs2Walker.walkTo(target, 4);
		current = Rs2Player.getWorldLocation();
		return current != null
			&& current.getPlane() == target.getPlane()
			&& current.distanceTo2D(target) <= 7;
	}

	private boolean npcHasAction(Rs2NpcModel npc, String expected)
	{
		if (npc == null || npc.getComposition() == null
			|| npc.getComposition().getActions() == null)
		{
			return false;
		}
		for (String action : npc.getComposition().getActions())
		{
			if (action != null && action.equalsIgnoreCase(expected))
			{
				return true;
			}
		}
		return false;
	}

	private boolean craftLeatherChaps()
	{
		if (!Rs2Inventory.hasItem(ItemID.LEATHER))
		{
			if (!Rs2Inventory.hasItem(ItemID.COW_HIDE))
			{
				if (Rs2Player.getHealthPercentage() > 0
					&& Rs2Player.getHealthPercentage() < 35
					|| !travelTo("Cows"))
				{
					return false;
				}

				setStatus("Obtaining cowhide");
				Rs2NpcModel cow = findNpc("Cow");
				if (cow == null || !Rs2Npc.attack(cow))
				{
					return false;
				}
				boolean killed = sleepUntil(cow::isDead, 30_000);
				if (!killed
					|| !sleepUntil(
						() -> Rs2GroundItem.exists(ItemID.COW_HIDE, 12),
						5_000)
					|| !Rs2GroundItem.loot(ItemID.COW_HIDE, 12)
					|| !sleepUntil(
						() -> Rs2Inventory.hasItem(ItemID.COW_HIDE),
						5_000))
				{
					return false;
				}
			}

			if (!travelTo("Al Kharid"))
			{
				return false;
			}
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(AL_KHARID_TANNER) > 8)
			{
				setStatus("Walking to the Al Kharid tanner");
				boolean walked = Rs2Walker.walkTo(AL_KHARID_TANNER, 4);
				current = Rs2Player.getWorldLocation();
				if (!walked && (current == null
					|| current.distanceTo2D(AL_KHARID_TANNER) > 8))
				{
					return false;
				}
			}

			setStatus("Tanning cowhide");
			Rs2NpcModel ellis = findNpc("Ellis");
			if (ellis == null || !Rs2Npc.interact(ellis, "Trade")
				|| !sleepUntil(
					() -> Rs2Widget.isWidgetVisible(
						InterfaceID.Tanner.TANNING_A),
					4_000))
			{
				return false;
			}
			int leatherBefore = Rs2Inventory.itemQuantity(ItemID.LEATHER);
			if (!Rs2Widget.clickWidget(InterfaceID.Tanner.TANNING_A_ALL)
				|| !sleepUntil(
					() -> Rs2Inventory.itemQuantity(ItemID.LEATHER)
						> leatherBefore,
					5_000))
			{
				return false;
			}
		}

		if (!ensureInventoryItems(
			new ShopRequirement("Needle", ItemID.NEEDLE, 1),
			new ShopRequirement("Thread", ItemID.THREAD, 1)))
		{
			return false;
		}

		setStatus("Crafting leather chaps");
		int chapsBefore = Rs2Inventory.itemQuantity(ItemID.LEATHER_CHAPS);
		if (!Rs2Inventory.combine(ItemID.NEEDLE, ItemID.LEATHER)
			|| !sleepUntil(Rs2Widget::isProductionWidgetOpen, 4_000)
			|| !Rs2Widget.handleProcessingInterface("Leather chaps"))
		{
			return false;
		}
		boolean crafted = sleepUntil(
			() -> Rs2Inventory.itemQuantity(ItemID.LEATHER_CHAPS) > chapsBefore,
			8_000);
		log.info("League leather chaps workflow: crafted={} cowhide={} leather={} "
				+ "chaps={}",
			crafted,
			Rs2Inventory.itemQuantity(ItemID.COW_HIDE),
			Rs2Inventory.itemQuantity(ItemID.LEATHER),
			Rs2Inventory.itemQuantity(ItemID.LEATHER_CHAPS));
		return crafted;
	}

	private boolean snareBirds(
		String destination,
		WorldPoint huntingTile,
		int requiredFullTrapId,
		int requiredCatches,
		String birdName)
	{
		int trapLimit = hunterTrapLimit();
		if (!ensureInventoryItem(
			"Bird snare",
			ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
			trapLimit)
			|| !travelTo(destination))
		{
			return false;
		}

		WorldPoint trapCenter = locateBirdHuntingCenter(
			birdName,
			huntingTile);
		if (trapCenter == null)
		{
			return false;
		}

		int startingSnareCount = Rs2Inventory.itemQuantity(
			ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
		Map<WorldPoint, Long> activeTraps = new HashMap<>();
		int caught = 0;
		int resolvedTraps = 0;
		long lastResolutionAt = System.currentTimeMillis();
		boolean failed = false;
		while (caught < requiredCatches)
		{
			if (Rs2Inventory.isFull())
			{
				Rs2Inventory.dropAll(BIRD_HUNTER_DISPOSABLE_ITEMS);
				if (!sleepUntil(() -> !Rs2Inventory.isFull(), 3_000))
				{
					failed = true;
					break;
				}
			}

			if (activeTraps.size() < trapLimit)
			{
				Rs2NpcModel visibleBird = findNpc(birdName);
				if (visibleBird != null
					&& visibleBird.getWorldLocation() != null)
				{
					trapCenter = visibleBird.getWorldLocation();
				}
				else if (activeTraps.isEmpty())
				{
					trapCenter = locateBirdHuntingCenter(
						birdName,
						huntingTile);
				}

				if (trapCenter != null
					&& (visibleBird != null || activeTraps.isEmpty()))
				{
					placeBirdSnares(
						trapCenter,
						trapLimit,
						activeTraps,
						birdName,
						caught,
						requiredCatches);
				}
			}
			if (activeTraps.isEmpty())
			{
				log.info("League bird snaring stopped before placement: "
						+ "destination={} target={} searchCenter={} player={}",
					destination,
					birdName,
					huntingTile,
					Rs2Player.getWorldLocation());
				failed = true;
				break;
			}

			boolean resolvedAny = false;
			for (WorldPoint trapTile : new ArrayList<>(activeTraps.keySet()))
			{
				GameObject fullTrap =
					findBirdTrapObject(trapTile, BIRD_TRAP_FULL_IDS);
				if (fullTrap != null)
				{
					int caughtTrapId = fullTrap.getId();
					int snaresBefore = Rs2Inventory.itemQuantity(
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
					boolean checked = Rs2GameObject.interact(
						fullTrap,
						"Check",
						false);
					if (!checked
						|| !waitForBirdSnareRecovery(
							trapTile,
							snaresBefore + 1))
					{
						failed = true;
						break;
					}
					activeTraps.remove(trapTile);
					resolvedTraps++;
					if (requiredFullTrapId == 0
						|| caughtTrapId == requiredFullTrapId)
					{
						caught++;
					}
					Rs2Inventory.dropAll(BIRD_HUNTER_DISPOSABLE_ITEMS);
					log.info("League bird snaring progress: destination={} "
							+ "target={} caughtTrapId={} caught={}/{} attempts={}",
						destination,
						birdName,
						caughtTrapId,
						caught,
						requiredCatches,
						resolvedTraps);
					resolvedAny = true;
					lastResolutionAt = System.currentTimeMillis();
					if (caught >= requiredCatches)
					{
						break;
					}
					continue;
				}

				GameObject failedTrap = findBirdTrapObject(
					trapTile,
					ObjectID.HUNTING_OJIBWAY_TRAP_BROKEN);
				if (failedTrap != null)
				{
					int snaresBefore = Rs2Inventory.itemQuantity(
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
					boolean dismantled = Rs2GameObject.interact(
						failedTrap,
						"Dismantle",
						false);
					if (!dismantled
						|| !waitForBirdSnareRecovery(
							trapTile,
							snaresBefore + 1))
					{
						failed = true;
						break;
					}
					activeTraps.remove(trapTile);
					resolvedTraps++;
					resolvedAny = true;
					lastResolutionAt = System.currentTimeMillis();
				}
			}

			if (failed || caught >= requiredCatches)
			{
				break;
			}
			if (!resolvedAny
				&& System.currentTimeMillis() - lastResolutionAt > 180_000)
			{
				log.info("League bird traps timed out: destination={} target={} "
						+ "active={} caught={}/{}",
					destination,
					birdName,
					activeTraps.size(),
					caught,
					requiredCatches);
				failed = true;
				break;
			}
			setStatus("Monitoring " + activeTraps.size() + "/" + trapLimit
				+ " " + birdName + " traps: " + caught + "/" + requiredCatches);
			sleep(600);
		}

		boolean recoveredAll = cleanupBirdSnares(
			activeTraps,
			startingSnareCount);
		return !failed && caught >= requiredCatches && recoveredAll;
	}

	private WorldPoint locateBirdHuntingCenter(
		String birdName,
		WorldPoint searchCenter)
	{
		WorldPoint[] searchWaypoints = {
			searchCenter,
			searchCenter.dx(18),
			searchCenter.dx(-18),
			searchCenter.dy(18),
			searchCenter.dy(-18),
			searchCenter.dx(18).dy(18),
			searchCenter.dx(-18).dy(18),
			searchCenter.dx(18).dy(-18),
			searchCenter.dx(-18).dy(-18)
		};

		for (WorldPoint waypoint : searchWaypoints)
		{
			Rs2NpcModel bird = findNpc(birdName);
			if (bird == null)
			{
				WorldPoint current = Rs2Player.getWorldLocation();
				if (current == null || current.distanceTo2D(waypoint) > 10)
				{
					setStatus("Searching for " + birdName);
					boolean walked = Rs2Walker.walkTo(waypoint, 6);
					current = Rs2Player.getWorldLocation();
					if (!walked && (current == null
						|| current.distanceTo2D(waypoint) > 10))
					{
						continue;
					}
				}
				bird = findNpc(birdName);
			}

			if (bird == null || bird.getWorldLocation() == null)
			{
				continue;
			}

			WorldPoint birdTile = bird.getWorldLocation();
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(birdTile) > 8)
			{
				setStatus("Moving beside " + birdName);
				Rs2Walker.walkTo(birdTile, 5);
				current = Rs2Player.getWorldLocation();
				Rs2NpcModel nearbyBird = findNpc(birdName);
				if (nearbyBird == null
					|| nearbyBird.getWorldLocation() == null)
				{
					continue;
				}
				bird = nearbyBird;
				if (bird.getWorldLocation() != null)
				{
					birdTile = bird.getWorldLocation();
				}
			}

			if (current != null && current.distanceTo2D(birdTile) <= 10)
			{
				log.info("League bird hunting area verified: target={} "
						+ "npcId={} npcIndex={} birdTile={} player={} "
						+ "searchCenter={}",
					birdName,
					bird.getId(),
					bird.getIndex(),
					birdTile,
					current,
					searchCenter);
				return birdTile;
			}
		}

		log.info("League bird hunting area unavailable: target={} "
				+ "searchCenter={} player={}; no trap placed",
			birdName,
			searchCenter,
			Rs2Player.getWorldLocation());
		return null;
	}

	private int hunterTrapLimit()
	{
		int hunterLevel = Math.max(1, Rs2Player.getRealSkillLevel(Skill.HUNTER));
		return Math.min(5, 1 + hunterLevel / 20);
	}

	private void placeBirdSnares(
		WorldPoint huntingTile,
		int trapLimit,
		Map<WorldPoint, Long> activeTraps,
		String birdName,
		int caught,
		int requiredCatches)
	{
		for (int[] offset : BIRD_TRAP_PLACEMENT_OFFSETS)
		{
			if (activeTraps.size() >= trapLimit
				|| !Rs2Inventory.hasItem(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE))
			{
				break;
			}

			WorldPoint placementTile =
				huntingTile.dx(offset[0]).dy(offset[1]);
			if (activeTraps.containsKey(placementTile)
				|| findBirdTrapObject(
					placementTile,
					BIRD_TRAP_STATE_IDS) != null)
			{
				continue;
			}

			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(placementTile) > 1)
			{
				Rs2Walker.walkTo(placementTile, 1);
				current = Rs2Player.getWorldLocation();
				if (current == null || current.distanceTo2D(placementTile) > 1)
				{
					continue;
				}
			}

			WorldPoint trapTile = current;
			if (activeTraps.containsKey(trapTile)
				|| findBirdTrapObject(trapTile, BIRD_TRAP_STATE_IDS) != null)
			{
				continue;
			}

			int snaresBefore = Rs2Inventory.itemQuantity(
				ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
			setStatus("Placing " + (activeTraps.size() + 1) + "/"
				+ trapLimit + " " + birdName + " traps: "
				+ caught + "/" + requiredCatches);
			boolean invoked = Rs2Inventory.interact(
				ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
				"Lay");
			boolean consumed = invoked && sleepUntil(
				() -> Rs2Inventory.itemQuantity(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE) < snaresBefore,
				6_000);
			if (consumed)
			{
				activeTraps.put(trapTile, System.currentTimeMillis());
				log.info("League bird trap placed: tile={} active={}/{} "
						+ "hunterLevel={}",
					trapTile,
					activeTraps.size(),
					trapLimit,
					Rs2Player.getRealSkillLevel(Skill.HUNTER));
			}
		}
	}

	private boolean waitForBirdSnareRecovery(
		WorldPoint trapTile,
		int expectedSnareCount)
	{
		boolean recovered = sleepUntil(
			() -> Rs2Inventory.itemQuantity(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE)
					>= expectedSnareCount
				&& findBirdTrapObject(
					trapTile,
					BIRD_TRAP_STATE_IDS) == null,
			12_000);
		if (recovered)
		{
			return true;
		}

		if (findBirdTrapObject(trapTile, BIRD_TRAP_STATE_IDS) == null
			&& Rs2GroundItem.exists(
				ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
				5)
			&& Rs2GroundItem.loot(
				ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
				5))
		{
			recovered = sleepUntil(
				() -> Rs2Inventory.itemQuantity(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE)
					>= expectedSnareCount,
				5_000);
		}
		if (!recovered)
		{
			log.info("League bird snare recovery failed: trapTile={} "
					+ "expectedInventory={} actualInventory={} object={} player={}",
				trapTile,
				expectedSnareCount,
				Rs2Inventory.itemQuantity(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE),
				findBirdTrapObject(trapTile, BIRD_TRAP_STATE_IDS),
				Rs2Player.getWorldLocation());
		}
		return recovered;
	}

	private boolean cleanupBirdSnares(
		Map<WorldPoint, Long> activeTraps,
		int expectedFinalSnareCount)
	{
		long deadline = System.currentTimeMillis() + 45_000;
		while (!activeTraps.isEmpty() && System.currentTimeMillis() < deadline)
		{
			for (WorldPoint trapTile : new ArrayList<>(activeTraps.keySet()))
			{
				GameObject fullTrap =
					findBirdTrapObject(trapTile, BIRD_TRAP_FULL_IDS);
				GameObject trap = fullTrap != null
					? fullTrap
					: findBirdTrapObject(
						trapTile,
						ObjectID.HUNTING_OJIBWAY_TRAP,
						ObjectID.HUNTING_OJIBWAY_TRAP_BROKEN);
				if (trap == null)
				{
					int snaresBefore = Rs2Inventory.itemQuantity(
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
					if (Rs2GroundItem.exists(
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
						8)
						&& Rs2GroundItem.loot(
							ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
							8)
						&& sleepUntil(
							() -> Rs2Inventory.itemQuantity(
								ItemID.HUNTING_OJIBWAY_BIRD_SNARE)
								> snaresBefore,
							5_000))
					{
						activeTraps.remove(trapTile);
					}
					continue;
				}

				int snaresBefore = Rs2Inventory.itemQuantity(
					ItemID.HUNTING_OJIBWAY_BIRD_SNARE);
				String action = fullTrap != null ? "Check" : "Dismantle";
				if (Rs2GameObject.interact(trap, action, false)
					&& waitForBirdSnareRecovery(
						trapTile,
						snaresBefore + 1))
				{
					activeTraps.remove(trapTile);
				}
			}
			if (!activeTraps.isEmpty())
			{
				sleep(600);
			}
		}

		boolean recoveredAll = activeTraps.isEmpty()
			&& Rs2Inventory.itemQuantity(
				ItemID.HUNTING_OJIBWAY_BIRD_SNARE)
				>= expectedFinalSnareCount;
		log.info("League bird trap cleanup: recoveredAll={} remaining={} "
				+ "expectedInventory={} actualInventory={} player={}",
			recoveredAll,
			activeTraps.keySet(),
			expectedFinalSnareCount,
			Rs2Inventory.itemQuantity(ItemID.HUNTING_OJIBWAY_BIRD_SNARE),
			Rs2Player.getWorldLocation());
		return recoveredAll;
	}

	private GameObject findBirdTrapObject(WorldPoint trapTile, int... objectIds)
	{
		if (trapTile == null)
		{
			return null;
		}
		for (int objectId : objectIds)
		{
			GameObject trap = Rs2GameObject.getGameObject(
				object -> object.getId() == objectId
					&& trapTile.equals(object.getWorldLocation()),
				trapTile,
				1);
			if (trap != null)
			{
				return trap;
			}
		}
		return null;
	}

	private boolean plantAllotmentSeeds()
	{
		boolean usePotatoSeeds =
			currentItemQuantity(ItemID.POTATO_SEED)
				+ knownBankQuantity(ItemID.POTATO_SEED) >= 3;
		String seedName = usePotatoSeeds ? "Potato seed" : "Onion seed";
		int seedId = usePotatoSeeds ? ItemID.POTATO_SEED : ItemID.ONION_SEED;
		if (!ensureInventoryItems(
				new ShopRequirement("Rake", ItemID.RAKE, 1),
				new ShopRequirement("Seed dibber", ItemID.DIBBER, 1),
				new ShopRequirement(seedName, seedId, 3)))
		{
			return false;
		}

		for (String destination : FARMING_PATCH_DESTINATIONS)
		{
			if (!hasKnownDestination(destination) || !travelTo(destination))
			{
				continue;
			}

			GameObject weedyPatch = findFarmingPatches("Allotment", "Rake").stream()
				.findFirst()
				.orElse(null);
			if (weedyPatch != null)
			{
				setStatus("Raking an allotment patch");
				WorldPoint patchTile = weedyPatch.getWorldLocation();
				boolean invoked = Rs2GameObject.interact(weedyPatch, "Rake", false);
				boolean fullyRaked = invoked && sleepUntil(
					() -> findFarmingPatches("Allotment", "Rake").stream()
						.noneMatch(patch -> patch.getWorldLocation().equals(patchTile)),
					20_000);
				log.info("League farming allotment rake: destination={} invoked={} "
						+ "fullyRaked={} patch={} player={}",
					destination,
					invoked,
					fullyRaked,
					patchTile,
					Rs2Player.getWorldLocation());
			}

			List<GameObject> candidates = findFarmingPatches("Allotment", null);
			if (candidates.isEmpty())
			{
				log.info("League farming allotment unavailable: destination={} player={} "
						+ "nearbyPatches={}",
					destination,
					Rs2Player.getWorldLocation(),
					describeFarmingPatches());
				continue;
			}

			for (GameObject patch : candidates)
			{
				if (Rs2GameObject.hasAction(patch, "Rake"))
				{
					continue;
				}
				setStatus("Planting " + seedName.toLowerCase(Locale.ROOT) + "s");
				int seedsBefore = Rs2Inventory.itemQuantity(seedId);
				boolean invoked =
					Rs2Inventory.useUnNotedItemOnObject(seedName, patch);
				boolean consumed = invoked && sleepUntil(
					() -> Rs2Inventory.itemQuantity(seedId) < seedsBefore,
					8_000);
				log.info("League farming plant: destination={} seed={} invoked={} consumed={} "
						+ "before={} after={} patchId={} patch={} player={}",
					destination,
					seedName,
					invoked,
					consumed,
					seedsBefore,
					Rs2Inventory.itemQuantity(seedId),
					patch.getId(),
					patch.getWorldLocation(),
					Rs2Player.getWorldLocation());
				if (consumed)
				{
					return true;
				}
			}
		}
		return false;
	}

	private boolean rakeFlowerPatch()
	{
		if (!ensureInventoryItem("Rake", ItemID.RAKE, 1))
		{
			return false;
		}

		for (String destination : FARMING_PATCH_DESTINATIONS)
		{
			if (!hasKnownDestination(destination) || !travelTo(destination))
			{
				continue;
			}
			GameObject flowerPatch = findFarmingPatches("Flower patch", "Rake").stream()
				.findFirst()
				.orElse(null);
			if (flowerPatch == null)
			{
				log.info("League farming flower patch not rakeable: destination={} player={} "
						+ "nearbyPatches={}",
					destination,
					Rs2Player.getWorldLocation(),
					describeFarmingPatches());
				continue;
			}

			setStatus("Raking a flower patch");
			WorldPoint patchTile = flowerPatch.getWorldLocation();
			boolean invoked = Rs2GameObject.interact(flowerPatch, "Rake", false);
			boolean raked = invoked && sleepUntil(
				() -> findFarmingPatches("Flower patch", "Rake").stream()
					.noneMatch(patch -> patch.getWorldLocation().equals(patchTile)),
				20_000);
			log.info("League farming rake: destination={} invoked={} raked={} "
					+ "patchId={} patch={} player={}",
				destination,
				invoked,
				raked,
				flowerPatch.getId(),
				patchTile,
				Rs2Player.getWorldLocation());
			if (raked)
			{
				return true;
			}
		}
		return false;
	}

	private List<GameObject> findFarmingPatches(String expectedName, String action)
	{
		return Rs2GameObject.getGameObjects(object ->
			Rs2GameObject.getCompositionName(object)
				.map(name -> name.equalsIgnoreCase(expectedName))
				.orElse(false)
				&& (action == null || Rs2GameObject.hasAction(object, action)));
	}

	private String describeFarmingPatches()
	{
		List<String> descriptions = new java.util.ArrayList<>();
		for (GameObject object : Rs2GameObject.getGameObjects())
		{
			String name = Rs2GameObject.getCompositionName(object).orElse("");
			if (!name.toLowerCase(Locale.ROOT).contains("patch")
				&& !name.equalsIgnoreCase("Allotment"))
			{
				continue;
			}
			descriptions.add(name
				+ "#" + object.getId()
				+ "@" + object.getWorldLocation()
				+ "(rake=" + Rs2GameObject.hasAction(object, "Rake") + ")");
		}
		return descriptions.toString();
	}

	private void stopCurrentSkillingAction()
	{
		WorldPoint current = Rs2Player.getWorldLocation();
		WorldPoint stopTile = current == null
			? null
			: Rs2Tile.getReachableTilesFromTile(current, 1).entrySet().stream()
				.filter(entry -> entry.getValue() == 1)
				.map(Map.Entry::getKey)
				.findFirst()
				.orElse(null);
		boolean clicked = stopTile != null && Rs2Walker.walkFastCanvas(stopTile);
		if (!clicked && stopTile != null)
		{
			clicked = Rs2Walker.walkTo(stopTile, 0);
		}
		log.info("League task post-action stop: clicked={} from={} to={}",
			clicked, current, stopTile);
		if (clicked)
		{
			sleep(600);
		}
	}

	private boolean chopNormalLogs()
	{
		if (!ensureInventoryItem("Steel axe", ItemID.STEEL_AXE, 1)
			|| !travelTo("Lumbridge"))
		{
			return false;
		}

		setStatus("Chopping logs");
		int before = Rs2Inventory.itemQuantity(ItemID.LOGS);
		return Rs2GameObject.interact("Tree", "Chop down")
			&& sleepUntil(() -> Rs2Inventory.itemQuantity(ItemID.LOGS) > before, 12_000);
	}

	private boolean burnNormalLogs()
	{
		if (!ensureInventoryItems(
				new ShopRequirement("Tinderbox", ItemID.TINDERBOX, 1),
				new ShopRequirement("Steel axe", ItemID.STEEL_AXE, 1))
			|| !travelTo("Lumbridge"))
		{
			return false;
		}
		if (!Rs2Inventory.hasItem(ItemID.LOGS))
		{
			setStatus("Chopping logs");
			int before = Rs2Inventory.itemQuantity(ItemID.LOGS);
			if (!Rs2GameObject.interact("Tree", "Chop down")
				|| !sleepUntil(() -> Rs2Inventory.itemQuantity(ItemID.LOGS) > before, 12_000))
			{
				return false;
			}
		}

		setStatus("Lighting logs");
		int before = Rs2Inventory.itemQuantity(ItemID.LOGS);
		return Rs2Inventory.combine(ItemID.TINDERBOX, ItemID.LOGS)
			&& sleepUntil(() -> Rs2Inventory.itemQuantity(ItemID.LOGS) < before, 8_000);
	}

	private boolean burnOakLogs()
	{
		if (!ensureInventoryItems(
				new ShopRequirement("Tinderbox", ItemID.TINDERBOX, 1),
				new ShopRequirement("Oak logs", ItemID.OAK_LOGS, 1))
			|| !travelTo("Lumbridge"))
		{
			return false;
		}

		setStatus("Lighting oak logs");
		int before = Rs2Inventory.itemQuantity(ItemID.OAK_LOGS);
		return Rs2Inventory.combine(ItemID.TINDERBOX, ItemID.OAK_LOGS)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.OAK_LOGS) < before,
				8_000);
	}

	private boolean buryBones(int amount)
	{
		if (!ensureInventoryItem("Bones", ItemID.BONES, amount))
		{
			return false;
		}

		int buried = 0;
		while (buried < amount && Rs2Inventory.hasItem(ItemID.BONES))
		{
			int before = Rs2Inventory.itemQuantity(ItemID.BONES);
			setStatus("Burying bones: " + buried + "/" + amount);
			if (!Rs2Inventory.interact(ItemID.BONES, "Bury")
				|| !sleepUntil(
					() -> Rs2Inventory.itemQuantity(ItemID.BONES) < before,
					4_000))
			{
				return false;
			}
			buried += before - Rs2Inventory.itemQuantity(ItemID.BONES);
		}
		return buried >= amount;
	}

	private boolean cleanHerbs(
		String grimyName,
		int grimyId,
		int cleanId,
		int amount)
	{
		int cleaned = 0;
		while (cleaned < amount)
		{
			if (Rs2Inventory.emptySlotCount() == 0
				&& !bankInventoryForHerbCleaning(grimyId, cleanId))
			{
				return false;
			}

			int capacity = Rs2Inventory.itemQuantity(grimyId)
				+ Rs2Inventory.emptySlotCount();
			int batch = Math.min(amount - cleaned, capacity);
			if (batch <= 0
				|| !ensureInventoryItem(grimyName, grimyId, batch))
			{
				return false;
			}

			int batchTarget = cleaned + batch;
			while (cleaned < batchTarget)
			{
				int before = Rs2Inventory.itemQuantity(grimyId);
				setStatus("Cleaning " + grimyName + ": "
					+ cleaned + "/" + amount);
				if (!Rs2Inventory.interact(grimyId, "Clean")
					|| !sleepUntil(
						() -> Rs2Inventory.itemQuantity(grimyId) < before,
						3_000))
				{
					return false;
				}
				cleaned += before - Rs2Inventory.itemQuantity(grimyId);
			}
		}
		return cleaned >= amount;
	}

	private boolean bankInventoryForHerbCleaning(int grimyId, int cleanId)
	{
		if (!travelTo("League Home") || !Rs2Bank.openBank())
		{
			return false;
		}
		try
		{
			captureOpenBankSnapshot();
			setStatus("Banking cleaned herbs");
			boolean deposited = Rs2Bank.depositAllExcept(
				ItemID.COINS,
				grimyId);
			if (deposited)
			{
				sleepUntil(() -> Rs2Inventory.emptySlotCount() > 0, 4_000);
			}
			captureOpenBankSnapshot();
			return Rs2Inventory.emptySlotCount() > 0
				&& !Rs2Inventory.hasItem(cleanId);
		}
		finally
		{
			Rs2Bank.closeBank();
		}
	}

	private boolean obtainCleanHerb(
		String cleanName,
		int cleanId,
		String grimyName,
		int grimyId)
	{
		if (Rs2Inventory.hasItem(cleanId))
		{
			return true;
		}
		if (canAcquireItem(cleanName, cleanId)
			&& ensureInventoryItem(cleanName, cleanId, 1))
		{
			return true;
		}
		if (!ensureInventoryItem(grimyName, grimyId, 1))
		{
			return false;
		}

		int cleanBefore = Rs2Inventory.itemQuantity(cleanId);
		setStatus("Cleaning " + grimyName);
		return Rs2Inventory.interact(grimyId, "Clean")
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(cleanId) > cleanBefore,
				3_000);
	}

	private boolean butterPotato()
	{
		if (!ensureInventoryItems(
			new ShopRequirement(
				"Baked potato",
				ItemID.POTATO_BAKED,
				1),
			new ShopRequirement(
				"Pat of butter",
				ItemID.POT_OF_BUTTER,
				1)))
		{
			return false;
		}
		int before = Rs2Inventory.itemQuantity(ItemID.POTATO_BUTTER);
		setStatus("Buttering a potato");
		return Rs2Inventory.combine(
				ItemID.POTATO_BAKED,
				ItemID.POT_OF_BUTTER)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.POTATO_BUTTER)
					> before,
				5_000);
	}

	private boolean dyePurpleCape()
	{
		if (!ensureInventoryItems(
			new ShopRequirement("Purple dye", ItemID.PURPLEDYE, 1),
			new ShopRequirement("Blue cape", ItemID.BLUE_CAPE, 1)))
		{
			return false;
		}
		int before = Rs2Inventory.itemQuantity(ItemID.PURPLE_CAPE);
		setStatus("Dyeing a cape purple");
		return Rs2Inventory.combine(ItemID.PURPLEDYE, ItemID.BLUE_CAPE)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.PURPLE_CAPE) > before,
				5_000);
	}

	private boolean makePotion(
		String cleanHerbName,
		int cleanHerbId,
		String grimyHerbName,
		int grimyHerbId,
		int unfinishedPotionId,
		String secondaryName,
		int secondaryId,
		int potionId,
		boolean drink)
	{
		if (Rs2Inventory.hasItem(potionId))
		{
			return !drink || drinkPotion(potionId);
		}
		if (!obtainCleanHerb(
				cleanHerbName,
				cleanHerbId,
				grimyHerbName,
				grimyHerbId)
			|| !ensureInventoryItem(
				"Vial of water",
				ItemID.VIAL_WATER,
				1))
		{
			return false;
		}
		boolean obtainedSecondary =
			secondaryId == ItemID.UNICORN_HORN_DUST
				? obtainUnicornHornDust()
				: ensureInventoryItem(secondaryName, secondaryId, 1);
		if (!obtainedSecondary)
		{
			return false;
		}

		int unfinishedBefore =
			Rs2Inventory.itemQuantity(unfinishedPotionId);
		setStatus("Making unfinished potion");
		if (!combineThroughMakeX(
				cleanHerbId,
				ItemID.VIAL_WATER,
				unfinishedPotionId,
				unfinishedBefore))
		{
			return false;
		}

		int potionBefore = Rs2Inventory.itemQuantity(potionId);
		setStatus("Finishing potion");
		boolean made = combineThroughMakeX(
			unfinishedPotionId,
			secondaryId,
			potionId,
			potionBefore);
		return made && (!drink || drinkPotion(potionId));
	}

	private boolean combineThroughMakeX(
		int firstItemId,
		int secondItemId,
		int outputItemId,
		int outputBefore)
	{
		if (!Rs2Inventory.combine(firstItemId, secondItemId)
			|| !sleepUntil(
				() -> Rs2Inventory.itemQuantity(outputItemId) > outputBefore
					|| Rs2Widget.isProductionWidgetOpen(),
				5_000))
		{
			return false;
		}
		if (Rs2Inventory.itemQuantity(outputItemId) > outputBefore)
		{
			return true;
		}
		if (!invokeMakeXProduct(outputItemId))
		{
			return false;
		}
		return sleepUntil(
			() -> Rs2Inventory.itemQuantity(outputItemId) > outputBefore,
			8_000);
	}

	private boolean invokeMakeXProduct(int outputItemId)
	{
		Widget matchingProduct = null;
		Widget fallbackProduct = null;
		for (int componentId = InterfaceID.Skillmulti.A;
			componentId <= InterfaceID.Skillmulti.R;
			componentId++)
		{
			Widget widget = Rs2Widget.getWidget(componentId);
			if (widget == null || widget.isHidden() || !hasAction(widget, "Make"))
			{
				continue;
			}
			if (fallbackProduct == null)
			{
				fallbackProduct = widget;
			}
			if (containsItem(widget, outputItemId))
			{
				matchingProduct = widget;
				break;
			}
		}

		Widget product = matchingProduct != null
			? matchingProduct
			: fallbackProduct;
		if (product == null)
		{
			log.warn("Make-X widget is open, but no visible product with a Make action "
				+ "was found for output item {}", outputItemId);
			return false;
		}

		Rectangle bounds = product.getBounds();
		String target = product.getName() == null ? "" : product.getName();
		log.info("League Make-X packet: outputItemId={} param0=-1 param1={} "
				+ "identifier=1 itemId=-1 target={}",
			outputItemId, product.getId(), target);
		Microbot.doInvoke(new NewMenuEntry()
				.param0(-1)
				.param1(product.getId())
				.opcode(MenuAction.CC_OP.getId())
				.identifier(1)
				.itemId(-1)
				.option("Make")
				.target(target)
				.worldViewId(-1)
				.widget(product),
			bounds == null ? new Rectangle(1, 1) : bounds);
		return true;
	}

	private static boolean hasAction(Widget widget, String expectedAction)
	{
		String[] actions = widget.getActions();
		if (actions == null)
		{
			return false;
		}
		for (String action : actions)
		{
			if (action != null && action.equalsIgnoreCase(expectedAction))
			{
				return true;
			}
		}
		return false;
	}

	private static boolean containsItem(Widget widget, int itemId)
	{
		if (widget.getItemId() == itemId)
		{
			return true;
		}
		Widget[] children = widget.getChildren();
		if (children == null)
		{
			return false;
		}
		for (Widget child : children)
		{
			if (child != null && child.getItemId() == itemId)
			{
				return true;
			}
		}
		return false;
	}

	private boolean obtainUnicornHornDust()
	{
		if (Rs2Inventory.hasItem(ItemID.UNICORN_HORN_DUST)
			|| withdrawBankItemIfPresent(
				"Unicorn horn dust",
				ItemID.UNICORN_HORN_DUST,
				1))
		{
			return true;
		}
		if (!ensureInventoryItem(
			"Pestle and mortar",
			ItemID.PESTLE_AND_MORTAR,
			1))
		{
			return false;
		}

		if (!Rs2Inventory.hasItem(ItemID.UNICORN_HORN)
			&& !withdrawBankItemIfPresent(
				"Unicorn horn",
				ItemID.UNICORN_HORN,
				1))
		{
			if (Rs2Inventory.isFull()
				|| Rs2Player.getHealthPercentage() > 0
					&& Rs2Player.getHealthPercentage() < 35
				|| !travelTo("Edgeville"))
			{
				return false;
			}

			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null
				|| current.getPlane() != EDGEVILLE_UNICORN_SPOT.getPlane()
				|| current.distanceTo2D(EDGEVILLE_UNICORN_SPOT) > 12)
			{
				setStatus("Walking to an Edgeville unicorn");
				boolean walked = Rs2Walker.walkTo(EDGEVILLE_UNICORN_SPOT, 6);
				current = Rs2Player.getWorldLocation();
				if (!walked && (current == null
					|| current.getPlane() != EDGEVILLE_UNICORN_SPOT.getPlane()
					|| current.distanceTo2D(EDGEVILLE_UNICORN_SPOT) > 12))
				{
					return false;
				}
			}

			setStatus("Killing a unicorn for its horn");
			Rs2NpcModel unicorn = findNpc("Unicorn");
			if (unicorn == null || !Rs2Npc.attack(unicorn))
			{
				return false;
			}
			boolean engaged = sleepUntil(
				() -> unicorn.isDead() || Rs2Player.isInCombat(),
				5_000);
			if (!engaged
				|| !unicorn.isDead() && !sleepUntil(unicorn::isDead, 35_000)
				|| !sleepUntil(
					() -> Rs2GroundItem.exists(ItemID.UNICORN_HORN, 12),
					5_000)
				|| !Rs2GroundItem.loot(ItemID.UNICORN_HORN, 12)
				|| !sleepUntil(
					() -> Rs2Inventory.hasItem(ItemID.UNICORN_HORN),
					5_000))
			{
				return false;
			}
		}

		int dustBefore = Rs2Inventory.itemQuantity(
			ItemID.UNICORN_HORN_DUST);
		setStatus("Grinding the unicorn horn");
		boolean ground = Rs2Inventory.combine(
			ItemID.PESTLE_AND_MORTAR,
			ItemID.UNICORN_HORN)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(
					ItemID.UNICORN_HORN_DUST) > dustBefore,
				5_000);
		log.info(
			"League unicorn horn workflow: ground={} horn={} dust={} pestle={}",
			ground,
			Rs2Inventory.itemQuantity(ItemID.UNICORN_HORN),
			Rs2Inventory.itemQuantity(ItemID.UNICORN_HORN_DUST),
			Rs2Inventory.itemQuantity(ItemID.PESTLE_AND_MORTAR));
		return ground;
	}

	private boolean drinkPotion(int potionId)
	{
		int before = Rs2Inventory.itemQuantity(potionId);
		setStatus("Drinking strength potion");
		return Rs2Inventory.interact(potionId, "Drink")
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(potionId) < before,
				4_000);
	}

	private boolean cutGem(
		String uncutName,
		int uncutId,
		int cutId,
		int attempts)
	{
		if (!ensureInventoryItems(
			new ShopRequirement("Chisel", ItemID.CHISEL, 1),
			new ShopRequirement(uncutName, uncutId, attempts)))
		{
			return false;
		}

		int cutBefore = Rs2Inventory.itemQuantity(cutId);
		while (Rs2Inventory.hasItem(uncutId))
		{
			int uncutBefore = Rs2Inventory.itemQuantity(uncutId);
			setStatus("Cutting: " + uncutName);
			if (!Rs2Inventory.combine(ItemID.CHISEL, uncutId)
				|| !sleepUntil(
					() -> Rs2Inventory.itemQuantity(cutId) > cutBefore
						|| Rs2Inventory.itemQuantity(uncutId) < uncutBefore,
					5_000))
			{
				return false;
			}
			if (Rs2Inventory.itemQuantity(cutId) > cutBefore)
			{
				return true;
			}
		}
		return false;
	}

	private boolean fletchCountedWoodProduct(
		String logName,
		int logId,
		String treeName,
		String woodcuttingDestination,
		String processingOption,
		int outputId,
		int targetOutput,
		int outputPerLog)
	{
		if (targetOutput <= 0 || outputPerLog <= 0
			|| !ensureInventoryItems(
				new ShopRequirement("Knife", ItemID.KNIFE, 1),
				new ShopRequirement("Steel axe", ItemID.STEEL_AXE, 1)))
		{
			return false;
		}

		int requiredLogs = (targetOutput + outputPerLog - 1) / outputPerLog;
		int bankedLogs = bankWoodcuttingInventoryAndCountLogs(logId);
		if (bankedLogs < 0
			|| bankedLogs < requiredLogs
				&& !gatherLogsToBank(
					logName,
					logId,
					treeName,
					woodcuttingDestination,
					requiredLogs))
		{
			return false;
		}

		int made = 0;
		while (made < targetOutput)
		{
			bankedLogs = bankWoodcuttingInventoryAndCountLogs(logId);
			if (bankedLogs <= 0 || !travelTo("League Home")
				|| !Rs2Bank.openBank())
			{
				return false;
			}

			int batchLogs;
			try
			{
				captureOpenBankSnapshot();
				int remainingLogs =
					(targetOutput - made + outputPerLog - 1) / outputPerLog;
				batchLogs = Math.min(
					remainingLogs,
					Math.min(
						bankedLogs,
						Rs2Inventory.emptySlotCount()));
				if (batchLogs <= 0
					|| !withdrawBankQuantity(logId, batchLogs, bankedLogs)
					|| !sleepUntil(
						() -> Rs2Inventory.itemQuantity(logId) >= batchLogs,
						6_000))
				{
					return false;
				}
				updateKnownBankQuantity(logId, Rs2Bank.count(logId));
			}
			finally
			{
				Rs2Bank.closeBank();
			}

			int outputBefore = Rs2Inventory.itemQuantity(outputId);
			setStatus("Fletching " + processingOption + ": "
				+ made + "/" + targetOutput);
			boolean processed = Rs2Inventory.combine(ItemID.KNIFE, logId)
				&& sleepUntil(Rs2Widget::isProductionWidgetOpen, 5_000)
				&& Rs2Widget.handleProcessingInterface(processingOption)
				&& sleepUntil(
					() -> !Rs2Inventory.hasItem(logId),
					120_000);
			stopCurrentSkillingAction();
			int produced =
				Rs2Inventory.itemQuantity(outputId) - outputBefore;
			if (!processed || produced <= 0)
			{
				return false;
			}
			made += produced;
			log.info("League counted fletching progress: option={} made={}/{} "
					+ "batchLogs={} produced={}",
				processingOption,
				made,
				targetOutput,
				batchLogs,
				produced);
		}
		return true;
	}

	private boolean gatherLogsToBank(
		String logName,
		int logId,
		String treeName,
		String destination,
		int targetBankQuantity)
	{
		int banked = knownBankQuantity(logId);
		while (banked < targetBankQuantity)
		{
			if (Rs2Inventory.isFull())
			{
				banked = bankWoodcuttingInventoryAndCountLogs(logId);
				if (banked < 0 || Rs2Inventory.isFull())
				{
					return false;
				}
			}
			if (!travelTo(destination))
			{
				return false;
			}

			while (!Rs2Inventory.isFull()
				&& banked + Rs2Inventory.itemQuantity(logId)
					< targetBankQuantity)
			{
				GameObject tree = findChoppableTree(treeName);
				if (!walkNearObject(tree))
				{
					log.warn("League woodcutting tree unavailable: name={} "
							+ "destination={} player={}",
						treeName,
						destination,
						Rs2Player.getWorldLocation());
					return false;
				}

				int before = Rs2Inventory.itemQuantity(logId);
				setStatus("Gathering " + logName + ": "
					+ (banked + before) + "/" + targetBankQuantity);
				boolean progressed = Rs2GameObject.interact(
					tree,
					"Chop down")
					&& sleepUntil(
						() -> Rs2Inventory.itemQuantity(logId) > before
							|| Rs2Inventory.isFull(),
						30_000);
				if (!progressed
					|| Rs2Inventory.itemQuantity(logId) <= before)
				{
					return false;
				}
			}

			stopCurrentSkillingAction();
			banked = bankWoodcuttingInventoryAndCountLogs(logId);
			if (banked < 0)
			{
				return false;
			}
		}
		return true;
	}

	private GameObject findChoppableTree(String treeName)
	{
		String species = treeName.toLowerCase(Locale.ROOT)
			.replace(" tree", "")
			.trim();
		return Rs2GameObject.getGameObject(object ->
		{
			String actualName = Rs2GameObject.getCompositionName(object)
				.orElse("")
				.toLowerCase(Locale.ROOT);
			boolean nameMatches = species.equals("tree")
				? actualName.equals("tree")
				: actualName.contains(species);
			return nameMatches
				&& Rs2GameObject.hasAction(object, "Chop down");
		}, 64);
	}

	private int bankWoodcuttingInventoryAndCountLogs(int logId)
	{
		if (!travelTo("League Home") || !Rs2Bank.openBank())
		{
			return -1;
		}
		try
		{
			captureOpenBankSnapshot();
			setStatus("Staging woodcutting supplies");
			Rs2Bank.depositAllExcept(
				ItemID.COINS,
				ItemID.KNIFE,
				ItemID.STEEL_AXE);
			if (!sleepUntil(
					() -> Rs2Inventory.emptySlotCount() >= 25,
					6_000))
			{
				return -1;
			}
			captureOpenBankSnapshot();
			return knownBankQuantity(logId);
		}
		finally
		{
			Rs2Bank.closeBank();
		}
	}

	private boolean processAtHomeObject(
		String inputName,
		int inputId,
		int quantity,
		WorldPoint objectTile,
		String objectName,
		String objectAction,
		String processingOption,
		int outputId,
		String actionStatus)
	{
		return processAtHomeObject(
			new ShopRequirement(inputName, inputId, quantity),
			null,
			objectTile,
			objectName,
			objectAction,
			processingOption,
			outputId,
			actionStatus);
	}

	private boolean processAtHomeObject(
		ShopRequirement first,
		ShopRequirement second,
		WorldPoint objectTile,
		String objectName,
		String objectAction,
		String processingOption,
		int outputId,
		String actionStatus)
	{
		boolean supplied = second == null
			? ensureInventoryItems(first)
			: ensureInventoryItems(first, second);
		if (!supplied || !travelTo("League Home"))
		{
			return false;
		}

		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(objectTile) > 7)
		{
			Rs2Walker.walkTo(objectTile, 4);
			current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(objectTile) > 7)
			{
				return false;
			}
		}

		int before = Rs2Inventory.itemQuantity(outputId);
		setStatus(actionStatus);
		return Rs2GameObject.interact(objectName, objectAction)
			&& sleepUntil(Rs2Widget::isProductionWidgetOpen, 5_000)
			&& Rs2Widget.handleProcessingInterface(processingOption)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(outputId) > before,
				10_000);
	}

	private boolean pickFlax(int amount)
	{
		if (!travelTo("League Home"))
		{
			return false;
		}
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(LEAGUE_HOME_FLAX) > 8)
		{
			Rs2Walker.walkTo(LEAGUE_HOME_FLAX, 4);
		}

		int picked = 0;
		while (picked < amount && !Rs2Inventory.isFull())
		{
			int before = Rs2Inventory.itemQuantity(ItemID.FLAX);
			setStatus("Picking flax: " + picked + "/" + amount);
			if (!Rs2GameObject.interact("Flax", "Pick")
				|| !sleepUntil(
					() -> Rs2Inventory.itemQuantity(ItemID.FLAX) > before,
					5_000))
			{
				return false;
			}
			picked += Rs2Inventory.itemQuantity(ItemID.FLAX) - before;
		}
		return picked >= amount;
	}

	private boolean stealBread()
	{
		if (!travelTo("League Home"))
		{
			return false;
		}
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null
			|| current.distanceTo2D(LEAGUE_HOME_BAKERY_STALL) > 8)
		{
			Rs2Walker.walkTo(LEAGUE_HOME_BAKERY_STALL, 4);
		}

		int before = Rs2Inventory.itemQuantity(ItemID.BREAD);
		setStatus("Stealing bread");
		return Rs2GameObject.interact(
				"Baker's stall (Beginner)",
				"Steal-from")
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.BREAD) > before,
				6_000);
	}

	private boolean mineOre(
		String oreName,
		int oreItemId,
		int[] rockIds,
		int amount,
		int pickaxeId,
		String pickaxeName)
	{
		if (!ensureInventoryItem(pickaxeName, pickaxeId, 1)
			|| !travelTo("Mining: Varrock Mine"))
		{
			return false;
		}

		setStatus("Mining: " + oreName);
		int target = Rs2Inventory.itemQuantity(oreItemId) + amount;
		while (Rs2Inventory.itemQuantity(oreItemId) < target && !Rs2Inventory.isFull())
		{
			int before = Rs2Inventory.itemQuantity(oreItemId);
			if (!Rs2GameObject.interact(rockIds, "Mine")
				|| !sleepUntil(() -> Rs2Inventory.itemQuantity(oreItemId) > before, 12_000))
			{
				return false;
			}
		}
		return Rs2Inventory.itemQuantity(oreItemId) >= target;
	}

	private boolean lightTorch()
	{
		if (!ensureInventoryItems(
			new ShopRequirement("Tinderbox", ItemID.TINDERBOX, 1),
			new ShopRequirement("Unlit torch", ItemID.TORCH_UNLIT, 1)))
		{
			return false;
		}
		int before = Rs2Inventory.itemQuantity(ItemID.TORCH_LIT);
		setStatus("Lighting a torch");
		return Rs2Inventory.combine(ItemID.TINDERBOX, ItemID.TORCH_UNLIT)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.TORCH_LIT) > before,
				5_000);
	}

	private boolean canSupplyRunecraftingEssence()
	{
		return currentItemQuantity(ItemID.BLANKRUNE_HIGH)
				+ knownBankQuantity(ItemID.BLANKRUNE_HIGH)
				+ currentItemQuantity(ItemID.BLANKRUNE)
				+ knownBankQuantity(ItemID.BLANKRUNE) > 0
			|| requirementsMet(Skill.MINING, 30)
				&& canAcquireItem("Iron pickaxe", ItemID.IRON_PICKAXE)
				&& hasKnownDestination("Mining: Pure Essence");
	}

	private boolean craftRune(int riftObjectId, int runeItemId, String runeName)
	{
		boolean hasEssence = Rs2Inventory.hasItem(ItemID.BLANKRUNE_HIGH)
			|| Rs2Inventory.hasItem(ItemID.BLANKRUNE);
		if (!hasEssence)
		{
			hasEssence = withdrawBankItemIfPresent(
				"Pure essence",
				ItemID.BLANKRUNE_HIGH,
				1)
				|| withdrawBankItemIfPresent(
					"Rune essence",
					ItemID.BLANKRUNE,
					1);
		}
		if (!hasEssence)
		{
			if (!ensureInventoryItem(
					"Iron pickaxe",
					ItemID.IRON_PICKAXE,
					1)
				|| Rs2Inventory.isFull()
				|| !travelTo("Mining: Pure Essence"))
			{
				return false;
			}

			int essenceBefore = essenceQuantity();
			setStatus("Mining essence for an " + runeName + " rune");
			if (!Rs2GameObject.interact("Rune essence", "Mine")
				|| !sleepUntil(
					() -> essenceQuantity() > essenceBefore,
					20_000))
			{
				return false;
			}
		}

		int essenceBefore = essenceQuantity();
		int runesBefore = Rs2Inventory.itemQuantity(runeItemId);
		if (!travelTo("Runecrafting: Abyss"))
		{
			return false;
		}

		setStatus("Entering the " + runeName + " rift");
		boolean entered = Rs2GameObject.interact(riftObjectId, "Exit-through");
		if (!entered)
		{
			entered = Rs2GameObject.interact(riftObjectId);
		}
		if (!entered
			|| !sleepUntil(
				() -> Rs2GameObject.exists(ObjectID.RUNETEMPLE_ALTAR_NEW)
					|| Rs2GameObject.exists(
						ObjectID.RUNETEMPLE_ALTAR_OLD),
				12_000))
		{
			return false;
		}

		setStatus("Crafting an " + runeName + " rune");
		boolean crafted = Rs2GameObject.interact(
			ObjectID.RUNETEMPLE_ALTAR_NEW,
			"Craft-rune");
		if (!crafted)
		{
			crafted = Rs2GameObject.interact(
				ObjectID.RUNETEMPLE_ALTAR_OLD,
				"Craft-rune");
		}
		if (!crafted)
		{
			crafted = Rs2GameObject.interact("Altar", "Craft-rune");
		}
		return crafted
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(runeItemId) > runesBefore
					&& essenceQuantity() < essenceBefore,
				10_000);
	}

	private int essenceQuantity()
	{
		return Rs2Inventory.itemQuantity(ItemID.BLANKRUNE_HIGH)
			+ Rs2Inventory.itemQuantity(ItemID.BLANKRUNE);
	}

	private boolean isBasicSkillingTaskReady(String name)
	{
		switch (name)
		{
			case "butter a potato":
				return canAcquireItem(
						"Baked potato",
						ItemID.POTATO_BAKED)
					&& canAcquireItem(
						"Pat of butter",
						ItemID.POT_OF_BUTTER);
			case "bury 6 bones":
				return canAcquireItem("Bones", ItemID.BONES, 6);
			case "burn some oak logs":
				return requirementsMet(Skill.FIREMAKING, 15)
					&& canAcquireItem("Tinderbox", ItemID.TINDERBOX)
					&& canAcquireItem("Oak logs", ItemID.OAK_LOGS)
					&& hasKnownDestination("Lumbridge");
			case "clean a grimy guam":
				return requirementsMet(Skill.HERBLORE, 3)
					&& canAcquireItem(
						"Grimy guam leaf",
						ItemID.UNIDENTIFIED_GUAM);
			case "clean 25 grimy guam leafs":
				return requirementsMet(Skill.HERBLORE, 3)
					&& canAcquireItem(
						"Grimy guam leaf",
						ItemID.UNIDENTIFIED_GUAM,
						25);
			case "clean 15 grimy tarromin":
				return requirementsMet(Skill.HERBLORE, 11)
					&& canAcquireItem(
						"Grimy tarromin",
						ItemID.UNIDENTIFIED_TARROMIN,
						15);
			case "clean 50 grimy cadantine":
				return requirementsMet(Skill.HERBLORE, 65)
					&& canAcquireItem(
						"Grimy cadantine",
						ItemID.UNIDENTIFIED_CADANTINE,
						50);
			case "cook a rabbit in tirannwn":
				return canAcquireItem(
						"Raw rabbit",
						ItemID.RAW_RABBIT,
						5)
					&& hasKnownDestination("Lletya");
			case "cook shrimp":
				return canAcquireItem("Raw shrimps", ItemID.RAW_SHRIMP)
					&& hasKnownDestination("League Home");
			case "create an antipoison":
				return requirementsMet(Skill.HERBLORE, 5)
					&& (canAcquireItem("Marrentill", ItemID.MARENTILL)
						|| canAcquireItem(
							"Grimy marrentill",
							ItemID.UNIDENTIFIED_MARENTILL))
					&& canAcquireItem("Vial of water", ItemID.VIAL_WATER)
					&& canAcquireItem(
						"Pestle and mortar",
						ItemID.PESTLE_AND_MORTAR)
					&& hasKnownDestination("Edgeville");
			case "craft a fire rune":
				return requirementsMet(Skill.RUNECRAFT, 14)
					&& canSupplyRunecraftingEssence()
					&& hasKnownDestination("Runecrafting: Abyss");
			case "cook 50 tuna":
				return requirementsMet(Skill.COOKING, 30)
					&& requirementsMet(Skill.FISHING, 35)
					&& canAcquireItem("Harpoon", ItemID.HARPOON)
					&& hasKnownDestination("Fishing: Catherby")
					&& hasKnownDestination("League Home");
			case "cut a ruby":
				return requirementsMet(Skill.CRAFTING, 34)
					&& canAcquireItem("Chisel", ItemID.CHISEL)
					&& canAcquireItem("Uncut ruby", ItemID.UNCUT_RUBY);
			case "drink a strength potion":
				return requirementsMet(Skill.HERBLORE, 12)
					&& (Rs2Inventory.hasItem(ItemID._3DOSE1STRENGTH)
						|| (canAcquireItem("Tarromin", ItemID.TARROMIN)
							|| canAcquireItem(
								"Grimy tarromin",
								ItemID.UNIDENTIFIED_TARROMIN))
						&& canAcquireItem("Vial of water", ItemID.VIAL_WATER)
						&& canAcquireItem(
							"Limpwurt root",
							ItemID.LIMPWURT_ROOT));
			case "dye a cape purple":
				return canAcquireItem("Purple dye", ItemID.PURPLEDYE)
					&& canAcquireItem("Blue cape", ItemID.BLUE_CAPE);
			case "fletch an oak shortbow":
				return canGatherAndFletch(5, 15, "Lumbridge");
			case "fletch some arrow shafts":
				return canGatherAndFletch(1, 1, "Lumbridge");
			case "fletch 1000 arrow shafts":
				return canGatherAndFletch(1, 1, "Lumbridge");
			case "fletch 25 maple longbow (u)":
				return canGatherAndFletch(
					55,
					45,
					"Woodcutting: Seers Village");
			case "fletch 25 oak stocks":
				return canGatherAndFletch(24, 15, "Lumbridge");
			case "fletch 50 willow longbow (u)":
				return canGatherAndFletch(40, 30, "Draynor Village");
			case "fletch a willow shortbow (u)":
				return canGatherAndFletch(35, 30, "Draynor Village");
			case "make an attack potion":
				return requirementsMet(Skill.HERBLORE, 3)
					&& (canAcquireItem("Guam leaf", ItemID.GUAM_LEAF)
						|| canAcquireItem(
							"Grimy guam leaf",
							ItemID.UNIDENTIFIED_GUAM))
					&& canAcquireItem("Vial of water", ItemID.VIAL_WATER)
					&& canAcquireItem("Eye of newt", ItemID.EYE_OF_NEWT);
			case "pick 6 flax":
				return hasKnownDestination("League Home");
			case "steal some bread":
				return requirementsMet(Skill.THIEVING, 5)
					&& hasKnownDestination("League Home");
			case "smelt a bronze bar":
				return canAcquireItem("Copper ore", ItemID.COPPER_ORE)
					&& canAcquireItem("Tin ore", ItemID.TIN_ORE)
					&& hasKnownDestination("League Home");
			case "smelt an iron bar":
				return requirementsMet(Skill.SMITHING, 15)
					&& canAcquireItem("Iron ore", ItemID.IRON_ORE)
					&& hasKnownDestination("League Home");
			case "spin a ball of wool":
				return canAcquireItem("Wool", ItemID.WOOL)
					&& hasKnownDestination("League Home");
			case "successfully cut a red topaz":
				return requirementsMet(Skill.CRAFTING, 16)
					&& canAcquireItem("Chisel", ItemID.CHISEL)
					&& canAcquireItem(
						"Uncut red topaz",
						ItemID.UNCUT_RED_TOPAZ,
						5);
			case "catch an anchovy":
				return requirementsMet(Skill.FISHING, 15)
					&& canAcquireItem("Small fishing net", ItemID.NET)
					&& hasKnownDestination("Draynor Village");
			case "light a torch":
				return canAcquireItem("Tinderbox", ItemID.TINDERBOX)
					&& canAcquireItem("Unlit torch", ItemID.TORCH_UNLIT);
			case "catch 10 cod":
				return requirementsMet(Skill.FISHING, 23)
					&& canAcquireItem("Big fishing net", ItemID.BIG_NET)
					&& hasKnownDestination("Fishing: Catherby");
			case "catch 20 mackerel":
				return requirementsMet(Skill.FISHING, 16)
					&& canAcquireItem("Big fishing net", ItemID.BIG_NET)
					&& hasKnownDestination("Fishing: Catherby");
			case "catch 100 swordfish":
				return requirementsMet(Skill.FISHING, 50)
					&& canAcquireItem("Harpoon", ItemID.HARPOON)
					&& hasKnownDestination("Fishing: Catherby");
			case "catch 100 tuna":
			case "catch 50 tuna":
				return requirementsMet(Skill.FISHING, 35)
					&& canAcquireItem("Harpoon", ItemID.HARPOON)
					&& hasKnownDestination("Fishing: Catherby");
			case "catch 75 lobsters":
				return requirementsMet(Skill.FISHING, 40)
					&& canAcquireItem("Lobster pot", ItemID.LOBSTER_POT)
					&& hasKnownDestination("Fishing: Catherby");
			case "catch 75 trout":
				return requirementsMet(Skill.FISHING, 20)
					&& canAcquireItem("Fly fishing rod", ItemID.FLY_FISHING_ROD)
					&& canAcquireItem("Feather", ItemID.FEATHER, 200)
					&& hasKnownDestination("Lumbridge");
			case "catch a karambwanji":
				return requirementsMet(Skill.FISHING, 5)
					&& canAcquireItem("Small fishing net", ItemID.NET)
					&& hasKnownDestination("Shilo Village");
			case "obtain a casket from fishing":
				return requirementsMet(Skill.FISHING, 16)
					&& canAcquireItem("Big fishing net", ItemID.BIG_NET)
					&& hasKnownDestination("Fishing: Catherby");
			case "craft leather chaps":
				return requirementsMet(Skill.CRAFTING, 18)
					&& canAcquireItem("Needle", ItemID.NEEDLE)
					&& canAcquireItem("Thread", ItemID.THREAD)
					&& hasKnownDestination("Cows")
					&& hasKnownDestination("Al Kharid");
			case "snare a bird":
			case "catch a crimson swift in the feldip hills":
			case "snare 5 crimson swifts":
				return requirementsMet(Skill.HUNTER, 1)
					&& canAcquireItem(
						"Bird snare",
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
						hunterTrapLimit())
					&& hasKnownDestination("Hunter: Feldip Hills");
			case "catch a cerulean twitch":
				return requirementsMet(Skill.HUNTER, 11)
					&& canAcquireItem(
						"Bird snare",
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
						hunterTrapLimit())
					&& hasKnownDestination("Rock Crabs");
			case "snare 15 tropical wagtails":
				return requirementsMet(Skill.HUNTER, 19)
					&& canAcquireItem(
						"Bird snare",
						ItemID.HUNTING_OJIBWAY_BIRD_SNARE,
						hunterTrapLimit())
					&& hasKnownDestination("Hunter: Feldip Hills");
			case "plant seeds in an allotment patch":
				return canAcquireItem("Rake", ItemID.RAKE)
					&& canAcquireItem("Seed dibber", ItemID.DIBBER)
					&& (canAcquireItem("Potato seed", ItemID.POTATO_SEED, 3)
						|| canAcquireItem("Onion seed", ItemID.ONION_SEED, 3))
					&& hasKnownDestination("Farming: Catherby Herb Patch");
			case "rake a flower patch":
				return canAcquireItem("Rake", ItemID.RAKE)
					&& hasKnownDestination("Farming: Catherby Herb Patch");
			case "chop some logs":
			case "chop some logs with a steel axe":
				return canAcquireItem("Steel axe", ItemID.STEEL_AXE)
					&& hasKnownDestination("Lumbridge");
			case "burn some normal logs":
				return canAcquireItem("Tinderbox", ItemID.TINDERBOX)
					&& canAcquireItem("Steel axe", ItemID.STEEL_AXE)
					&& hasKnownDestination("Lumbridge");
			case "mine 5 tin ore":
			case "mine some clay":
				return canAcquireItem("Iron pickaxe", ItemID.IRON_PICKAXE)
					&& hasKnownDestination("Mining: Varrock Mine");
			case "mine some ore with a steel pickaxe":
				return canAcquireItem("Steel pickaxe", ItemID.STEEL_PICKAXE)
					&& hasKnownDestination("Mining: Varrock Mine");
			case "mine some ore with a rune pickaxe":
				return requirementsMet(Skill.MINING, 41)
					&& canAcquireItem("Rune pickaxe", ItemID.RUNE_PICKAXE)
					&& hasKnownDestination("Mining: Varrock Mine");
			default:
				return false;
		}
	}

	private static boolean isBasicSkillingTask(String name)
	{
		switch (name)
		{
			case "butter a potato":
			case "bury 6 bones":
			case "burn some oak logs":
			case "clean a grimy guam":
			case "clean 25 grimy guam leafs":
			case "clean 15 grimy tarromin":
			case "clean 50 grimy cadantine":
			case "cook a rabbit in tirannwn":
			case "cook shrimp":
			case "create an antipoison":
			case "craft a fire rune":
			case "cook 50 tuna":
			case "cut a ruby":
			case "drink a strength potion":
			case "dye a cape purple":
			case "fletch an oak shortbow":
			case "fletch some arrow shafts":
			case "fletch 1000 arrow shafts":
			case "fletch 25 maple longbow (u)":
			case "fletch 25 oak stocks":
			case "fletch 50 willow longbow (u)":
			case "fletch a willow shortbow (u)":
			case "make an attack potion":
			case "pick 6 flax":
			case "smelt a bronze bar":
			case "smelt an iron bar":
			case "spin a ball of wool":
			case "steal some bread":
			case "successfully cut a red topaz":
			case "catch an anchovy":
			case "catch 10 cod":
			case "catch 100 swordfish":
			case "catch 100 tuna":
			case "catch 20 mackerel":
			case "catch 50 tuna":
			case "catch 75 lobsters":
			case "catch 75 trout":
			case "catch a karambwanji":
			case "obtain a casket from fishing":
			case "craft leather chaps":
			case "snare a bird":
			case "catch a crimson swift in the feldip hills":
			case "snare 5 crimson swifts":
			case "snare 15 tropical wagtails":
			case "catch a cerulean twitch":
			case "plant seeds in an allotment patch":
			case "rake a flower patch":
			case "chop some logs":
			case "chop some logs with a steel axe":
			case "burn some normal logs":
			case "mine 5 tin ore":
			case "mine some clay":
			case "mine some ore with a steel pickaxe":
			case "mine some ore with a rune pickaxe":
			case "light a torch":
				return true;
			default:
				return false;
		}
	}

	private boolean canAcquireItem(String itemName, int itemId)
	{
		return canAcquireItem(itemName, itemId, 1);
	}

	private boolean canGatherAndFletch(
		int fletchingLevel,
		int woodcuttingLevel,
		String woodcuttingDestination)
	{
		return requirementsMet(Skill.FLETCHING, fletchingLevel)
			&& requirementsMet(Skill.WOODCUTTING, woodcuttingLevel)
			&& canAcquireItem("Knife", ItemID.KNIFE)
			&& canAcquireItem("Steel axe", ItemID.STEEL_AXE)
			&& hasKnownDestination(woodcuttingDestination)
			&& hasKnownDestination("League Home");
	}

	private boolean canAcquireItem(String itemName, int itemId, int quantity)
	{
		if (quantity <= 0
			|| currentItemQuantity(itemId) + knownBankQuantity(itemId) >= quantity)
		{
			return true;
		}
		return bankSnapshotLoaded
			&& config.allowShopPurchases()
			&& UniversalShopPolicy.mayProcureItem(itemId)
			&& !NearRealityUniversalShopService.isKnownUnavailable(itemName)
			&& hasKnownDestination("League Home");
	}

	private boolean isCombatTaskReady(String normalizedTaskName)
	{
		CombatTask task = COMBAT_TASKS.get(normalizedTaskName);
		return task != null
			&& requirementsMet(task.skill, task.level)
			&& requiredEquipmentReady(task.requiredItemName, task.requiredItemId)
			&& hasKnownDestination(task.destination);
	}

	private boolean isDirectTaskReady(String normalizedTaskName)
	{
		DirectTask task = DIRECT_TELEPORT_TASKS.get(normalizedTaskName);
		return task != null
			&& requirementsMet(task.skill, task.level)
			&& requiredEquipmentReady(task.requiredItemName, task.requiredItemId)
			&& hasKnownDestination(task.destination);
	}

	private boolean requiredEquipmentReady(String itemName, int itemId)
	{
		if (itemId <= 0 || Rs2Equipment.isWearing(itemId))
		{
			return true;
		}
		return config.allowEquipTasks()
			&& canAcquireItem(itemName, itemId);
	}

	private static boolean isBankTaskReady(String normalizedTaskName)
	{
		BankTask task = BANK_TASKS.get(normalizedTaskName);
		return task != null && hasKnownDestination(task.destination);
	}

	private static boolean requirementsMet(Skill skill, int level)
	{
		return skill == null || level <= 0 || Rs2Player.getRealSkillLevel(skill) >= level;
	}

	private static boolean hasKnownDestination(String destination)
	{
		return destination != null && NearRealityTeleportService.getArrival(destination).isPresent();
	}

	private static Map<String, DirectTask> buildDirectTeleportTasks()
	{
		Map<String, DirectTask> tasks = new HashMap<>();
		tasks.put("cast home teleport",
			new DirectTask("League Home Teleport"));
		tasks.put("enter the taverley dungeon",
			new DirectTask("Taverley Dungeon"));
		tasks.put("enter level 3 of the chasm of fire",
			new DirectTask("Chasm of Fire"));
		tasks.put("enter the brimhaven dungeon",
			new DirectTask("Brimhaven Dungeon"));
		tasks.put("enter the crafting guild",
			new DirectTask(
				"Crafting: Guild",
				Skill.CRAFTING,
				40,
				"Brown apron",
				ItemID.BROWN_APRON));
		tasks.put("enter the farming guild",
			new DirectTask("Farming: Guild", Skill.FARMING, 45));
		tasks.put("enter the fishing guild",
			new DirectTask("Fishing: Guild", Skill.FISHING, 68));
		tasks.put("enter the woodcutting guild",
			new DirectTask("Woodcutting: Guild", Skill.WOODCUTTING, 60));
		tasks.put("visit harmony island",
			new DirectTask("Farming: Harmony Island"));
		tasks.put("visit mos le'harmless",
			new DirectTask("Mos Le Harmless"));
		tasks.put("visit port phasmatys",
			new DirectTask("Farming: Port Phasmatys Herb Patch"));
		tasks.put("visit the tree gnome stronghold",
			new DirectTask("Agility: Gnome Course"));
		return Collections.unmodifiableMap(tasks);
	}

	private static Map<String, BankTask> buildBankTasks()
	{
		Map<String, BankTask> tasks = new HashMap<>();
		tasks.put("bank at land's end",
			new BankTask("Land's End", BankLocation.LANDS_END.getWorldPoint()));
		tasks.put("bank at mount quidamortem",
			new BankTask("Raids I: Chambers of Xeric",
				BankLocation.MOUNT_QUIDAMORTEM.getWorldPoint()));
		tasks.put("use the bank in lletya",
			new BankTask("Lletya", BankLocation.LLETYA.getWorldPoint()));
		tasks.put("use the bank in nardah",
			new BankTask("Nardah", BankLocation.NARDAH.getWorldPoint()));
		tasks.put("use the bank at the mage arena",
			new BankTask("Mage Bank", BankLocation.MAGE_ARENA.getWorldPoint()));
		tasks.put("use the bank on jatizso",
			new BankTask("Jatizso", BankLocation.JATIZSO.getWorldPoint()));
		tasks.put("use the bank on lunar isle",
			new BankTask("Lunar Isle", BankLocation.LUNAR_ISLE.getWorldPoint()));
		tasks.put("use the bank on neitiznot",
			new BankTask("Neitiznot", BankLocation.NEITIZNOT.getWorldPoint()));
		return Collections.unmodifiableMap(tasks);
	}

	private static Map<String, CombatTask> buildCombatTasks()
	{
		Map<String, CombatTask> tasks = new HashMap<>();
		tasks.put("defeat a chicken", new CombatTask("Chickens", "Chicken", 20_000));
		tasks.put("defeat a rat",
			new CombatTask(
				"Lumbridge",
				new WorldPoint(3222, 3215, 0),
				20_000,
				"Rat"));
		tasks.put("defeat a scorpion",
			new CombatTask(
				"Mining: Al-Kharid",
				new WorldPoint(3299, 3288, 0),
				25_000,
				"Scorpion"));
		tasks.put("defeat a scorpion with a mithril spear",
			new CombatTask(
				"Mining: Al-Kharid",
				new WorldPoint(3299, 3288, 0),
				30_000,
				1,
				"Mithril spear",
				ItemID.MITHRIL_SPEAR,
				Skill.ATTACK,
				20,
				"Scorpion"));
		tasks.put("defeat an al kharid warrior",
			new CombatTask(
				"Al Kharid",
				new WorldPoint(3288, 3168, 0),
				30_000,
				"Al-Kharid warrior"));
		tasks.put("defeat a black knight in asgarnia",
			new CombatTask(
				"Taverley Dungeon",
				new WorldPoint(2895, 9693, 0),
				35_000,
				"Black Knight"));
		tasks.put("defeat a hill giant",
			new CombatTask(
				"Taverley Dungeon",
				new WorldPoint(2907, 9735, 0),
				40_000,
				"Hill Giant"));
		tasks.put("defeat a troll in asgarnia",
			new CombatTask(
				"Trolls",
				new WorldPoint(2863, 3595, 0),
				40_000,
				"Mountain troll"));
		tasks.put("defeat a barbarian in kourend",
			new CombatTask(
				"Land's End",
				new WorldPoint(1584, 3434, 0),
				35_000,
				"Barbarian"));
		tasks.put("defeat a fire giant in kandarin",
			new CombatTask(
				"Stronghold Slayer Cave",
				new WorldPoint(2394, 9778, 0),
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Fire giant"));
		tasks.put("defeat a moss giant in tirannwn",
			new CombatTask(
				"Iorwerth Dungeon",
				new WorldPoint(3233, 12437, 0),
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Moss giant"));
		tasks.put("defeat a snail",
			new CombatTask(
				"Mort'Ton",
				MORTTON_SNAIL_AREA,
				30_000,
				"Ochre Blamish Snail",
				"Myre Blamish Snail"));
		tasks.put("defeat a cockatrice in the fremennik province",
			new CombatTask(
				"Fremennik Slayer Dungeon",
				new WorldPoint(2789, 10032, 0),
				45_000,
				1,
				"Mirror shield",
				ItemID.SLAYER_MIRROR_SHIELD,
				Skill.SLAYER,
				25,
				"Cockatrice"));
		tasks.put("defeat a pyrefiend in the fremennik province",
			new CombatTask(
				"Fremennik Slayer Dungeon",
				new WorldPoint(2765, 10005, 0),
				new WorldPoint[] {
					new WorldPoint(2800, 10018, 0),
					new WorldPoint(2792, 10033, 0)
				},
				40_000,
				1,
				"",
				-1,
				Skill.SLAYER,
				30,
				"Pyrefiend"));
		tasks.put("defeat a frog",
			new CombatTask(
				"Lumbridge Swamp Dungeon",
				new WorldPoint(3166, 3177, 0),
				20_000,
				"Frog"));
		tasks.put("defeat a billy goat",
			new CombatTask(
				"Nardah",
				new WorldPoint(3413, 2888, 0),
				25_000,
				"Billy Goat"));
		tasks.put("defeat a port sarim prisoner",
			new CombatTask(
				"Port Sarim",
				new WorldPoint(3014, 3191, 0),
				30_000,
				"Pirate",
				"Thief",
				"Mugger",
				"Wormbrain"));
		tasks.put("defeat a snake in karamja",
			new CombatTask(
				"Brimhaven",
				new WorldPoint(2754, 3171, 0),
				25_000,
				"Snake"));
		tasks.put("defeat 5 bunnies",
			new CombatTask(
				"Rock Crabs",
				new WorldPoint(2738, 3636, 0),
				20_000,
				5,
				"",
				-1,
				null,
				0,
				"Bunny"));
		tasks.put("defeat 5 creatures with a mace",
			new CombatTask(
				"Chickens",
				null,
				20_000,
				5,
				"Dragon mace",
				1434,
				Skill.ATTACK,
				60,
				"Chicken"));
		tasks.put("defeat a rock crab in the fremennik province",
			new CombatTask("Rock Crabs", "Rock Crab", 45_000));
		tasks.put("defeat a seagull",
			new CombatTask("Port Sarim", "Seagull", 20_000));
		tasks.put("defeat a rooster",
			new CombatTask("Chickens", "Rooster", 20_000));
		tasks.put("defeat a yak", new CombatTask("Yaks", "Yak", 30_000));
		tasks.put("defeat 30 bandits",
			new CombatTask(
				"Bandit Camp",
				new WorldPoint(3171, 2979, 0),
				35_000,
				30,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Bandit"));
		tasks.put("defeat a black demon in asgarnia",
			new CombatTask(
				"Taverley Dungeon",
				new WorldPoint(2861, 9777, 0),
				75_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				60,
				"Black demon"));
		tasks.put("defeat a bloodveld in kandarin",
			new CombatTask(
				"Stronghold Slayer Cave",
				new WorldPoint(2415, 9758, 0),
				60_000,
				1,
				"",
				-1,
				Skill.SLAYER,
				50,
				"Bloodveld"));
		tasks.put("defeat a drake",
			new CombatTask(
				"Karuulm Slayer Dungeon",
				new WorldPoint(1312, 10203, 0),
				90_000,
				1,
				"",
				-1,
				Skill.SLAYER,
				84,
				"Drake"));
		tasks.put("defeat a kalphite guardian",
			new CombatTask(
				"Kalphite Hive",
				new WorldPoint(3486, 9510, 2),
				75_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				55,
				"Kalphite Guardian"));
		tasks.put("defeat a king sand crab",
			new CombatTask(
				"Catacombs of Kourend",
				new WorldPoint(1709, 9998, 0),
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"King Sand Crab"));
		tasks.put("defeat a suqah",
			new CombatTask(
				"Lunar Isle",
				new WorldPoint(2121, 3931, 0),
				75_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				55,
				"Suqah"));
		tasks.put("defeat a troll in the fremennik province",
			new CombatTask(
				"Ice Trolls",
				new WorldPoint(2347, 3830, 0),
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				45,
				"Ice troll male",
				"Ice troll female",
				"Ice troll runt",
				"Ice troll"));
		tasks.put("defeat a tortoise with riders in kandarin",
			new CombatTask(
				"Agility: Gnome Course",
				new WorldPoint(2438, 3525, 0),
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Tortoise"));
		tasks.put("defeat a werewolf in morytania",
			new CombatTask(
				"Canifis",
				null,
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Werewolf",
				"Boris",
				"Eduard",
				"Lev",
				"Nikita",
				"Yuri"));
		tasks.put("defeat a brine rat",
			new CombatTask(
				"Brine Rat Cavern",
				null,
				45_000,
				1,
				"",
				-1,
				Skill.SLAYER,
				47,
				"Brine rat"));
		tasks.put("defeat a tzhaar",
			new CombatTask(
				"Tzhaar City",
				null,
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				45,
				"TzHaar-Ket",
				"TzHaar-Xil"));
		tasks.put("defeat an elf in tirannwn",
			new CombatTask(
				"Elf Camp",
				null,
				60_000,
				1,
				"",
				-1,
				Skill.HITPOINTS,
				40,
				"Elf warrior",
				"Elf"));
		return Collections.unmodifiableMap(tasks);
	}

	private static Map<String, ShopTask> buildShopTasks()
	{
		Map<String, ShopTask> tasks = new HashMap<>();
		tasks.put("equip an iron dagger",
			new ShopTask("Iron dagger", ItemID.IRON_DAGGER, true));
		tasks.put("equip a tyras helm",
			new ShopTask("Tyras helm", ItemID.SAIL_TYRAS_HELM, true));
		tasks.put("equip an elemental staff",
			new ShopTask("Staff of air", 1381, true));
		tasks.put("equip a piece of a mystic set",
			new ShopTask("Mystic hat", ItemID.MYSTIC_HAT, true));
		tasks.put("equip a dragon scimitar",
			new ShopTask(
				"Dragon scimitar",
				4587,
				true,
				Skill.ATTACK,
				60));
		tasks.put("equip a helm of neitiznot",
			new ShopTask(
				"Helm of neitiznot",
				10828,
				true,
				Skill.DEFENCE,
				55));
		tasks.put("equip an adamant weapon",
			new ShopTask(
				"Adamant axe",
				ItemID.ADAMANT_AXE,
				true,
				Skill.ATTACK,
				30));
		tasks.put("equip a willow shield",
			new ShopTask(
				"Willow shield",
				ItemID.WILLOW_SHIELD,
				true,
				Skill.DEFENCE,
				30));
		tasks.put("equip a yew shortbow",
			new ShopTask(
				"Yew shortbow",
				ItemID.YEW_SHORTBOW,
				true,
				Skill.RANGED,
				40));
		return Collections.unmodifiableMap(tasks);
	}

	private boolean isShopTaskReady(String normalizedTaskName)
	{
		ShopTask task = SHOP_TASKS.get(normalizedTaskName);
		return task != null
			&& task.equip
			&& requirementsMet(task.skill, task.level)
			&& (!normalizedTaskName.equals("equip a piece of a mystic set")
				|| requirementsMet(Skill.MAGIC, 20)
					&& requirementsMet(Skill.DEFENCE, 20))
			&& requiredEquipmentReady(task.itemName, task.itemId);
	}

	private boolean isUtilityTaskReady(String name)
	{
		switch (name)
		{
			case "activate smite":
				return requirementsMet(Skill.PRAYER, 52)
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "activate deadeye":
				return requirementsMet(Skill.PRAYER, 62)
					&& Microbot.getVarbitValue(
						VarbitID.PRAYER_DEADEYE_UNLOCKED) != 0
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "activate mystic vigour":
				return requirementsMet(Skill.PRAYER, 62)
					&& Microbot.getVarbitValue(
						VarbitID.PRAYER_MYSTIC_VIGOUR_UNLOCKED) != 0
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "use the chivalry prayer":
				return requirementsMet(Skill.PRAYER, 60)
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "use the piety prayer":
				return requirementsMet(Skill.PRAYER, 70)
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "use the protect from melee prayer":
				return requirementsMet(Skill.PRAYER, 43)
					&& Rs2Player.getBoostedSkillLevel(Skill.PRAYER) > 0;
			case "drink a poison chalice":
				return hasKnownDestination("Woodcutting: Seers Village");
			case "attack a dummy":
				return hasKnownDestination("Varrock");
			case "pickpocket a citizen":
				return requirementsMet(Skill.THIEVING, 1)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Lumbridge");
			case "talk to any port master":
				return hasKnownDestination("Port Sarim");
			case "talk to ilfeen in tirannwn":
				return hasKnownDestination("Elf Camp");
			case "pray at the elidinis statuette":
				return hasKnownDestination("Nardah");
			case "pick 6 wheat, 6 cabbages and 6 potatoes":
				return Rs2Inventory.emptySlotCount() >= 18
					&& hasKnownDestination("Lumbridge")
					&& hasKnownDestination("Farming: Falador Herb Patch");
			case "pick up a cabbage in the citharede abbey":
				return !Rs2Inventory.isFull()
					&& hasKnownDestination("Nardah");
			case "enter the wizards' guild":
				return requirementsMet(Skill.MAGIC, 66)
					&& hasKnownDestination("Yanille");
			case "enter the farming guild's high tier":
				return requirementsMet(Skill.FARMING, 85)
					&& hasKnownDestination("Farming: Guild");
			case "headbang with ket'sal k'uk":
				return hasKnownDestination("Fishing: Aerial Fishing");
			case "successfully pickpocket a citizen 10 times in a row":
				return requirementsMet(Skill.THIEVING, 1)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Lumbridge");
			case "obtain 800 coins from coin pouches at once":
			case "open 28 coin pouches at once":
				return requirementsMet(Skill.THIEVING, 55)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Ardougne");
			case "pickpocket a bandit in the bandit camp":
				return requirementsMet(Skill.THIEVING, 53)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Bandit Camp");
			case "pickpocket a knight of ardougne 50 times":
				return requirementsMet(Skill.THIEVING, 55)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Ardougne");
			case "pickpocket a king worm":
				return requirementsMet(Skill.THIEVING, 75)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Agility: Gnome Course");
			case "pickpocket a vyre 50 times":
				return requirementsMet(Skill.THIEVING, 82)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Darkmeyer");
			case "pickpocket an elf 50 times":
				return requirementsMet(Skill.THIEVING, 85)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Prifddinas");
			case "pickpocket a diamond from a tzhaar":
				return requirementsMet(Skill.THIEVING, 90)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Tzhaar City");
			case "cast low level alchemy":
				return requirementsMet(Skill.MAGIC, 21)
					&& canAcquireItem("Fire rune", ItemID.FIRERUNE, 3)
					&& canAcquireItem("Nature rune", ItemID.NATURERUNE)
					&& canAcquireItem("Bronze knife", ItemID.BRONZE_KNIFE);
			case "cast an earth blast spell":
				return requirementsMet(Skill.MAGIC, 31)
					&& canAcquireItem("Air rune", ItemID.AIRRUNE, 3)
					&& canAcquireItem("Earth rune", ItemID.EARTHRUNE, 4)
					&& canAcquireItem("Death rune", ItemID.DEATHRUNE)
					&& hasKnownDestination("Chickens");
			case "convert an item into at least 500 coins":
				return requirementsMet(Skill.MAGIC, 55)
					&& canAcquireItem("Fire rune", ItemID.FIRERUNE, 5)
					&& canAcquireItem("Nature rune", ItemID.NATURERUNE)
					&& canAcquireItem(
						"Rune platebody",
						ItemID.RUNE_PLATEBODY,
						Rs2Inventory.itemQuantity(ItemID.RUNE_PLATEBODY) + 1);
			case "equip a full bronze set":
				return config.allowEquipTasks()
					&& canAcquireItem(
						"Bronze platebody",
						ItemID.BRONZE_PLATEBODY)
					&& canAcquireItem(
						"Bronze full helm",
						ItemID.BRONZE_FULL_HELM)
					&& canAcquireItem(
						"Bronze platelegs",
						ItemID.BRONZE_PLATELEGS);
			case "give thurgo a redberry pie":
				return canAcquireItem(
						"Redberry pie",
						ItemID.REDBERRY_PIE)
					&& hasKnownDestination("Port Sarim");
			case "open the mystery box":
				return canAcquireItem(
					"Mystery box",
					ItemID.MACRO_QUIZ_MYSTERY_BOX);
			case "pickpocket a master farmer":
				return requirementsMet(Skill.THIEVING, 38)
					&& !Rs2Inventory.isFull()
					&& hasKnownDestination("Draynor Village");
			case "switch to the lunar spellbook":
				return Rs2Spellbook.LUNAR.isUnlocked()
					&& hasKnownDestination("Runecrafting: Astral Altar");
			case "talk to the voice of yama":
				return hasKnownDestination("Yama, the Master of Pacts");
			case "brimstail rune essence mine teleport":
				return hasKnownDestination("Agility: Gnome Course");
			case "pick wheat in catherby":
				return !Rs2Inventory.isFull()
					&& hasKnownDestination("Farming: Catherby Herb Patch");
			case "pick a pineapple on karamja":
				return !Rs2Inventory.isFull()
					&& hasKnownDestination("Brimhaven");
			case "craft a snelm":
				return requirementsMet(Skill.CRAFTING, 15)
					&& canAcquireItem("Chisel", ItemID.CHISEL)
					&& hasKnownDestination("Mort'Ton");
			default:
				return false;
		}
	}

	private static boolean isUtilityTask(String name)
	{
		return name.equals("activate smite")
			|| name.equals("activate deadeye")
			|| name.equals("activate mystic vigour")
			|| name.equals("use the chivalry prayer")
			|| name.equals("use the piety prayer")
			|| name.equals("use the protect from melee prayer")
			|| name.equals("drink a poison chalice")
			|| name.equals("attack a dummy")
			|| name.equals("pickpocket a citizen")
			|| name.equals("talk to any port master")
			|| name.equals("talk to ilfeen in tirannwn")
			|| name.equals("pray at the elidinis statuette")
			|| name.equals("pick 6 wheat, 6 cabbages and 6 potatoes")
			|| name.equals("pick up a cabbage in the citharede abbey")
			|| name.equals("enter the wizards' guild")
			|| name.equals("enter the farming guild's high tier")
			|| name.equals("headbang with ket'sal k'uk")
			|| name.equals("successfully pickpocket a citizen 10 times in a row")
			|| name.equals("obtain 800 coins from coin pouches at once")
			|| name.equals("open 28 coin pouches at once")
			|| name.equals("pickpocket a bandit in the bandit camp")
			|| name.equals("pickpocket a knight of ardougne 50 times")
			|| name.equals("pickpocket a king worm")
			|| name.equals("pickpocket a vyre 50 times")
			|| name.equals("pickpocket an elf 50 times")
			|| name.equals("pickpocket a diamond from a tzhaar")
			|| name.equals("cast low level alchemy")
			|| name.equals("cast an earth blast spell")
			|| name.equals("convert an item into at least 500 coins")
			|| name.equals("equip a full bronze set")
			|| name.equals("give thurgo a redberry pie")
			|| name.equals("open the mystery box")
			|| name.equals("pickpocket a master farmer")
			|| name.equals("switch to the lunar spellbook")
			|| name.equals("talk to the voice of yama")
			|| name.equals("brimstail rune essence mine teleport")
			|| name.equals("pick wheat in catherby")
			|| name.equals("pick a pineapple on karamja")
			|| name.equals("craft a snelm");
	}

	private boolean performUtilityTask(String name)
	{
		switch (name)
		{
			case "activate smite":
				setStatus("Activating Smite");
				boolean activated = Rs2Prayer.toggle(Rs2PrayerEnum.SMITE, true);
				if (activated)
				{
					sleep(800);
					Rs2Prayer.toggle(Rs2PrayerEnum.SMITE, false);
				}
				return activated;
			case "activate deadeye":
				return togglePrayerForTask(
					Rs2PrayerEnum.DEAD_EYE,
					"Activating Deadeye");
			case "activate mystic vigour":
				return togglePrayerForTask(
					Rs2PrayerEnum.MYSTIC_VIGOUR,
					"Activating Mystic Vigour");
			case "use the chivalry prayer":
				return togglePrayerForTask(
					Rs2PrayerEnum.CHIVALRY,
					"Activating Chivalry");
			case "use the piety prayer":
				return togglePrayerForTask(
					Rs2PrayerEnum.PIETY,
					"Activating Piety");
			case "use the protect from melee prayer":
				return togglePrayerForTask(
					Rs2PrayerEnum.PROTECT_MELEE,
					"Activating Protect from Melee");
			case "drink a poison chalice":
				return drinkPoisonChalice();
			case "attack a dummy":
				return attackVarrockDummy();
			case "pickpocket a citizen":
				return pickpocketXpCount(
					"Lumbridge",
					new WorldPoint(3222, 3218, 0),
					1,
					10,
					"Man",
					"Woman");
			case "talk to any port master":
				return talkToPortMaster();
			case "talk to ilfeen in tirannwn":
				return talkToNpcAtDestination(
					"Elf Camp",
					"Talking to Ilfeen",
					"Ilfeen");
			case "pray at the elidinis statuette":
				return prayAtElidinisStatuette();
			case "pick 6 wheat, 6 cabbages and 6 potatoes":
				return pickSixStapleCrops();
			case "pick up a cabbage in the citharede abbey":
				return pickCitharedeAbbeyCabbage();
			case "enter the wizards' guild":
				return enterGuild(
					"Yanille",
					new WorldPoint(2595, 3091, 0),
					"Entering the Wizards' Guild");
			case "enter the farming guild's high tier":
				return enterGuild(
					"Farming: Guild",
					new WorldPoint(1248, 3761, 0),
					"Entering the Farming Guild high tier");
			case "headbang with ket'sal k'uk":
				return headbangWithKetSalKuk();
			case "successfully pickpocket a citizen 10 times in a row":
				return pickpocketSuccessStreak(
					"Lumbridge",
					new WorldPoint(3222, 3218, 0),
					10,
					"Man",
					"Woman");
			case "obtain 800 coins from coin pouches at once":
			case "open 28 coin pouches at once":
				return collectAndOpenKnightCoinPouches();
			case "pickpocket a bandit in the bandit camp":
				return pickpocketXpCount(
					"Bandit Camp",
					new WorldPoint(3171, 2979, 0),
					1,
					6,
					"Bandit");
			case "pickpocket a knight of ardougne 50 times":
				return pickpocketXpCount(
					"Ardougne",
					ARDOUGNE_KNIGHT_AREA,
					50,
					180,
					"Knight of Ardougne");
			case "pickpocket a king worm":
				return pickpocketForItem(
					"Agility: Gnome Course",
					GNOME_CHILD_AREA,
					ItemID.KING_WORM,
					180,
					"Gnome child",
					"Gnome",
					"Gnome woman");
			case "pickpocket a vyre 50 times":
				return pickpocketXpCount(
					"Darkmeyer",
					new WorldPoint(3592, 3335, 0),
					50,
					180,
					"Vyre");
			case "pickpocket an elf 50 times":
				return pickpocketXpCount(
					"Prifddinas",
					new WorldPoint(3264, 6067, 0),
					50,
					180,
					"Elf");
			case "pickpocket a diamond from a tzhaar":
				return pickpocketForItem(
					"Tzhaar City",
					new WorldPoint(2480, 5175, 0),
					ItemID.UNCUT_DIAMOND,
					300,
					"TzHaar-Hur");
			case "cast low level alchemy":
				if (!ensureInventoryItems(
					new ShopRequirement("Fire rune", ItemID.FIRERUNE, 3),
					new ShopRequirement("Nature rune", ItemID.NATURERUNE, 1),
					new ShopRequirement("Bronze knife", ItemID.BRONZE_KNIFE, 1)))
				{
					return false;
				}
				setStatus("Casting Low Level Alchemy");
				int knivesBefore = Rs2Inventory.itemQuantity(ItemID.BRONZE_KNIFE);
				return Rs2Magic.cast(MagicAction.LOW_LEVEL_ALCHEMY)
					&& Rs2Inventory.interact(ItemID.BRONZE_KNIFE, "Cast")
					&& sleepUntil(
						() -> Rs2Inventory.itemQuantity(ItemID.BRONZE_KNIFE) < knivesBefore,
						5_000);
			case "cast an earth blast spell":
				if (!ensureInventoryItems(
					new ShopRequirement("Air rune", ItemID.AIRRUNE, 3),
					new ShopRequirement("Earth rune", ItemID.EARTHRUNE, 4),
					new ShopRequirement("Death rune", ItemID.DEATHRUNE, 1))
					|| !travelTo("Chickens"))
				{
					return false;
				}
				Rs2NpcModel spellTarget = Rs2Npc.getNpc("Chicken");
				if (spellTarget == null)
				{
					return false;
				}
				setStatus("Casting Earth Blast");
				boolean cast = Rs2Magic.castOn(MagicAction.EARTH_BLAST, spellTarget);
				if (cast)
				{
					sleep(1_800);
					stopCurrentSkillingAction();
				}
				return cast;
			case "convert an item into at least 500 coins":
				int platebodiesBefore =
					Rs2Inventory.itemQuantity(ItemID.RUNE_PLATEBODY);
				if (!ensureInventoryItems(
					new ShopRequirement("Fire rune", ItemID.FIRERUNE, 5),
					new ShopRequirement("Nature rune", ItemID.NATURERUNE, 1),
					new ShopRequirement(
						"Rune platebody",
						ItemID.RUNE_PLATEBODY,
						platebodiesBefore + 1)))
				{
					return false;
				}
				setStatus("Casting High Level Alchemy");
				return Rs2Magic.cast(MagicAction.HIGH_LEVEL_ALCHEMY)
					&& Rs2Inventory.interact(ItemID.RUNE_PLATEBODY, "Cast")
					&& sleepUntil(
						() -> Rs2Inventory.itemQuantity(ItemID.RUNE_PLATEBODY)
							<= platebodiesBefore,
						5_000);
			case "equip a full bronze set":
				return equipFullBronzeSet();
			case "give thurgo a redberry pie":
				return giveThurgoRedberryPie();
			case "open the mystery box":
				return openMysteryBox();
			case "pickpocket a master farmer":
				return pickpocketMasterFarmer();
			case "switch to the lunar spellbook":
				return switchToLunarSpellbook();
			case "talk to the voice of yama":
				if (!travelTo("Yama, the Master of Pacts"))
				{
					return false;
				}
				setStatus("Talking to the Voice of Yama");
				boolean talked = Rs2Npc.interact("Voice of Yama", "Talk-to");
				if (talked)
				{
					sleep(1_200);
				}
				return talked;
			case "brimstail rune essence mine teleport":
				return useBrimstailEssenceTeleport();
			case "pick wheat in catherby":
				return pickRegionalProduce(
					"Farming: Catherby Herb Patch",
					"Wheat",
					"Pick",
					ItemID.GRAIN,
					"Picking wheat in Catherby");
			case "pick a pineapple on karamja":
				return pickRegionalProduce(
					"Brimhaven",
					"Pineapple plant",
					"Pick",
					ItemID.PINEAPPLE,
					"Picking a pineapple on Karamja");
			case "craft a snelm":
				return craftSnelm();
			default:
				return false;
		}
	}

	private boolean togglePrayerForTask(
		Rs2PrayerEnum prayer,
		String actionStatus)
	{
		setStatus(actionStatus);
		boolean activated = Rs2Prayer.toggle(prayer, true);
		if (activated)
		{
			sleep(800);
			Rs2Prayer.toggle(prayer, false);
		}
		return activated;
	}

	private boolean drinkPoisonChalice()
	{
		if (!travelAndWalk(
				"Woodcutting: Seers Village",
				STANKERS_AREA,
				"Walking to Stankers"))
		{
			return false;
		}
		return talkThroughDialogue(
			"Stankers",
			"Drinking a Poison Chalice",
			"yes",
			"drink",
			"chalice",
			"please");
	}

	private boolean attackVarrockDummy()
	{
		if (!travelAndWalk(
				"Varrock",
				VARROCK_DUMMY_AREA,
				"Walking to a training dummy"))
		{
			return false;
		}

		setStatus("Attacking a training dummy");
		boolean invoked =
			Rs2GameObject.interact(ObjectID.SWORDDUMMY, "Attack")
				|| Rs2GameObject.interact("Dummy", "Attack");
		if (invoked)
		{
			sleep(1_200);
		}
		return invoked;
	}

	private boolean talkToPortMaster()
	{
		if (!travelAndWalk(
				"Port Sarim",
				PORT_SARIM_MASTER_AREA,
				"Walking to the Port master"))
		{
			return false;
		}

		Rs2NpcModel portMaster =
			Rs2Npc.getNpc(NpcID.PORT_TASK_MASTER_PORT_SARIM);
		if (portMaster == null)
		{
			portMaster = findNpc("Port master");
		}
		if (portMaster == null)
		{
			return false;
		}

		setStatus("Talking to the Port master");
		boolean invoked = Rs2Npc.interact(portMaster, "Talk-to");
		if (invoked)
		{
			sleep(1_200);
		}
		return invoked;
	}

	private boolean talkToNpcAtDestination(
		String destination,
		String actionStatus,
		String... npcNames)
	{
		if (!travelTo(destination))
		{
			return false;
		}

		Rs2NpcModel npc = findNpc(npcNames);
		if (npc == null)
		{
			return false;
		}

		setStatus(actionStatus);
		boolean invoked = Rs2Npc.interact(npc, "Talk-to");
		if (invoked)
		{
			sleep(1_200);
		}
		return invoked;
	}

	private boolean prayAtElidinisStatuette()
	{
		if (!travelAndWalk(
				"Nardah",
				ELIDINIS_STATUETTE_AREA,
				"Walking to the Elidinis Statuette"))
		{
			return false;
		}

		setStatus("Praying at the Elidinis Statuette");
		boolean invoked =
			Rs2GameObject.interact(
				ObjectID.ELID_STATUETTE_PLACED,
				"Pray-at")
				|| Rs2GameObject.interact(
					ObjectID.ELID_STATUETTE_PLACED,
					"Pray");
		if (invoked)
		{
			sleep(1_200);
		}
		return invoked;
	}

	private boolean talkThroughDialogue(
		String npcName,
		String actionStatus,
		String... preferredOptions)
	{
		Rs2NpcModel npc = findNpc(npcName);
		if (npc == null)
		{
			return false;
		}

		setStatus(actionStatus);
		boolean invoked = Rs2Npc.interact(npc, "Talk-to");
		if (!invoked || !sleepUntil(Rs2Dialogue::isInDialogue, 5_000))
		{
			return false;
		}

		boolean advanced = false;
		long deadline = System.currentTimeMillis() + 25_000;
		while (System.currentTimeMillis() < deadline)
		{
			if (Rs2Dialogue.hasContinue())
			{
				Rs2Dialogue.clickContinue();
				advanced = true;
				sleep(450);
				continue;
			}
			if (Rs2Dialogue.hasSelectAnOption())
			{
				boolean selected =
					Rs2Dialogue.clickOption(false, preferredOptions);
				if (!selected)
				{
					selected = Rs2Dialogue.keyPressForDialogueOption(1);
				}
				advanced |= selected;
				sleep(650);
				continue;
			}
			if (!Rs2Dialogue.isInDialogue())
			{
				break;
			}
			sleep(250);
		}
		return invoked && advanced;
	}

	private boolean pickSixStapleCrops()
	{
		return pickObjectQuantity(
				"Lumbridge",
				new WorldPoint(3160, 3294, 0),
				"Wheat",
				ItemID.GRAIN,
				6,
				"Picking wheat")
			&& pickObjectQuantity(
				"Lumbridge",
				new WorldPoint(3148, 3283, 0),
				"Potato",
				ItemID.POTATO,
				6,
				"Picking potatoes")
			&& pickObjectQuantity(
				"Farming: Falador Herb Patch",
				new WorldPoint(3056, 3291, 0),
				"Cabbage",
				ItemID.CABBAGE,
				6,
				"Picking cabbages");
	}

	private boolean pickObjectQuantity(
		String destination,
		WorldPoint area,
		String objectName,
		int itemId,
		int quantity,
		String actionStatus)
	{
		if (!travelAndWalk(destination, area, actionStatus))
		{
			return false;
		}

		int goal = Rs2Inventory.itemQuantity(itemId) + quantity;
		for (int attempt = 0;
			attempt < quantity * 4
				&& Rs2Inventory.itemQuantity(itemId) < goal;
			attempt++)
		{
			setStatus(actionStatus + ": "
				+ Math.min(
					quantity,
					quantity - goal + Rs2Inventory.itemQuantity(itemId))
				+ "/" + quantity);
			int before = Rs2Inventory.itemQuantity(itemId);
			boolean invoked = Rs2GameObject.interact(objectName, "Pick");
			if (invoked)
			{
				sleepUntil(
					() -> Rs2Inventory.itemQuantity(itemId) > before,
					5_000);
			}
			else
			{
				sleep(450);
			}
		}
		return Rs2Inventory.itemQuantity(itemId) >= goal;
	}

	private boolean pickCitharedeAbbeyCabbage()
	{
		if (!travelAndWalk(
				"Nardah",
				CITHAREDE_ABBEY_CABBAGE,
				"Walking to the Citharede Abbey cabbage"))
		{
			return false;
		}

		int before = Rs2Inventory.itemQuantity(ItemID.CABBAGE);
		setStatus("Picking up the Citharede Abbey cabbage");
		boolean invoked = Rs2GroundItem.exists(ItemID.CABBAGE, 12)
			&& Rs2GroundItem.loot(ItemID.CABBAGE, 12);
		if (!invoked)
		{
			invoked = Rs2GameObject.interact("Cabbage", "Pick");
		}
		return invoked && sleepUntil(
			() -> Rs2Inventory.itemQuantity(ItemID.CABBAGE) > before,
			6_000);
	}

	private boolean enterGuild(
		String destination,
		WorldPoint insideTile,
		String actionStatus)
	{
		if (!travelAndWalk(destination, insideTile, actionStatus))
		{
			return false;
		}
		sleep(1_200);
		WorldPoint current = Rs2Player.getWorldLocation();
		return current != null
			&& current.getPlane() == insideTile.getPlane()
			&& current.distanceTo2D(insideTile) <= 8;
	}

	private boolean travelAndWalk(
		String destination,
		WorldPoint target,
		String actionStatus)
	{
		if (!travelTo(destination))
		{
			return false;
		}
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current != null
			&& current.getPlane() == target.getPlane()
			&& current.distanceTo2D(target) <= 8)
		{
			return true;
		}

		setStatus(actionStatus);
		boolean walked = Rs2Walker.walkTo(target, 5);
		current = Rs2Player.getWorldLocation();
		return walked || current != null
			&& current.getPlane() == target.getPlane()
			&& current.distanceTo2D(target) <= 8;
	}

	private boolean headbangWithKetSalKuk()
	{
		if (!travelAndWalk(
				"Fishing: Aerial Fishing",
				new WorldPoint(1240, 3636, 0),
				"Walking to Ket'sal K'uk"))
		{
			return false;
		}
		Rs2NpcModel ketSal = findNpc("Ket'sal K'uk");
		WorldPoint current = Rs2Player.getWorldLocation();
		if (ketSal == null
			|| current == null
			|| ketSal.getWorldLocation().distanceTo2D(current) > 10
			|| !Rs2Tab.switchToEmotesTab())
		{
			return false;
		}

		Widget container =
			Rs2Widget.getWidget(ComponentID.EMOTES_EMOTE_CONTAINER);
		if (container == null || container.getDynamicChildren() == null)
		{
			return false;
		}
		for (Widget emoteWidget : container.getDynamicChildren())
		{
			if (emoteWidget == null
				|| emoteWidget.getSpriteId() != SpriteID.Emotes.HEADBANG)
			{
				continue;
			}
			int id = emoteWidget.getOriginalX() / 42
				+ ((emoteWidget.getOriginalY() - 6) / 49) * 4;
			setStatus("Headbanging with Ket'sal K'uk");
			Microbot.doInvoke(
				new NewMenuEntry()
					.option("Perform")
					.target(emoteWidget.getText())
					.identifier(1)
					.type(MenuAction.CC_OP)
					.param0(id)
					.param1(ComponentID.EMOTES_EMOTE_CONTAINER),
				new Rectangle(0, 0, 1, 1));
			Rs2Player.waitForAnimation();
			return true;
		}
		return false;
	}

	private boolean pickpocketSuccessStreak(
		String destination,
		WorldPoint area,
		int requiredStreak,
		String... npcNames)
	{
		if (!travelAndWalk(destination, area, "Walking to pickpocket target"))
		{
			return false;
		}

		int streak = 0;
		for (int attempt = 1;
			attempt <= 100 && streak < requiredStreak;
			attempt++)
		{
			if (!waitForStunToEnd())
			{
				return false;
			}
			Rs2NpcModel npc = findNpc(npcNames);
			if (npc == null)
			{
				return false;
			}
			int xpBefore =
				Microbot.getClient().getSkillExperience(Skill.THIEVING);
			setStatus("Pickpocket streak: " + streak + "/" + requiredStreak);
			boolean invoked = Rs2Npc.pickpocket(npc);
			boolean success = invoked && sleepUntil(
				() -> Microbot.getClient().getSkillExperience(Skill.THIEVING)
					> xpBefore,
				5_000);
			streak = success ? streak + 1 : 0;
		}
		return streak >= requiredStreak;
	}

	private boolean pickpocketXpCount(
		String destination,
		WorldPoint area,
		int requiredSuccesses,
		int maximumAttempts,
		String... npcNames)
	{
		if (!travelAndWalk(destination, area, "Walking to pickpocket target"))
		{
			return false;
		}

		int successes = 0;
		for (int attempt = 1;
			attempt <= maximumAttempts && successes < requiredSuccesses;
			attempt++)
		{
			if (Rs2Inventory.isFull() || !waitForStunToEnd())
			{
				return false;
			}
			Rs2NpcModel npc = findNpc(npcNames);
			if (npc == null)
			{
				return false;
			}
			int xpBefore =
				Microbot.getClient().getSkillExperience(Skill.THIEVING);
			setStatus("Pickpocketing " + npcNames[0] + ": "
				+ successes + "/" + requiredSuccesses);
			boolean invoked = Rs2Npc.pickpocket(npc);
			boolean success = invoked && sleepUntil(
				() -> Microbot.getClient().getSkillExperience(Skill.THIEVING)
					> xpBefore,
				5_000);
			if (success)
			{
				successes++;
			}
			openCoinPouchesAtCap();
		}
		return successes >= requiredSuccesses;
	}

	private boolean pickpocketForItem(
		String destination,
		WorldPoint area,
		int itemId,
		int maximumAttempts,
		String... npcNames)
	{
		if (!travelAndWalk(destination, area, "Walking to pickpocket target"))
		{
			return false;
		}

		int before = Rs2Inventory.itemQuantity(itemId);
		for (int attempt = 1;
			attempt <= maximumAttempts
				&& Rs2Inventory.itemQuantity(itemId) <= before;
			attempt++)
		{
			if (Rs2Inventory.isFull() || !waitForStunToEnd())
			{
				return false;
			}
			Rs2NpcModel npc = findNpc(npcNames);
			if (npc == null)
			{
				return false;
			}
			setStatus("Pickpocketing for " + itemId
				+ ": attempt " + attempt + "/" + maximumAttempts);
			Rs2Npc.pickpocket(npc);
			sleepUntil(
				() -> Rs2Inventory.itemQuantity(itemId) > before
					|| Rs2Player.isStunned(),
				5_000);
		}
		return Rs2Inventory.itemQuantity(itemId) > before;
	}

	private boolean collectAndOpenKnightCoinPouches()
	{
		if (!travelAndWalk(
				"Ardougne",
				ARDOUGNE_KNIGHT_AREA,
				"Walking to an Ardougne knight"))
		{
			return false;
		}

		int pouchId = ItemID.PICKPOCKET_COIN_POUCH_KNIGHT;
		for (int attempt = 1;
			attempt <= 120 && Rs2Inventory.itemQuantity(pouchId) < 28;
			attempt++)
		{
			if (Rs2Inventory.isFull() || !waitForStunToEnd())
			{
				return false;
			}
			Rs2NpcModel knight = findNpc("Knight of Ardougne");
			if (knight == null)
			{
				return false;
			}
			setStatus("Collecting coin pouches: "
				+ Rs2Inventory.itemQuantity(pouchId) + "/28");
			int xpBefore =
				Microbot.getClient().getSkillExperience(Skill.THIEVING);
			if (Rs2Npc.pickpocket(knight))
			{
				sleepUntil(
					() -> Microbot.getClient().getSkillExperience(
						Skill.THIEVING) > xpBefore
						|| Rs2Player.isStunned(),
					5_000);
			}
		}
		if (Rs2Inventory.itemQuantity(pouchId) < 28)
		{
			return false;
		}

		setStatus("Opening 28 Ardougne knight coin pouches");
		boolean opened = Rs2Inventory.interact(pouchId, "Open-all");
		if (!opened)
		{
			opened = Rs2Inventory.interact(pouchId, "Open");
		}
		return opened && sleepUntil(
			() -> Rs2Inventory.itemQuantity(pouchId) == 0,
			5_000);
	}

	private boolean waitForStunToEnd()
	{
		return !Rs2Player.isStunned()
			|| sleepUntil(() -> !Rs2Player.isStunned(), 6_000);
	}

	private void openCoinPouchesAtCap()
	{
		for (int pouchId : PICKPOCKET_COIN_POUCH_IDS)
		{
			if (Rs2Inventory.itemQuantity(pouchId) < 28)
			{
				continue;
			}
			setStatus("Opening 28 coin pouches");
			if (!Rs2Inventory.interact(pouchId, "Open-all"))
			{
				Rs2Inventory.interact(pouchId, "Open");
			}
			sleepUntil(
				() -> Rs2Inventory.itemQuantity(pouchId) == 0,
				4_000);
		}
	}

	private boolean equipFullBronzeSet()
	{
		setStatus("Equipping a full bronze set");
		return prepareRequiredEquipment(
				"Bronze platebody",
				ItemID.BRONZE_PLATEBODY)
			&& prepareRequiredEquipment(
				"Bronze full helm",
				ItemID.BRONZE_FULL_HELM)
			&& prepareRequiredEquipment(
				"Bronze platelegs",
				ItemID.BRONZE_PLATELEGS);
	}

	private boolean giveThurgoRedberryPie()
	{
		if (!ensureInventoryItem(
				"Redberry pie",
				ItemID.REDBERRY_PIE,
				1)
			|| !travelTo("Port Sarim"))
		{
			return false;
		}
		WorldPoint thurgoArea = new WorldPoint(3000, 3145, 0);
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(thurgoArea) > 10)
		{
			Rs2Walker.walkTo(thurgoArea, 5);
		}
		Rs2NpcModel thurgo = findNpc("Thurgo");
		if (thurgo == null)
		{
			return false;
		}

		int before = Rs2Inventory.itemQuantity(ItemID.REDBERRY_PIE);
		setStatus("Giving Thurgo a redberry pie");
		return Rs2Inventory.useItemOnNpc(ItemID.REDBERRY_PIE, thurgo)
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(ItemID.REDBERRY_PIE)
					< before,
				8_000);
	}

	private boolean openMysteryBox()
	{
		if (!ensureInventoryItem(
			"Mystery box",
			ItemID.MACRO_QUIZ_MYSTERY_BOX,
			1))
		{
			return false;
		}
		int before =
			Rs2Inventory.itemQuantity(ItemID.MACRO_QUIZ_MYSTERY_BOX);
		setStatus("Opening the Mystery Box");
		return Rs2Inventory.interact(
				ItemID.MACRO_QUIZ_MYSTERY_BOX,
				"Open")
			&& sleepUntil(
				() -> Rs2Inventory.itemQuantity(
					ItemID.MACRO_QUIZ_MYSTERY_BOX) < before,
				5_000);
	}

	private boolean useBrimstailEssenceTeleport()
	{
		if (!travelTo("Agility: Gnome Course"))
		{
			return false;
		}

		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null)
		{
			return false;
		}
		if (current.getY() < 9_000)
		{
			setStatus("Walking to Brimstail's cave");
			boolean walked = Rs2Walker.walkTo(BRIMSTAIL_CAVE_ENTRANCE, 3);
			current = Rs2Player.getWorldLocation();
			if (!walked && (current == null
				|| current.distanceTo2D(BRIMSTAIL_CAVE_ENTRANCE) > 6))
			{
				return false;
			}
			setStatus("Entering Brimstail's cave");
			if (!Rs2GameObject.interact(
					ObjectID.EYEGLO_BRIMSTAILS_CAVE_ENTRANCE,
					"Enter")
				|| !sleepUntil(
					() ->
					{
						WorldPoint location = Rs2Player.getWorldLocation();
						return location != null && location.getY() > 9_000;
					},
					8_000))
			{
				return false;
			}
		}

		current = Rs2Player.getWorldLocation();
		if (current == null
			|| current.distanceTo2D(BRIMSTAIL_CAVE_INTERIOR) > 10)
		{
			Rs2Walker.walkTo(BRIMSTAIL_CAVE_INTERIOR, 4);
		}

		WorldPoint before = Rs2Player.getWorldLocation();
		setStatus("Asking Brimstail for an essence teleport");
		boolean invoked = Rs2Npc.interact("Brimstail", "Teleport");
		boolean arrived = invoked && sleepUntil(
			() ->
			{
				WorldPoint location = Rs2Player.getWorldLocation();
				return location != null
					&& before != null
					&& location.distanceTo2D(before) > 100;
			},
			12_000);
		log.info("League Brimstail teleport: invoked={} arrived={} from={} to={}",
			invoked,
			arrived,
			before,
			Rs2Player.getWorldLocation());
		return arrived;
	}

	private boolean pickRegionalProduce(
		String destination,
		String objectName,
		String action,
		int itemId,
		String actionStatus)
	{
		if (Rs2Inventory.isFull() || !travelTo(destination))
		{
			return false;
		}

		int before = Rs2Inventory.itemQuantity(itemId);
		setStatus(actionStatus);
		boolean invoked = Rs2GameObject.interact(objectName, action);
		boolean picked = invoked && sleepUntil(
			() -> Rs2Inventory.itemQuantity(itemId) > before,
			8_000);
		log.info("League regional produce: destination={} object={} action={} "
				+ "itemId={} invoked={} picked={} player={}",
			destination,
			objectName,
			action,
			itemId,
			invoked,
			picked,
			Rs2Player.getWorldLocation());
		return picked;
	}

	private boolean craftSnelm()
	{
		if (!ensureInventoryItem("Chisel", ItemID.CHISEL, 1)
			|| !travelTo("Mort'Ton"))
		{
			return false;
		}

		int shellId = firstInventoryItem(SNELM_SHELL_IDS);
		if (shellId <= 0)
		{
			WorldPoint current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(MORTTON_SNAIL_AREA) > 10)
			{
				Rs2Walker.walkTo(MORTTON_SNAIL_AREA, 5);
			}

			Rs2NpcModel snail = findNpc(
				"Ochre Blamish Snail",
				"Myre Blamish Snail");
			if (snail == null)
			{
				return false;
			}
			setStatus("Collecting a snail shell");
			if (!Rs2Npc.attack(snail)
				|| !sleepUntil(snail::isDead, 30_000)
				|| !sleepUntil(
					() -> firstGroundItem(SNELM_SHELL_IDS, 10) > 0,
					5_000))
			{
				return false;
			}

			shellId = firstGroundItem(SNELM_SHELL_IDS, 10);
			if (shellId <= 0
				|| !Rs2GroundItem.loot(shellId, 10)
				|| !sleepUntil(() -> firstInventoryItem(SNELM_SHELL_IDS) > 0, 5_000))
			{
				return false;
			}
			shellId = firstInventoryItem(SNELM_SHELL_IDS);
		}

		int snelmsBefore = totalInventoryQuantity(SNELM_IDS);
		setStatus("Crafting a Snelm");
		boolean invoked = Rs2Inventory.combine(ItemID.CHISEL, shellId);
		boolean crafted = invoked && sleepUntil(
			() -> totalInventoryQuantity(SNELM_IDS) > snelmsBefore,
			8_000);
		log.info("League Snelm crafting: shellId={} invoked={} crafted={} player={}",
			shellId,
			invoked,
			crafted,
			Rs2Player.getWorldLocation());
		return crafted;
	}

	private static int firstInventoryItem(int... itemIds)
	{
		for (int itemId : itemIds)
		{
			if (Rs2Inventory.hasItem(itemId))
			{
				return itemId;
			}
		}
		return -1;
	}

	private static int firstGroundItem(int[] itemIds, int range)
	{
		for (int itemId : itemIds)
		{
			if (Rs2GroundItem.exists(itemId, range))
			{
				return itemId;
			}
		}
		return -1;
	}

	private static int totalInventoryQuantity(int... itemIds)
	{
		int total = 0;
		for (int itemId : itemIds)
		{
			total += Rs2Inventory.itemQuantity(itemId);
		}
		return total;
	}

	private boolean switchToLunarSpellbook()
	{
		if (!travelTo("Runecrafting: Astral Altar"))
		{
			return false;
		}
		WorldPoint altar = Rs2Spellbook.LUNAR.getSwitchLocation();
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(altar) >= 10)
		{
			Rs2Walker.walkTo(altar, 5);
			current = Rs2Player.getWorldLocation();
			if (current == null || current.distanceTo2D(altar) >= 10)
			{
				return false;
			}
		}

		/*
		 * Re-trigger the task even if the player arrived on Lunar, then restore
		 * Modern so the later alchemy and Earth Blast handlers remain usable.
		 */
		if (Rs2Spellbook.getCurrentSpellbook() == Rs2Spellbook.LUNAR
			&& !Rs2Spellbook.MODERN.switchTo())
		{
			return false;
		}
		setStatus("Switching to Lunar spellbook");
		boolean switched = Rs2Spellbook.LUNAR.switchTo();
		if (switched)
		{
			sleep(1_200);
			Rs2Spellbook.MODERN.switchTo();
		}
		return switched;
	}

	private boolean pickpocketMasterFarmer()
	{
		if (!travelTo("Draynor Village"))
		{
			return false;
		}
		WorldPoint current = Rs2Player.getWorldLocation();
		if (current == null || current.distanceTo2D(MASTER_FARMER_SPOT) > 10)
		{
			Rs2Walker.walkTo(MASTER_FARMER_SPOT, 5);
		}

		for (int attempt = 1; attempt <= 5 && !Rs2Inventory.isFull(); attempt++)
		{
			if (Rs2Player.isStunned())
			{
				sleepUntil(() -> !Rs2Player.isStunned(), 5_000);
			}
			Rs2NpcModel farmer = Rs2Npc.getNpc("Master Farmer");
			if (farmer == null)
			{
				return false;
			}
			int xpBefore = Microbot.getClient().getSkillExperience(Skill.THIEVING);
			setStatus("Pickpocketing Master Farmer");
			boolean invoked = Rs2Npc.pickpocket(farmer);
			boolean succeeded = invoked && sleepUntil(
				() -> Microbot.getClient().getSkillExperience(Skill.THIEVING)
					> xpBefore,
				6_000);
			log.info("League pickpocket attempt: npc=Master Farmer attempt={} "
					+ "invoked={} succeeded={} player={}",
				attempt, invoked, succeeded, Rs2Player.getWorldLocation());
			if (succeeded)
			{
				return true;
			}
		}
		return false;
	}

	private void setStatus(String next)
	{
		if (!next.equals(status))
		{
			log.info("League task automation: {}", next);
			status = next;
		}
	}

	private static String normalize(String value)
	{
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
	}

	private static final class CombatTask
	{
		private final String destination;
		private final WorldPoint targetTile;
		private final WorldPoint[] waypoints;
		private final String[] npcNames;
		private final int timeoutMs;
		private final int killCount;
		private final String requiredItemName;
		private final int requiredItemId;
		private final Skill skill;
		private final int level;

		private CombatTask(String destination, String npcName, int timeoutMs)
		{
			this(destination, null, timeoutMs, npcName);
		}

		private CombatTask(
			String destination,
			WorldPoint targetTile,
			int timeoutMs,
			String... npcNames)
		{
			this(
				destination,
				targetTile,
				new WorldPoint[0],
				timeoutMs,
				1,
				"",
				-1,
				null,
				0,
				npcNames);
		}

		private CombatTask(
			String destination,
			WorldPoint targetTile,
			int timeoutMs,
			int killCount,
			String requiredItemName,
			int requiredItemId,
			Skill skill,
			int level,
			String... npcNames)
		{
			this(
				destination,
				targetTile,
				new WorldPoint[0],
				timeoutMs,
				killCount,
				requiredItemName,
				requiredItemId,
				skill,
				level,
				npcNames);
		}

		private CombatTask(
			String destination,
			WorldPoint targetTile,
			WorldPoint[] waypoints,
			int timeoutMs,
			int killCount,
			String requiredItemName,
			int requiredItemId,
			Skill skill,
			int level,
			String... npcNames)
		{
			this.destination = destination;
			this.targetTile = targetTile;
			this.waypoints = waypoints;
			this.npcNames = npcNames;
			this.timeoutMs = timeoutMs;
			this.killCount = killCount;
			this.requiredItemName = requiredItemName;
			this.requiredItemId = requiredItemId;
			this.skill = skill;
			this.level = level;
		}
	}

	private static final class DirectTask
	{
		private final String destination;
		private final Skill skill;
		private final int level;
		private final String requiredItemName;
		private final int requiredItemId;

		private DirectTask(String destination)
		{
			this(destination, null, 0, "", -1);
		}

		private DirectTask(String destination, Skill skill, int level)
		{
			this(destination, skill, level, "", -1);
		}

		private DirectTask(
			String destination,
			Skill skill,
			int level,
			String requiredItemName,
			int requiredItemId)
		{
			this.destination = destination;
			this.skill = skill;
			this.level = level;
			this.requiredItemName = requiredItemName;
			this.requiredItemId = requiredItemId;
		}
	}

	private static final class BankTask
	{
		private final String destination;
		private final WorldPoint bankTile;

		private BankTask(String destination, WorldPoint bankTile)
		{
			this.destination = destination;
			this.bankTile = bankTile;
		}
	}

	private static final class ShopTask
	{
		private final String itemName;
		private final int itemId;
		private final boolean equip;
		private final Skill skill;
		private final int level;

		private ShopTask(String itemName, int itemId, boolean equip)
		{
			this(itemName, itemId, equip, null, 0);
		}

		private ShopTask(
			String itemName,
			int itemId,
			boolean equip,
			Skill skill,
			int level)
		{
			this.itemName = itemName;
			this.itemId = itemId;
			this.equip = equip;
			this.skill = skill;
			this.level = level;
		}
	}

	private static final class ShopRequirement
	{
		private final String itemName;
		private final int itemId;
		private final int quantity;

		private ShopRequirement(String itemName, int itemId, int quantity)
		{
			this.itemName = itemName;
			this.itemId = itemId;
			this.quantity = quantity;
		}
	}

	@Override
	public void shutdown()
	{
		attempts.clear();
		retryAfter.clear();
		successfulThisSession.clear();
		resetBankSnapshot();
		lastIdleDiagnosticsAt = 0;
		teleportDiscoveryAttempted = false;
		lastAnnouncedTaskTrackingId = -1;
		serverTransportRequirementsPatched = false;
		setStatus("Stopped");
		super.shutdown();
	}
}
