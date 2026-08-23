package net.runelite.client.plugins.microbot.autogauntletprayer;

import com.google.inject.Provides;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileObject;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.PluginConstants;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.util.gameobject.Rs2GameObject;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.npc.Rs2Npc;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.plugins.microbot.util.tile.Rs2Tile;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = PluginConstants.DEFAULT_PREFIX + "Auto Gauntlet Prayer",
	description = "Automatically completes Near Reality Corrupted-NoPrep Gauntlet runs",
	tags = {"gauntlet", "corrupted", "hunllef", "prayer", "no prep", "near reality"},
	authors = {"elite", "Codex"},
	version = AutoGauntletPrayerPlugin.version,
	minClientVersion = "2.0.1",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
public class AutoGauntletPrayerPlugin extends Plugin
{
	public static final String version = "2.0.8";

	private static final Logger log = LoggerFactory.getLogger(AutoGauntletPrayerPlugin.class);

	private static final int ENTRANCE_ID = 37340;
	private static final int REWARD_CHEST_ID = 37341;
	private static final int NORMAL_BARRIER_ID = 37339;
	private static final int CORRUPTED_BARRIER_ID = 37337;
	private static final int GAUNTLET_MAP_VARBIT = 9178;
	private static final int BOSS_PHASE_VARBIT = 9177;
	private static final int STARTING_ROOM_VARBIT = 9291;

	private static final int CRYSTAL_HUNLLEF_MELEE = 9021;
	private static final int CRYSTAL_HUNLLEF_RANGE = 9022;
	private static final int CRYSTAL_HUNLLEF_MAGIC = 9023;
	private static final int CRYSTAL_HUNLLEF_DEATH = 9024;
	private static final int CORRUPTED_HUNLLEF_MELEE = 9035;
	private static final int CORRUPTED_HUNLLEF_RANGE = 9036;
	private static final int CORRUPTED_HUNLLEF_MAGIC = 9037;
	private static final int CORRUPTED_HUNLLEF_DEATH = 9038;
	private static final int NORMAL_TORNADO_ID = 9025;
	private static final int CORRUPTED_TORNADO_ID = 9039;

	private static final int MAGE_PROJECTILE = 1707;
	private static final int CORRUPTED_MAGE_PROJECTILE = 1708;
	private static final int RANGE_PROJECTILE = 1711;
	private static final int CORRUPTED_RANGE_PROJECTILE = 1712;
	private static final int PRAYER_DISABLE_PROJECTILE = 1713;
	private static final int CORRUPTED_PRAYER_DISABLE_PROJECTILE = 1714;
	private static final int ATTACK_STYLE_SWAP_ANIMATION = 8754;
	private static final int TORNADO_SUMMON_ANIMATION = 8418;

	private static final int CORRUPTED_BOW = 23857;
	private static final int CORRUPTED_STAFF = 23854;
	private static final int PADDLEFISH = 23874;
	private static final int CORRUPTED_PADDLEFISH = 25958;
	private static final int[] EGNIOL_POTIONS = {23882, 23883, 23884, 23885};

	private static final Set<Integer> HUNLLEF_IDS = new HashSet<>(Arrays.asList(
		CRYSTAL_HUNLLEF_MELEE, CRYSTAL_HUNLLEF_RANGE, CRYSTAL_HUNLLEF_MAGIC, CRYSTAL_HUNLLEF_DEATH,
		CORRUPTED_HUNLLEF_MELEE, CORRUPTED_HUNLLEF_RANGE, CORRUPTED_HUNLLEF_MAGIC, CORRUPTED_HUNLLEF_DEATH));
	private static final Set<Integer> LIVE_HUNLLEF_IDS = new HashSet<>(Arrays.asList(
		CRYSTAL_HUNLLEF_MELEE, CRYSTAL_HUNLLEF_RANGE, CRYSTAL_HUNLLEF_MAGIC,
		CORRUPTED_HUNLLEF_MELEE, CORRUPTED_HUNLLEF_RANGE, CORRUPTED_HUNLLEF_MAGIC));
	private static final Set<Integer> DANGEROUS_FLOOR_IDS = new HashSet<>(Arrays.asList(36047, 36048, 36150, 36151));
	private static final Set<Integer> ARENA_FLOOR_IDS = new HashSet<>(Arrays.asList(36046, 36047, 36048, 36149, 36150, 36151));

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private AutoGauntletPrayerConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private AutoGauntletPrayerOverlay overlay;

	private NPC hunllef;
	private Rs2PrayerEnum protectionPrayer = Rs2PrayerEnum.PROTECT_RANGE;
	private final Set<WorldPoint> dangerousFloor = new HashSet<>();
	private final Set<Integer> dangerousSceneTiles = new HashSet<>();
	private final Set<Integer> arenaSceneTiles = new HashSet<>();
	private TileObject selectedBarrier;
	private WorldPoint barrierApproachTarget;
	private WorldPoint movementTarget;
	private boolean running;
	private boolean wasInside;
	private boolean rewardAttemptRequired = true;
	private boolean completedOneRun;
	private int tick;
	private int nextOutsideActionTick;
	private int nextBarrierActionTick;
	private int lastAttackTick = -20;
	private int lastMoveTick = -20;
	private int tornadoPhaseUntilTick = -1;
	private int safeFloorObjectId = -1;
	private int arenaMinSceneX = -1;
	private int arenaMaxSceneX = -1;
	private int arenaMinSceneY = -1;
	private int arenaMaxSceneY = -1;
	private int lastMoveDx;
	private int lastMoveDy;
	private int tornadoCount;
	private String status = "Starting";
	private String lastLoggedStatus = "";

	@Provides
	AutoGauntletPrayerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(AutoGauntletPrayerConfig.class);
	}

	@Override
	protected void startUp()
	{
		running = true;
		resetRuntime();
		overlayManager.add(overlay);
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				hunllef = findHunllef();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		running = false;
		overlayManager.remove(overlay);
		resetRuntime();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			hunllef = null;
			dangerousFloor.clear();
			dangerousSceneTiles.clear();
			arenaSceneTiles.clear();
			selectedBarrier = null;
			barrierApproachTarget = null;
			movementTarget = null;
			resetArenaDetection();
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		if (HUNLLEF_IDS.contains(event.getNpc().getId()))
		{
			hunllef = event.getNpc();
			protectionPrayer = Rs2PrayerEnum.PROTECT_RANGE;
			trace("Hunllef appeared: id={}", hunllef.getId());
		}
		else if (isBossPhase() && isPotentialTornado(event.getNpc()))
		{
			tornadoPhaseUntilTick = Math.max(tornadoPhaseUntilTick, tick + 18);
			trace("Tornado-like NPC appeared: id={} name={} local={}", event.getNpc().getId(),
				event.getNpc().getName(), event.getNpc().getLocalLocation());
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		if (event.getNpc() == hunllef)
		{
			trace("Hunllef disappeared: id={}", event.getNpc().getId());
			hunllef = null;
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		final Projectile projectile = event.getProjectile();
		if (!isBossPhase() || projectile == null)
		{
			return;
		}

		final int id = projectile.getId();
		if (id == MAGE_PROJECTILE || id == CORRUPTED_MAGE_PROJECTILE
			|| id == PRAYER_DISABLE_PROJECTILE || id == CORRUPTED_PRAYER_DISABLE_PROJECTILE)
		{
			setProtection(Rs2PrayerEnum.PROTECT_MAGIC, "magic projectile " + id);
		}
		else if (id == RANGE_PROJECTILE || id == CORRUPTED_RANGE_PROJECTILE)
		{
			setProtection(Rs2PrayerEnum.PROTECT_RANGE, "ranged projectile " + id);
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (!(event.getActor() instanceof NPC))
		{
			return;
		}
		final NPC animatedNpc = (NPC) event.getActor();
		if (!HUNLLEF_IDS.contains(animatedNpc.getId()))
		{
			return;
		}
		hunllef = animatedNpc;
		if (hunllef.getAnimation() == TORNADO_SUMMON_ANIMATION)
		{
			tornadoPhaseUntilTick = Math.max(tornadoPhaseUntilTick, tick + 18);
			trace("Tornado summon animation; evasion window through tick {}", tornadoPhaseUntilTick);
			return;
		}
		if (hunllef.getAnimation() != ATTACK_STYLE_SWAP_ANIMATION)
		{
			return;
		}

		setProtection(protectionPrayer == Rs2PrayerEnum.PROTECT_RANGE
			? Rs2PrayerEnum.PROTECT_MAGIC : Rs2PrayerEnum.PROTECT_RANGE, "style-swap animation");
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		tick++;
		if (!running || client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
		{
			return;
		}

		final boolean inside = isInsideGauntlet();
		if (wasInside && !inside)
		{
			rewardAttemptRequired = true;
			completedOneRun = true;
			nextOutsideActionTick = tick + 3;
			hunllef = null;
			dangerousFloor.clear();
			dangerousSceneTiles.clear();
			arenaSceneTiles.clear();
			selectedBarrier = null;
			barrierApproachTarget = null;
			movementTarget = null;
			resetArenaDetection();
			setStatus("Run ended; waiting for reward");
		}
		wasInside = inside;

		if (!config.autoRun())
		{
			setStatus("Prayer-only mode");
			if (isBossPhase())
			{
				handlePrayerOnly();
			}
			return;
		}

		if (!inside)
		{
			handleOutside();
			return;
		}

		if (!isBossPhase())
		{
			handlePreparationRoom();
			return;
		}

		handleBossFight();
	}

	private void handleOutside()
	{
		if (completedOneRun && !config.loopRuns() && !rewardAttemptRequired)
		{
			setStatus("Finished");
			return;
		}

		if (tick < nextOutsideActionTick)
		{
			return;
		}

		if (rewardAttemptRequired)
		{
			setStatus("Checking reward chest");
			if (Rs2GameObject.findObjectById(REWARD_CHEST_ID) != null)
			{
				if (!Rs2GameObject.interact(REWARD_CHEST_ID, "Open"))
				{
					Rs2GameObject.interact(REWARD_CHEST_ID);
				}
			}
			rewardAttemptRequired = false;
			nextOutsideActionTick = tick + 4;
			return;
		}

		if (completedOneRun && !config.loopRuns())
		{
			setStatus("Finished");
			return;
		}

		if (Rs2GameObject.findObjectById(ENTRANCE_ID) == null)
		{
			setStatus("Waiting by Gauntlet entrance");
			nextOutsideActionTick = tick + 2;
			return;
		}

		setStatus("Entering Corrupted-NoPrep");
		final boolean clicked = Rs2GameObject.interact(ENTRANCE_ID, "Corrupted-NoPrep");
		trace("Entrance click result={}", clicked);
		// If entry was rejected because a reward was pending, the next cycle clears it.
		rewardAttemptRequired = true;
		nextOutsideActionTick = tick + 9;
	}

	private void handlePreparationRoom()
	{
		setStatus("Preparing and quick-passing barrier");
		Rs2Player.toggleRunEnergy(true);

		if (!Rs2Equipment.isWearing(CORRUPTED_BOW) && Rs2Inventory.contains(CORRUPTED_BOW))
		{
			Rs2Inventory.interact(CORRUPTED_BOW, "Wield");
			return;
		}

		if (config.autoPrayer())
		{
			ensureProtectionPrayer();
			ensureOffensivePrayer(CORRUPTED_BOW);
		}

		if (tick < nextBarrierActionTick)
		{
			return;
		}

		if (selectedBarrier == null)
		{
			selectedBarrier = nearestBarrier();
			barrierApproachTarget = null;
			if (selectedBarrier != null)
			{
				trace("Locked barrier id={} local={} world={}", selectedBarrier.getId(),
					selectedBarrier.getLocalLocation(), selectedBarrier.getWorldLocation());
			}
		}
		final TileObject barrier = selectedBarrier;
		if (barrier == null)
		{
			setStatus("Waiting for Hunllef barrier");
			nextBarrierActionTick = tick + 2;
			return;
		}

		final WorldPoint player = rawPlayerLocation();
		if (player == null)
		{
			return;
		}
		if (localDistance(client.getLocalPlayer().getLocalLocation(), barrier.getLocalLocation()) > 2)
		{
			if (barrierApproachTarget == null)
			{
				barrierApproachTarget = chooseBarrierApproachTile(barrier, player);
			}
			final WorldPoint approach = barrierApproachTarget;
			if (approach != null)
			{
				setStatus("Approaching Hunllef barrier");
				final boolean moved = Rs2Walker.walkFastCanvas(approach, true);
				trace("Barrier approach target={} result={}", approach, moved);
			}
			nextBarrierActionTick = tick + 2;
			return;
		}

		final String quickAction = secondObjectAction(barrier.getId());
		final String action = quickAction == null ? "Quick-pass" : quickAction;
		final boolean clicked = invokeBarrierSecondOption(barrier, action);
		trace("Barrier click action={} result={}", action, clicked);
		nextBarrierActionTick = tick + 5;
	}

	private void handlePrayerOnly()
	{
		if (hunllef == null || !LIVE_HUNLLEF_IDS.contains(hunllef.getId()))
		{
			hunllef = findHunllef();
		}
		if (hunllef != null && config.autoPrayer())
		{
			ensureProtectionPrayer();
			final int weapon = equippedCombatWeapon();
			if (weapon != -1)
			{
				ensureOffensivePrayer(weapon);
			}
		}
	}

	private void handleBossFight()
	{
		if (hunllef == null || !LIVE_HUNLLEF_IDS.contains(hunllef.getId()))
		{
			hunllef = findHunllef();
		}
		if (hunllef == null)
		{
			setStatus("Waiting for Hunllef");
			return;
		}

		setStatus("Fighting Hunllef");
		if (config.autoPrayer())
		{
			ensureProtectionPrayer();
		}

		scanDangerousFloor();
		final List<NPC> tornadoes = findTornadoes();
		tornadoCount = tornadoes.size();
		final boolean moved = handleHazards(tornadoes);

		if (eatIfNeeded())
		{
			return;
		}
		if (drinkIfNeeded())
		{
			return;
		}

		final int desiredWeapon = desiredWeaponFor(hunllef.getId());
		if (!Rs2Equipment.isWearing(desiredWeapon) && Rs2Inventory.contains(desiredWeapon))
		{
			setStatus(desiredWeapon == CORRUPTED_BOW ? "Switching to bow" : "Switching to staff");
			Rs2Inventory.interact(desiredWeapon, "Wield");
			lastAttackTick = tick;
			return;
		}

		if (config.autoPrayer())
		{
			ensureOffensivePrayer(desiredWeapon);
		}

		if (moved)
		{
			return;
		}

		final Player player = client.getLocalPlayer();
		final boolean targetingHunllef = player.getInteracting() == hunllef;
		if (!targetingHunllef || tick - lastAttackTick >= 4)
		{
			if (Rs2Npc.interact(hunllef, "Attack"))
			{
				lastAttackTick = tick;
			}
		}
	}

	private boolean handleHazards(List<NPC> tornadoes)
	{
		final WorldPoint player = rawPlayerLocation();
		if (player == null)
		{
			return false;
		}

		if (!tornadoes.isEmpty())
		{
			tornadoPhaseUntilTick = Math.max(tornadoPhaseUntilTick, tick + 3);
		}
		final boolean floorThreat = config.dodgeFloor() && isDangerousLocation(player);
		final int nearestTornado = nearestTornadoDistance(player, tornadoes);
		final boolean tornadoWindow = config.dodgeTornadoes() && tick <= tornadoPhaseUntilTick;
		final boolean tornadoThreat = config.dodgeTornadoes() && (nearestTornado <= 4 || tornadoWindow);
		if (movementTarget != null && !Rs2Player.isMoving() && !player.equals(movementTarget))
		{
			movementTarget = null;
		}
		final boolean targetBecameUnsafe = movementTarget != null
			&& isDangerousLocation(movementTarget)
			&& (Rs2Player.isMoving() || player.equals(movementTarget));
		if (!floorThreat && !tornadoThreat && !targetBecameUnsafe)
		{
			return false;
		}

		if (Rs2Player.isMoving() && movementTarget != null && !targetBecameUnsafe && nearestTornado > 1)
		{
			return true;
		}

		if (tick - lastMoveTick < 2 && !floorThreat && !targetBecameUnsafe)
		{
			return true;
		}

		final WorldPoint safe = chooseSafeTile(player, tornadoes, tornadoWindow);
		if (safe == null)
		{
			setStatus("No safe tile found");
			return true;
		}

		movementTarget = safe;
		setStatus(floorThreat || targetBecameUnsafe ? "Dodging floor" : "Kiting tornadoes");
		boolean clicked = Rs2Walker.walkFastCanvas(safe, true);
		if (clicked)
		{
			lastMoveTick = tick;
			lastMoveDx = Integer.compare(safe.getX(), player.getX());
			lastMoveDy = Integer.compare(safe.getY(), player.getY());
		}
		else
		{
			final WorldPoint emergency = chooseEmergencyStep(player, tornadoes);
			if (emergency != null)
			{
				movementTarget = emergency;
				clicked = Rs2Walker.walkFastCanvas(emergency, true);
				if (clicked)
				{
					lastMoveTick = tick;
					lastMoveDx = Integer.compare(emergency.getX(), player.getX());
					lastMoveDy = Integer.compare(emergency.getY(), player.getY());
				}
				trace("Emergency movement target={} result={}", emergency, clicked);
			}
		}
		trace("Move reason={} target={} tornadoDistance={} result={}", status, safe, nearestTornado, clicked);
		// A failed movement request must never fall through into an attack while a hazard is active.
		return true;
	}

	private WorldPoint chooseEmergencyStep(WorldPoint player, List<NPC> tornadoes)
	{
		WorldPoint best = null;
		int bestScore = Integer.MIN_VALUE;
		for (int dx = -2; dx <= 2; dx++)
		{
			for (int dy = -2; dy <= 2; dy++)
			{
				if (dx == 0 && dy == 0 || Math.max(Math.abs(dx), Math.abs(dy)) > 2)
				{
					continue;
				}
				final WorldPoint candidate = new WorldPoint(player.getX() + dx, player.getY() + dy, player.getPlane());
				if (!isArenaFloor(candidate) || isDangerousLocation(candidate) || !Rs2Tile.isWalkable(candidate)
					|| hunllef.getWorldArea().distanceTo(candidate) <= 1)
				{
					continue;
				}
				final int tornadoDistance = nearestTornadoDistance(candidate, tornadoes);
				final int continuation = Integer.signum(dx) * lastMoveDx + Integer.signum(dy) * lastMoveDy;
				final int score = (tornadoes.isEmpty() ? 0 : Math.min(tornadoDistance, 8) * 20) + continuation * 5;
				if (score > bestScore)
				{
					bestScore = score;
					best = candidate;
				}
			}
		}
		return best;
	}

	private WorldPoint chooseSafeTile(WorldPoint player, List<NPC> tornadoes, boolean tornadoWindow)
	{
		if (hunllef == null || hunllef.getWorldArea() == null)
		{
			return null;
		}

		WorldPoint best = null;
		int bestScore = Integer.MIN_VALUE;

		for (int dx = -6; dx <= 6; dx++)
		{
			for (int dy = -6; dy <= 6; dy++)
			{
				final int travel = Math.max(Math.abs(dx), Math.abs(dy));
				if (travel < 2 || travel > 6)
				{
					continue;
				}

				final WorldPoint candidate = new WorldPoint(player.getX() + dx, player.getY() + dy, player.getPlane());
				if (!arenaSceneTiles.isEmpty() && !isArenaFloor(candidate))
				{
					continue;
				}
				if (!Rs2Tile.isWalkable(candidate) || isDangerousLocation(candidate)
					|| hunllef.getWorldArea().distanceTo(candidate) <= 1)
				{
					continue;
				}

				final int tornadoDistance = nearestTornadoDistance(candidate, tornadoes);
				if (!tornadoes.isEmpty() && tornadoDistance < 3)
				{
					continue;
				}
				if (lineCrossesUnsafeTile(player, candidate))
				{
					continue;
				}

				final int bossDistance = hunllef.getWorldArea().distanceTo(candidate);
				final int tornadoScore = tornadoes.isEmpty()
					? (tornadoWindow ? travel * 18 : 0)
					: Math.min(tornadoDistance, 12) * 25;
				final LocalPoint candidateLocal = LocalPoint.fromWorld(client.getTopLevelWorldView(), candidate);
				final boolean nearHorizontalEdge = candidateLocal != null
					&& (candidateLocal.getSceneX() <= arenaMinSceneX + 1 || candidateLocal.getSceneX() >= arenaMaxSceneX - 1);
				final boolean nearVerticalEdge = candidateLocal != null
					&& (candidateLocal.getSceneY() <= arenaMinSceneY + 1 || candidateLocal.getSceneY() >= arenaMaxSceneY - 1);
				final int cornerPenalty = nearHorizontalEdge && nearVerticalEdge ? 45 : 0;
				final int continuation = Integer.signum(dx) * lastMoveDx + Integer.signum(dy) * lastMoveDy;
				final int score = tornadoScore + bossDistance * 4 - travel * 3
					+ continuation * 10 - cornerPenalty;
				if (score > bestScore)
				{
					bestScore = score;
					best = candidate;
				}
			}
		}

		// If a pattern blocks every clean line, getting off the current tile is still safer.
		if (best == null)
		{
			for (int radius = 1; radius <= 4 && best == null; radius++)
			{
				for (int dx = -radius; dx <= radius && best == null; dx++)
				{
					for (int dy = -radius; dy <= radius; dy++)
					{
						final WorldPoint candidate = new WorldPoint(player.getX() + dx, player.getY() + dy, player.getPlane());
						if ((arenaSceneTiles.isEmpty() || isArenaFloor(candidate))
							&& !isDangerousLocation(candidate) && hunllef.getWorldArea().distanceTo(candidate) > 1
							&& Rs2Tile.isWalkable(candidate))
						{
							best = candidate;
							break;
						}
					}
				}
			}
		}
		return best;
	}

	private boolean lineCrossesUnsafeTile(WorldPoint from, WorldPoint to)
	{
		final int steps = Math.max(Math.abs(to.getX() - from.getX()), Math.abs(to.getY() - from.getY()));
		for (int step = 1; step <= steps; step++)
		{
			final int x = from.getX() + Math.round((to.getX() - from.getX()) * (step / (float) steps));
			final int y = from.getY() + Math.round((to.getY() - from.getY()) * (step / (float) steps));
			final WorldPoint point = new WorldPoint(x, y, from.getPlane());
			if (isDangerousLocation(point) || hunllef.getWorldArea().contains(point))
			{
				return true;
			}
		}
		return false;
	}

	private int nearestTornadoDistance(WorldPoint point, List<NPC> tornadoes)
	{
		final LocalPoint pointLocal = LocalPoint.fromWorld(client.getTopLevelWorldView(), point);
		int distance = Integer.MAX_VALUE;
		for (NPC tornado : tornadoes)
		{
			final LocalPoint tornadoLocal = tornado.getLocalLocation();
			if (pointLocal != null && tornadoLocal != null)
			{
				distance = Math.min(distance, localDistance(pointLocal, tornadoLocal));
			}
		}
		return distance;
	}

	private boolean eatIfNeeded()
	{
		final double health = Rs2Player.getHealthPercentage();
		if (health <= 0 || health > config.eatAtPercent())
		{
			return false;
		}

		setStatus("Eating at " + Math.round(health) + "% HP");
		boolean ate = false;
		if (Rs2Inventory.contains(PADDLEFISH))
		{
			ate = Rs2Inventory.interact(PADDLEFISH, "Eat");
		}
		if ((health <= config.comboEatAtPercent() || !ate) && Rs2Inventory.contains(CORRUPTED_PADDLEFISH))
		{
			ate = Rs2Inventory.interact(CORRUPTED_PADDLEFISH, "Eat") || ate;
		}
		return ate;
	}

	private boolean drinkIfNeeded()
	{
		final int current = Rs2Player.getBoostedSkillLevel(Skill.PRAYER);
		final int maximum = Rs2Player.getRealSkillLevel(Skill.PRAYER);
		if (maximum <= 0 || current * 100 > maximum * config.drinkAtPrayerPercent())
		{
			return false;
		}

		for (int potion : EGNIOL_POTIONS)
		{
			if (Rs2Inventory.contains(potion))
			{
				setStatus("Drinking Egniol potion");
				return Rs2Inventory.interact(potion, "Drink");
			}
		}
		return false;
	}

	private int desiredWeaponFor(int hunllefId)
	{
		if (hunllefId == CORRUPTED_HUNLLEF_RANGE || hunllefId == CRYSTAL_HUNLLEF_RANGE)
		{
			return CORRUPTED_STAFF;
		}
		if (hunllefId == CORRUPTED_HUNLLEF_MAGIC || hunllefId == CRYSTAL_HUNLLEF_MAGIC)
		{
			return CORRUPTED_BOW;
		}
		final int equipped = equippedCombatWeapon();
		return equipped == CORRUPTED_STAFF || equipped == CORRUPTED_BOW ? equipped : CORRUPTED_BOW;
	}

	private int equippedCombatWeapon()
	{
		if (Rs2Equipment.isWearing(CORRUPTED_BOW))
		{
			return CORRUPTED_BOW;
		}
		if (Rs2Equipment.isWearing(CORRUPTED_STAFF))
		{
			return CORRUPTED_STAFF;
		}
		return -1;
	}

	private void ensureProtectionPrayer()
	{
		if (protectionPrayer != null && !Rs2Prayer.isPrayerActive(protectionPrayer))
		{
			Rs2Prayer.toggle(protectionPrayer, true);
		}
	}

	private void setProtection(Rs2PrayerEnum prayer, String reason)
	{
		if (prayer == null)
		{
			return;
		}
		if (protectionPrayer != prayer)
		{
			trace("Protection {} -> {} ({})", protectionPrayer, prayer, reason);
		}
		protectionPrayer = prayer;
		if (config.autoPrayer() && !Rs2Prayer.isPrayerActive(prayer))
		{
			Rs2Prayer.toggle(prayer, true);
		}
	}

	private void ensureOffensivePrayer(int weapon)
	{
		final Rs2PrayerEnum offensive = weapon == CORRUPTED_STAFF
			? Rs2Prayer.getBestMagePrayer() : Rs2Prayer.getBestRangePrayer();
		if (offensive != null && !Rs2Prayer.isPrayerActive(offensive))
		{
			Rs2Prayer.toggle(offensive, true);
		}
	}

	private void scanDangerousFloor()
	{
		dangerousFloor.clear();
		dangerousSceneTiles.clear();
		arenaSceneTiles.clear();
		if (!updateArenaSceneBounds())
		{
			return;
		}
		final Tile[][][] tiles = client.getTopLevelWorldView().getScene().getTiles();
		if (tiles == null)
		{
			return;
		}
		final int plane = client.getPlane();
		if (plane < 0 || plane >= tiles.length)
		{
			return;
		}

		final Map<Integer, Integer> floorCounts = new HashMap<>();
		for (int sceneX = arenaMinSceneX; sceneX <= arenaMaxSceneX; sceneX++)
		{
			for (int sceneY = arenaMinSceneY; sceneY <= arenaMaxSceneY; sceneY++)
			{
				final Tile tile = tiles[plane][sceneX][sceneY];
				if (tile == null)
				{
					continue;
				}
				arenaSceneTiles.add(sceneKey(tile.getLocalLocation()));
				final int floorId = floorObjectId(tile);
				if (floorId != -1)
				{
					floorCounts.merge(floorId, 1, Integer::sum);
				}
			}
		}

		if (safeFloorObjectId == -1)
		{
			safeFloorObjectId = floorCounts.entrySet().stream()
				.filter(entry -> !DANGEROUS_FLOOR_IDS.contains(entry.getKey()))
				.max(Map.Entry.comparingByValue())
				.map(Map.Entry::getKey)
				.orElse(-1);
			trace("Detected arena floor id={} counts={}", safeFloorObjectId, floorCounts);
		}

		for (int sceneX = arenaMinSceneX; sceneX <= arenaMaxSceneX; sceneX++)
		{
			for (int sceneY = arenaMinSceneY; sceneY <= arenaMaxSceneY; sceneY++)
			{
				final Tile tile = tiles[plane][sceneX][sceneY];
				if (tile == null)
				{
					continue;
				}
				final int floorId = floorObjectId(tile);
				if (DANGEROUS_FLOOR_IDS.contains(floorId)
					|| safeFloorObjectId != -1 && floorId != -1 && floorId != safeFloorObjectId)
				{
					dangerousSceneTiles.add(sceneKey(tile.getLocalLocation()));
					dangerousFloor.add(tile.getWorldLocation());
				}
			}
		}
	}

	private boolean updateArenaSceneBounds()
	{
		if (hunllef == null || hunllef.getWorldArea() == null)
		{
			return false;
		}
		final WorldPoint bossSouthWest = new WorldPoint(hunllef.getWorldArea().getX(),
			hunllef.getWorldArea().getY(), hunllef.getWorldArea().getPlane());
		final LocalPoint bossLocal = LocalPoint.fromWorld(client.getTopLevelWorldView(), bossSouthWest);
		if (bossLocal == null)
		{
			return false;
		}
		arenaMinSceneX = Math.max(0, bossLocal.getSceneX() - 4);
		arenaMaxSceneX = Math.min(103, bossLocal.getSceneX() + 7);
		arenaMinSceneY = Math.max(0, bossLocal.getSceneY() - 5);
		arenaMaxSceneY = Math.min(103, bossLocal.getSceneY() + 6);
		return arenaMaxSceneX - arenaMinSceneX == 11 && arenaMaxSceneY - arenaMinSceneY == 11;
	}

	private int floorObjectId(Tile tile)
	{
		if (tile.getGroundObject() != null)
		{
			return tile.getGroundObject().getId();
		}
		if (tile.getDecorativeObject() != null && ARENA_FLOOR_IDS.contains(tile.getDecorativeObject().getId()))
		{
			return tile.getDecorativeObject().getId();
		}
		for (GameObject object : tile.getGameObjects())
		{
			if (object != null && ARENA_FLOOR_IDS.contains(object.getId()))
			{
				return object.getId();
			}
		}
		return -1;
	}

	private boolean isDangerousLocation(WorldPoint point)
	{
		final LocalPoint local = LocalPoint.fromWorld(client.getTopLevelWorldView(), point);
		return local != null && dangerousSceneTiles.contains(sceneKey(local));
	}

	private boolean isArenaFloor(WorldPoint point)
	{
		final LocalPoint local = LocalPoint.fromWorld(client.getTopLevelWorldView(), point);
		return local != null && local.getSceneX() >= arenaMinSceneX && local.getSceneX() <= arenaMaxSceneX
			&& local.getSceneY() >= arenaMinSceneY && local.getSceneY() <= arenaMaxSceneY;
	}

	private static int sceneKey(LocalPoint local)
	{
		return (local.getSceneX() << 8) | local.getSceneY();
	}

	private NPC findHunllef()
	{
		final WorldPoint player = rawPlayerLocation();
		if (player == null)
		{
			return null;
		}
		return client.getNpcs().stream()
			.filter(npc -> npc != null && LIVE_HUNLLEF_IDS.contains(npc.getId()))
			.min(Comparator.comparingInt(npc -> npc.getWorldLocation().distanceTo(player)))
			.orElse(null);
	}

	private List<NPC> findTornadoes()
	{
		final List<NPC> tornadoes = new ArrayList<>();
		for (NPC npc : client.getNpcs())
		{
			if (isPotentialTornado(npc))
			{
				tornadoes.add(npc);
			}
		}
		return tornadoes;
	}

	private boolean isPotentialTornado(NPC npc)
	{
		if (npc == null || HUNLLEF_IDS.contains(npc.getId()))
		{
			return false;
		}
		if (npc.getId() == NORMAL_TORNADO_ID || npc.getId() == CORRUPTED_TORNADO_ID
			|| npc.getName() != null && npc.getName().toLowerCase().contains("tornado"))
		{
			return true;
		}
		if (arenaMinSceneX < 0 && !updateArenaSceneBounds())
		{
			return false;
		}
		final LocalPoint local = npc.getLocalLocation();
		return local != null && local.getSceneX() >= arenaMinSceneX && local.getSceneX() <= arenaMaxSceneX
			&& local.getSceneY() >= arenaMinSceneY && local.getSceneY() <= arenaMaxSceneY;
	}

	private TileObject nearestBarrier()
	{
		final Player player = client.getLocalPlayer();
		if (player == null || player.getLocalLocation() == null)
		{
			return null;
		}

		final List<TileObject> barriers = new ArrayList<>();
		final Tile[][][] tiles = client.getTopLevelWorldView().getScene().getTiles();
		final int plane = client.getTopLevelWorldView().getPlane();
		if (tiles == null || plane < 0 || plane >= tiles.length)
		{
			return null;
		}
		for (Tile[] column : tiles[plane])
		{
			if (column == null)
			{
				continue;
			}
			for (Tile tile : column)
			{
				if (tile == null)
				{
					continue;
				}
				addBarrier(barriers, tile.getGroundObject());
				addBarrier(barriers, tile.getDecorativeObject());
				addBarrier(barriers, tile.getWallObject());
				for (GameObject object : tile.getGameObjects())
				{
					addBarrier(barriers, object);
				}
			}
		}

		final LocalPoint playerLocal = player.getLocalLocation();
		final int startingRoom = Microbot.getVarbitValue(STARTING_ROOM_VARBIT);
		final int startingRoomX = startingRoom % 7;
		final int startingRoomY = startingRoom / 7;
		trace("Starting room varbit={} grid=({}, {}) barriers={}", startingRoom,
			startingRoomX, startingRoomY, barriers.size());
		if ((startingRoomX == 3) == (startingRoomY == 3))
		{
			return hunllef == null || hunllef.getLocalLocation() == null ? null : barriers.stream()
				.filter(barrier -> barrier.getLocalLocation() != null)
				.min(Comparator.comparingInt(barrier -> barrierAlignmentScore(
					playerLocal, hunllef.getLocalLocation(), barrier.getLocalLocation())))
				.orElse(null);
		}
		return barriers.stream()
			.filter(barrier -> barrier.getLocalLocation() != null)
			.min(Comparator.comparingInt(barrier -> startingRoomBarrierScore(
				playerLocal, barrier.getLocalLocation(), startingRoomX, startingRoomY)))
			.orElse(null);
	}

	private static int startingRoomBarrierScore(LocalPoint player, LocalPoint barrier,
		int startingRoomX, int startingRoomY)
	{
		final int deltaX = barrier.getSceneX() - player.getSceneX();
		final int deltaY = barrier.getSceneY() - player.getSceneY();
		final int wrongDirectionPenalty;
		final int forwardDistance;
		final int perpendicularDistance;
		if (startingRoomX < 3)
		{
			wrongDirectionPenalty = deltaX <= 0 ? 1000 : 0;
			forwardDistance = Math.abs(deltaX);
			perpendicularDistance = Math.abs(deltaY);
		}
		else if (startingRoomX > 3)
		{
			wrongDirectionPenalty = deltaX >= 0 ? 1000 : 0;
			forwardDistance = Math.abs(deltaX);
			perpendicularDistance = Math.abs(deltaY);
		}
		else if (startingRoomY < 3)
		{
			wrongDirectionPenalty = deltaY <= 0 ? 1000 : 0;
			forwardDistance = Math.abs(deltaY);
			perpendicularDistance = Math.abs(deltaX);
		}
		else
		{
			wrongDirectionPenalty = deltaY >= 0 ? 1000 : 0;
			forwardDistance = Math.abs(deltaY);
			perpendicularDistance = Math.abs(deltaX);
		}
		return wrongDirectionPenalty + forwardDistance * 10 + perpendicularDistance;
	}

	private static void addBarrier(List<TileObject> barriers, TileObject object)
	{
		if (object != null && (object.getId() == NORMAL_BARRIER_ID || object.getId() == CORRUPTED_BARRIER_ID))
		{
			barriers.add(object);
		}
	}

	private static int barrierAlignmentScore(LocalPoint player, LocalPoint boss, LocalPoint barrier)
	{
		final int playerX = player.getSceneX();
		final int playerY = player.getSceneY();
		final int bossX = boss.getSceneX();
		final int bossY = boss.getSceneY();
		final int barrierX = barrier.getSceneX();
		final int barrierY = barrier.getSceneY();
		final int vectorX = bossX - playerX;
		final int vectorY = bossY - playerY;
		final int barrierVectorX = barrierX - playerX;
		final int barrierVectorY = barrierY - playerY;
		final int lineLength = Math.max(1, Math.max(Math.abs(vectorX), Math.abs(vectorY)));
		final int lineOffset = Math.abs(barrierVectorX * vectorY - barrierVectorY * vectorX) / lineLength;
		final int dot = barrierVectorX * vectorX + barrierVectorY * vectorY;
		final int vectorLengthSquared = vectorX * vectorX + vectorY * vectorY;
		final int outsideSegmentPenalty = dot < 0 || dot > vectorLengthSquared ? 200 : 0;
		return localDistance(player, barrier) * 3 + localDistance(barrier, boss)
			+ lineOffset * 12 + outsideSegmentPenalty;
	}

	private WorldPoint chooseBarrierApproachTile(TileObject barrier, WorldPoint player)
	{
		final LocalPoint playerLocal = client.getLocalPlayer().getLocalLocation();
		final LocalPoint barrierLocal = barrier.getLocalLocation();
		if (playerLocal == null || barrierLocal == null)
		{
			return null;
		}
		/*
		 * The collision map in Gauntlet instances contains zeroed, unpainted tiles outside
		 * the room.  Treating those as reachable made walkFastCanvas place its destination
		 * flag in the black void and caused the player to slide along the wall indefinitely.
		 *
		 * Varbit 9291 tells us which side of the central room this starting room occupies.
		 * Its inverse is therefore the inside face of the Hunllef barrier.  Try that exact
		 * face first, then retain a rendered-floor fallback for malformed/missing varbits.
		 */
		final int startingRoom = Microbot.getVarbitValue(STARTING_ROOM_VARBIT);
		final int startingRoomX = startingRoom % 7;
		final int startingRoomY = startingRoom / 7;
		final int[] insideOffset = insideBarrierOffset(startingRoomX, startingRoomY);
		if (insideOffset != null)
		{
			final WorldPoint inside = approachTileAtOffset(barrierLocal, insideOffset[0], insideOffset[1]);
			if (inside != null)
			{
				trace("Barrier inside approach varbit={} grid=({}, {}) local=({}, {}) world={}",
					startingRoom, startingRoomX, startingRoomY,
					barrierLocal.getSceneX() + insideOffset[0],
					barrierLocal.getSceneY() + insideOffset[1], inside);
				return inside;
			}
		}

		WorldPoint best = null;
		int bestDistanceSquared = Integer.MAX_VALUE;
		final int[][] cardinalOffsets = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
		for (int[] offset : cardinalOffsets)
		{
			final int dx = offset[0];
			final int dy = offset[1];
			final int sceneX = barrierLocal.getSceneX() + dx;
			final int sceneY = barrierLocal.getSceneY() + dy;
			final LocalPoint candidateLocal = LocalPoint.fromScene(sceneX, sceneY, client.getTopLevelWorldView());
			if (candidateLocal == null || !hasRenderedFloor(sceneX, sceneY)
				|| !isSceneTileReachable(candidateLocal))
			{
				continue;
			}
			final WorldPoint candidate = WorldPoint.fromScene(client.getTopLevelWorldView(),
				sceneX, sceneY, player.getPlane());
			final int deltaX = sceneX - playerLocal.getSceneX();
			final int deltaY = sceneY - playerLocal.getSceneY();
			final int distanceSquared = deltaX * deltaX + deltaY * deltaY;
			if (distanceSquared < bestDistanceSquared)
			{
				bestDistanceSquared = distanceSquared;
				best = candidate;
			}
		}
		trace("Barrier rendered-floor fallback world={}", best);
		return best;
	}

	private static int[] insideBarrierOffset(int startingRoomX, int startingRoomY)
	{
		if (startingRoomY == 3 && startingRoomX < 3)
		{
			return new int[]{-1, 0};
		}
		if (startingRoomY == 3 && startingRoomX > 3)
		{
			return new int[]{1, 0};
		}
		if (startingRoomX == 3 && startingRoomY < 3)
		{
			return new int[]{0, -1};
		}
		if (startingRoomX == 3 && startingRoomY > 3)
		{
			return new int[]{0, 1};
		}
		return null;
	}

	private WorldPoint approachTileAtOffset(LocalPoint barrierLocal, int dx, int dy)
	{
		final int sceneX = barrierLocal.getSceneX() + dx;
		final int sceneY = barrierLocal.getSceneY() + dy;
		if (!hasRenderedFloor(sceneX, sceneY))
		{
			return null;
		}
		final LocalPoint local = LocalPoint.fromScene(sceneX, sceneY, client.getTopLevelWorldView());
		if (local == null || !isSceneTileReachable(local))
		{
			return null;
		}
		return WorldPoint.fromScene(client.getTopLevelWorldView(), sceneX, sceneY,
			client.getTopLevelWorldView().getPlane());
	}

	private boolean hasRenderedFloor(int sceneX, int sceneY)
	{
		final Tile[][][] tiles = client.getTopLevelWorldView().getScene().getTiles();
		final int plane = client.getTopLevelWorldView().getPlane();
		if (tiles == null || plane < 0 || plane >= tiles.length || sceneX < 0 || sceneY < 0
			|| sceneX >= tiles[plane].length || tiles[plane][sceneX] == null
			|| sceneY >= tiles[plane][sceneX].length)
		{
			return false;
		}
		final Tile tile = tiles[plane][sceneX][sceneY];
		return tile != null && (tile.getSceneTilePaint() != null || tile.getSceneTileModel() != null);
	}

	private boolean isSceneTileReachable(LocalPoint target)
	{
		final LocalPoint start = client.getLocalPlayer().getLocalLocation();
		final CollisionData[] collisionMaps = client.getTopLevelWorldView().getCollisionMaps();
		final int plane = client.getTopLevelWorldView().getPlane();
		if (start == null || target == null || collisionMaps == null || plane < 0 || plane >= collisionMaps.length)
		{
			return false;
		}

		final int[][] flags = collisionMaps[plane].getFlags();
		final boolean[][] visited = new boolean[104][104];
		final ArrayDeque<Integer> queue = new ArrayDeque<>();
		final int startX = start.getSceneX();
		final int startY = start.getSceneY();
		queue.add((startX << 16) | startY);
		visited[startX][startY] = true;

		while (!queue.isEmpty())
		{
			final int packed = queue.removeFirst();
			final int x = packed >>> 16;
			final int y = packed & 0xFFFF;
			if (x == target.getSceneX() && y == target.getSceneY())
			{
				return true;
			}
			addReachableNeighbour(queue, visited, flags, x, y, -1, 0, CollisionDataFlag.BLOCK_MOVEMENT_WEST);
			addReachableNeighbour(queue, visited, flags, x, y, 1, 0, CollisionDataFlag.BLOCK_MOVEMENT_EAST);
			addReachableNeighbour(queue, visited, flags, x, y, 0, -1, CollisionDataFlag.BLOCK_MOVEMENT_SOUTH);
			addReachableNeighbour(queue, visited, flags, x, y, 0, 1, CollisionDataFlag.BLOCK_MOVEMENT_NORTH);
		}
		return false;
	}

	private static void addReachableNeighbour(ArrayDeque<Integer> queue, boolean[][] visited, int[][] flags,
		int x, int y, int dx, int dy, int blockFlag)
	{
		final int nextX = x + dx;
		final int nextY = y + dy;
		if (nextX < 0 || nextY < 0 || nextX >= 104 || nextY >= 104 || visited[nextX][nextY])
		{
			return;
		}
		if ((flags[x][y] & blockFlag) != 0 || (flags[nextX][nextY] & CollisionDataFlag.BLOCK_MOVEMENT_FULL) != 0)
		{
			return;
		}
		visited[nextX][nextY] = true;
		queue.add((nextX << 16) | nextY);
	}

	private static int localDistance(LocalPoint first, LocalPoint second)
	{
		if (first == null || second == null)
		{
			return Integer.MAX_VALUE;
		}
		return Math.max(Math.abs(first.getSceneX() - second.getSceneX()),
			Math.abs(first.getSceneY() - second.getSceneY()));
	}

	/**
	 * Invoke option 2 only after our own instance-safe approach logic has put the player beside
	 * the barrier. The normal helper calculates the correct interaction coordinates for this
	 * multi-tile object; its optional reachability wrapper is deliberately not used here.
	 */
	private boolean invokeBarrierSecondOption(TileObject barrier, String action)
	{
		return Rs2GameObject.interact(barrier, action);
	}

	private String secondObjectAction(int objectId)
	{
		final ObjectComposition composition = client.getObjectDefinition(objectId);
		if (composition == null || composition.getActions() == null || composition.getActions().length < 2)
		{
			return null;
		}
		return composition.getActions()[1];
	}

	private boolean isInsideGauntlet()
	{
		return Microbot.getVarbitValue(GAUNTLET_MAP_VARBIT) == 1
			|| Rs2Inventory.contains(CORRUPTED_BOW)
			|| Rs2Inventory.contains(CORRUPTED_STAFF);
	}

	private boolean isBossPhase()
	{
		return Microbot.getVarbitValue(BOSS_PHASE_VARBIT) == 1;
	}

	private WorldPoint rawPlayerLocation()
	{
		return client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
	}

	private void setStatus(String newStatus)
	{
		status = newStatus;
		if (!newStatus.equals(lastLoggedStatus))
		{
			trace("State: {}", newStatus);
			lastLoggedStatus = newStatus;
		}
	}

	private void trace(String message, Object... args)
	{
		if (config != null && config.diagnosticLogging())
		{
			log.info("[AutoGauntlet] " + message, args);
		}
	}

	private void resetRuntime()
	{
		hunllef = null;
		protectionPrayer = Rs2PrayerEnum.PROTECT_RANGE;
		dangerousFloor.clear();
		dangerousSceneTiles.clear();
		arenaSceneTiles.clear();
		selectedBarrier = null;
		barrierApproachTarget = null;
		movementTarget = null;
		resetArenaDetection();
		wasInside = false;
		rewardAttemptRequired = true;
		completedOneRun = false;
		tick = 0;
		nextOutsideActionTick = 0;
		nextBarrierActionTick = 0;
		lastAttackTick = -20;
		lastMoveTick = -20;
		tornadoPhaseUntilTick = -1;
		lastMoveDx = 0;
		lastMoveDy = 0;
		tornadoCount = 0;
		status = "Starting";
		lastLoggedStatus = "";
	}

	private void resetArenaDetection()
	{
		safeFloorObjectId = -1;
		arenaMinSceneX = -1;
		arenaMaxSceneX = -1;
		arenaMinSceneY = -1;
		arenaMaxSceneY = -1;
	}

	String getStatus()
	{
		return status;
	}

	String getPrayerStatus()
	{
		return protectionPrayer == Rs2PrayerEnum.PROTECT_MAGIC ? "Magic" : "Ranged";
	}

	String getWeaponStatus()
	{
		final int weapon = equippedCombatWeapon();
		return weapon == CORRUPTED_BOW ? "Bow" : weapon == CORRUPTED_STAFF ? "Staff" : "None";
	}

	String getHazardStatus()
	{
		return dangerousFloor.size() + " floor / " + tornadoCount + " tornado";
	}
}
