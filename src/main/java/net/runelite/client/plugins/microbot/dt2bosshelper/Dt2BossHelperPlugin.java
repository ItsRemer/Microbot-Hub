package net.runelite.client.plugins.microbot.dt2bosshelper;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicsObjectCreated;
import net.runelite.api.events.NpcChanged;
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
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import net.runelite.client.ui.overlay.OverlayManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = PluginConstants.DEFAULT_PREFIX + "DT2 Boss Helper",
	description = "Near Reality prayer and visual helper for all Desert Treasure II bosses, including Awakened mode",
	tags = {"dt2", "desert treasure 2", "vardorvis", "duke sucellus", "leviathan", "whisperer", "awakened", "prayer"},
	authors = {"elite", "Codex"},
	version = Dt2BossHelperPlugin.version,
	minClientVersion = "2.6.20",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
public class Dt2BossHelperPlugin extends Plugin
{
	public static final String version = "1.0.0";

	private static final Logger log = LoggerFactory.getLogger(Dt2BossHelperPlugin.class);
	private static final int CYCLES_PER_TICK = 30;
	private static final Color DANGER = new Color(255, 45, 45);
	private static final Color SAFE = new Color(30, 255, 100);
	private static final Color TARGET = new Color(60, 210, 255);
	private static final Color WARNING = new Color(255, 180, 40);

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private Dt2BossHelperConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private Dt2BossOverlay overlay;
	@Inject
	private Dt2SceneOverlay sceneOverlay;

	private final Map<Projectile, IncomingAttack> incomingProjectiles = new IdentityHashMap<>();
	private final Set<Projectile> seenUnknownProjectiles = Collections.newSetFromMap(new IdentityHashMap<>());
	private final List<TimedMarker> timedMarkers = new ArrayList<>();

	private volatile Dt2Boss boss = Dt2Boss.NONE;
	private volatile Dt2PrayerStyle recommendedPrayer = Dt2PrayerStyle.NONE;
	private volatile String recommendationSource = "Waiting";
	private volatile String instruction = "Enter a DT2 boss arena";
	private volatile String activePrayer = "None";
	private volatile String incomingLabel = "None";
	private volatile int incomingTicks = -1;
	private volatile int lastAnimation = -1;
	private volatile List<Dt2SceneMarker> sceneMarkers = Collections.emptyList();

	private NPC bossNpc;
	private Dt2PrayerStyle lastCombatStyle = Dt2PrayerStyle.NONE;
	private boolean bossCombatActive;
	private boolean running;
	private int tick;
	private int warningUntilTick = -1;
	private int missingBossTicks;
	private int lastPrayerInvokeTick = -1;
	private Dt2PrayerStyle lastInvokedPrayer = Dt2PrayerStyle.NONE;
	private Dt2PrayerStyle forcedPrayer = Dt2PrayerStyle.NONE;
	private String forcedPrayerSource = "";
	private int forcedPrayerUntilTick = -1;

	@Provides
	Dt2BossHelperConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(Dt2BossHelperConfig.class);
	}

	@Override
	protected void startUp()
	{
		running = true;
		resetEncounter();
		overlayManager.add(overlay);
		overlayManager.add(sceneOverlay);
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				tick = client.getTickCount();
				refreshBoss();
				refreshPrayerRecommendation();
				publishSceneMarkers();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		running = false;
		overlayManager.remove(sceneOverlay);
		overlayManager.remove(overlay);
		resetEncounter();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			resetEncounter();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		tick = client.getTickCount();
		refreshBoss();
		removeExpiredProjectiles();
		removeExpiredMarkers();
		refreshPrayerRecommendation();
		refreshInstruction();
		publishSceneMarkers();
		activePrayer = activeProtectionPrayer();
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		final NPC npc = event.getNpc();
		final Dt2Boss detected = Dt2Boss.fromNpc(npc.getId(), npc.getName());
		if (detected != Dt2Boss.NONE || isHelperNpc(npc.getId()))
		{
			trace("NPC_SPAWN boss={} id={} index={} name={} animation={} local={}", detected,
				npc.getId(), npc.getIndex(), npc.getName(), npc.getAnimation(), npc.getLocalLocation());
			refreshBoss();
		}
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		final NPC npc = event.getNpc();
		if (Dt2Boss.fromNpc(npc.getId(), npc.getName()) != Dt2Boss.NONE || isHelperNpc(npc.getId()))
		{
			trace("NPC_CHANGED id={} name={} animation={}", npc.getId(), npc.getName(), npc.getAnimation());
			refreshBoss();
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		final NPC npc = event.getNpc();
		if (Dt2Boss.fromNpc(npc.getId(), npc.getName()) != Dt2Boss.NONE || isHelperNpc(npc.getId()))
		{
			trace("NPC_DESPAWN id={} name={}", npc.getId(), npc.getName());
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		if (boss == Dt2Boss.NONE || !isBossEnabled(boss))
		{
			return;
		}

		final Projectile projectile = event.getProjectile();
		if (projectile == null)
		{
			return;
		}

		final Dt2PrayerStyle style = prayerForProjectile(boss, projectile.getId());
		if (style == Dt2PrayerStyle.NONE)
		{
			if (config.diagnosticLogging() && seenUnknownProjectiles.add(projectile))
			{
				trace("PROJECTILE_OTHER boss={} id={} remaining={} source={} target={} destination={}", boss,
					projectile.getId(), projectile.getRemainingCycles(), actorName(projectile.getSourceActor()),
					actorName(projectile.getTargetActor()), event.getPosition());
			}
			return;
		}

		if (projectile.getRemainingCycles() <= 0)
		{
			return;
		}

		if (!incomingProjectiles.containsKey(projectile))
		{
			final String source = projectileSource(boss, projectile.getId(), style);
			incomingProjectiles.put(projectile, new IncomingAttack(style, source));
			trace("PROJECTILE boss={} id={} style={} remaining={} source={} target={} destination={}", boss,
				projectile.getId(), style, projectile.getRemainingCycles(), actorName(projectile.getSourceActor()),
				actorName(projectile.getTargetActor()), event.getPosition());
		}

		if (boss == Dt2Boss.LEVIATHAN || boss == Dt2Boss.WHISPERER)
		{
			lastCombatStyle = style;
		}
		refreshPrayerRecommendation();
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (!(event.getActor() instanceof NPC))
		{
			return;
		}

		final NPC npc = (NPC) event.getActor();
		final Dt2Boss actorBoss = Dt2Boss.fromNpc(npc.getId(), npc.getName());
		if (actorBoss == Dt2Boss.NONE && !(boss != Dt2Boss.NONE && isHelperForBoss(boss, npc.getId())))
		{
			return;
		}
		if (boss == Dt2Boss.NONE && actorBoss != Dt2Boss.NONE)
		{
			setBoss(actorBoss, npc);
		}
		if (actorBoss != Dt2Boss.NONE && boss != actorBoss)
		{
			return;
		}

		lastAnimation = npc.getAnimation();
		trace("ANIMATION boss={} id={} name={} animation={} pose={} interacting={}", boss, npc.getId(),
			npc.getName(), lastAnimation, npc.getPoseAnimation(), actorName(npc.getInteracting()));
		handleAnimation(lastAnimation);
	}

	@Subscribe
	public void onGraphicsObjectCreated(GraphicsObjectCreated event)
	{
		if (boss == Dt2Boss.NONE || !isBossEnabled(boss) || event.getGraphicsObject() == null
			|| event.getGraphicsObject().getLocation() == null)
		{
			return;
		}

		final int id = event.getGraphicsObject().getId();
		final LocalPoint location = event.getGraphicsObject().getLocation();
		final TimedMarker marker = markerForGraphic(boss, id, location);
		if (marker != null)
		{
			timedMarkers.add(marker);
			trace("GRAPHIC_MARKER boss={} id={} local={} label={} expires={}", boss, id, location,
				marker.marker.getLabel(), marker.expiresAtTick);
		}
		else if (config.diagnosticLogging() && id >= 2431 && id <= 2525)
		{
			trace("GRAPHIC_OTHER boss={} id={} local={}", boss, id, location);
		}
	}

	private void refreshBoss()
	{
		NPC foundNpc = null;
		Dt2Boss foundBoss = Dt2Boss.NONE;
		for (NPC npc : client.getNpcs())
		{
			final Dt2Boss candidate = Dt2Boss.fromNpc(npc.getId(), npc.getName());
			if (candidate == Dt2Boss.NONE || !isBossEnabled(candidate))
			{
				continue;
			}
			if (foundNpc == null || isCombatActive(npc, candidate))
			{
				foundNpc = npc;
				foundBoss = candidate;
			}
			if (isCombatActive(npc, candidate))
			{
				break;
			}
		}

		if (foundBoss == Dt2Boss.NONE)
		{
			missingBossTicks++;
			if (missingBossTicks > 2 && boss != Dt2Boss.NONE)
			{
				setBoss(Dt2Boss.NONE, null);
			}
			return;
		}

		missingBossTicks = 0;
		if (boss != foundBoss)
		{
			setBoss(foundBoss, foundNpc);
		}
		else
		{
			bossNpc = foundNpc;
			bossCombatActive = isCombatActive(foundNpc, foundBoss);
		}
	}

	private void setBoss(Dt2Boss nextBoss, NPC npc)
	{
		if (boss == nextBoss && bossNpc == npc)
		{
			return;
		}
		trace("BOSS_CHANGE from={} to={} npcId={} name={} awakened={}", boss, nextBoss,
			npc == null ? -1 : npc.getId(), npc == null ? null : npc.getName(), config.awakenedMode());
		boss = nextBoss;
		bossNpc = npc;
		bossCombatActive = npc != null && isCombatActive(npc, nextBoss);
		incomingProjectiles.clear();
		seenUnknownProjectiles.clear();
		timedMarkers.clear();
		sceneMarkers = Collections.emptyList();
		lastCombatStyle = Dt2PrayerStyle.NONE;
		forcedPrayer = Dt2PrayerStyle.NONE;
		forcedPrayerSource = "";
		forcedPrayerUntilTick = -1;
		recommendedPrayer = Dt2PrayerStyle.NONE;
		recommendationSource = "Waiting";
		incomingLabel = "None";
		incomingTicks = -1;
		warningUntilTick = -1;
		lastAnimation = -1;
		instruction = nextBoss == Dt2Boss.NONE ? "Enter a DT2 boss arena" : baselineInstruction(nextBoss);
	}

	private void handleAnimation(int animation)
	{
		switch (boss)
		{
			case VARDORVIS:
				if (animation == 10340)
				{
					lastCombatStyle = Dt2PrayerStyle.MELEE;
				}
				else if (animation == 10341)
				{
					showWarning("MOVE: darting spikes are about to erupt", 5);
				}
				else if (animation == 10342 || animation == 10343)
				{
					showWarning("STRANGLE: clear every spore immediately", config.awakenedMode() ? 6 : 8);
				}
				else if (animation == 10348)
				{
					showWarning(config.awakenedMode()
						? "HEADS: prepare for paired Range/Magic prayer flicks"
						: "HEAD: switch for the prayer-disabling projectile", 5);
				}
				break;
			case DUKE:
				if (animation == 10176)
				{
					lastCombatStyle = Dt2PrayerStyle.MELEE;
					setImmediatePrayer(Dt2PrayerStyle.MELEE, "Duke slam");
				}
				else if (animation == 10177 || animation == 10178)
				{
					lastCombatStyle = Dt2PrayerStyle.MAGIC;
					setImmediatePrayer(Dt2PrayerStyle.MAGIC, "Duke magic attack");
				}
				else if (animation == 10180)
				{
					showWarning("GAZE: hide behind a pillar now", 7);
				}
				break;
			case LEVIATHAN:
				if (animation == 10282 || animation == 10294)
				{
					showWarning("STUNNED: move behind Leviathan and attack", config.awakenedMode() ? 4 : 7);
				}
				else if (animation == 10285 || animation == 10286)
				{
					showWarning("LIGHTNING: keep moving around Leviathan", 7);
				}
				else if (animation == 10288 || animation == 10289)
				{
					showWarning("BOULDERS: move away from falling debris", 6);
				}
				break;
			case WHISPERER:
				if (animation >= 10235 && animation <= 10240)
				{
					lastCombatStyle = Dt2PrayerStyle.RANGE;
					setImmediatePrayer(Dt2PrayerStyle.RANGE, "Whisperer ranged animation");
				}
				else if (animation >= 10241 && animation <= 10246)
				{
					lastCombatStyle = Dt2PrayerStyle.MAGIC;
					setImmediatePrayer(Dt2PrayerStyle.MAGIC, "Whisperer magic animation");
				}
				else if (animation == 10234)
				{
					lastCombatStyle = Dt2PrayerStyle.MELEE;
					setImmediatePrayer(Dt2PrayerStyle.MELEE, "Whisperer melee punish");
					showWarning("MOVE AWAY: Whisperer is using her melee punish", 4);
				}
				else if (animation == 10250 || animation == 10251)
				{
					showWarning("SCREECH: enter Shadow Realm and hide behind the safe column", 10);
				}
				else if (animation == 10254 || animation == 10255)
				{
					showWarning("SPECIAL: enter Shadow Realm and inspect the arena", 10);
				}
				else if (animation >= 10256 && animation <= 10259)
				{
					showWarning("SOUL SIPHON: kill the vulnerable souls", 10);
				}
				break;
			default:
				break;
		}
	}

	private void setImmediatePrayer(Dt2PrayerStyle style, String source)
	{
		forcedPrayer = style;
		forcedPrayerSource = source;
		forcedPrayerUntilTick = client.getTickCount() + 4;
		recommendedPrayer = style;
		recommendationSource = source;
		incomingLabel = style.getDisplayName();
		incomingTicks = 0;
		ensurePrayer(style, source);
	}

	private void refreshPrayerRecommendation()
	{
		final Map.Entry<Projectile, IncomingAttack> nearest = nearestIncoming();
		if (nearest != null)
		{
			final IncomingAttack attack = nearest.getValue();
			recommendedPrayer = attack.style;
			recommendationSource = attack.source;
			incomingLabel = attack.style.getDisplayName();
			incomingTicks = cyclesToTicks(nearest.getKey().getRemainingCycles());
		}
		else
		{
			incomingLabel = "None";
			incomingTicks = -1;
			if (forcedPrayer != Dt2PrayerStyle.NONE && tick <= forcedPrayerUntilTick)
			{
				recommendedPrayer = forcedPrayer;
				recommendationSource = forcedPrayerSource;
			}
			else
			{
				forcedPrayer = Dt2PrayerStyle.NONE;
				forcedPrayerSource = "";
				forcedPrayerUntilTick = -1;
				recommendedPrayer = baselinePrayer();
				recommendationSource = baselineSource();
			}
		}
		ensurePrayer(recommendedPrayer, recommendationSource);
	}

	private Map.Entry<Projectile, IncomingAttack> nearestIncoming()
	{
		return incomingProjectiles.entrySet().stream()
			.filter(entry -> entry.getKey() != null && entry.getKey().getRemainingCycles() > 0)
			.min(Comparator.comparingInt(entry -> entry.getKey().getRemainingCycles()))
			.orElse(null);
	}

	private Dt2PrayerStyle baselinePrayer()
	{
		if (!bossCombatActive)
		{
			return Dt2PrayerStyle.NONE;
		}
		if ((boss == Dt2Boss.VARDORVIS || boss == Dt2Boss.DUKE) && config.restoreBaseline())
		{
			return Dt2PrayerStyle.MELEE;
		}
		if (boss == Dt2Boss.LEVIATHAN || boss == Dt2Boss.WHISPERER)
		{
			return lastCombatStyle;
		}
		return Dt2PrayerStyle.NONE;
	}

	private String baselineSource()
	{
		if (!bossCombatActive)
		{
			return "Waiting for combat";
		}
		if (boss == Dt2Boss.VARDORVIS && config.restoreBaseline())
		{
			return "Vardorvis body";
		}
		if (boss == Dt2Boss.DUKE && config.restoreBaseline())
		{
			return "Duke baseline";
		}
		return lastCombatStyle == Dt2PrayerStyle.NONE ? "Waiting for attack" : "Last attack style";
	}

	private void ensurePrayer(Dt2PrayerStyle style, String source)
	{
		if (!config.autoPrayer() || style == Dt2PrayerStyle.NONE || style.getPrayer() == null
			|| client.getBoostedSkillLevel(Skill.PRAYER) <= 0 || client.isPrayerActive(style.getPrayer()))
		{
			return;
		}

		final int currentTick = client.getTickCount();
		if (currentTick == lastPrayerInvokeTick && style == lastInvokedPrayer)
		{
			return;
		}
		lastPrayerInvokeTick = currentTick;
		lastInvokedPrayer = style;
		final Rs2PrayerEnum prayer = style.getMicrobotPrayer();
		trace("PRAYER action={} source={} activeBefore={}", prayer, source, activeProtectionPrayer());
		final NewMenuEntry entry = new NewMenuEntry()
			.param0(-1)
			.param1(prayer.getIndex())
			.opcode(MenuAction.CC_OP.getId())
			.identifier(1)
			.itemId(-1)
			.option("Activate");
		final Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
		Microbot.doInvoke(entry, bounds);
	}

	private void removeExpiredProjectiles()
	{
		incomingProjectiles.entrySet().removeIf(entry -> entry.getKey() == null
			|| entry.getKey().getRemainingCycles() <= 0);
	}

	private void removeExpiredMarkers()
	{
		timedMarkers.removeIf(marker -> marker.expiresAtTick < tick);
	}

	private void publishSceneMarkers()
	{
		if (boss == Dt2Boss.NONE)
		{
			sceneMarkers = Collections.emptyList();
			return;
		}

		final List<Dt2SceneMarker> next = new ArrayList<>();
		for (TimedMarker timedMarker : timedMarkers)
		{
			next.add(timedMarker.marker);
		}

		for (NPC npc : client.getNpcs())
		{
			final LocalPoint location = npc.getLocalLocation();
			if (location == null)
			{
				continue;
			}
			final int id = npc.getId();
			switch (boss)
			{
				case VARDORVIS:
					if (id == 12227 || id == 12229)
					{
						next.add(new Dt2SceneMarker(location, "AXE", DANGER, 1));
					}
					else if (id == 12226)
					{
						next.add(new Dt2SceneMarker(location, "HEAD", TARGET, 1));
					}
					break;
				case LEVIATHAN:
					if (id == 12220)
					{
						final int diameter = config.awakenedMode() ? 7 : 5;
						next.add(new Dt2SceneMarker(location, "DAMAGE BUFF", SAFE, diameter));
					}
					else if (id == 12222)
					{
						next.add(new Dt2SceneMarker(location, "TORNADO", DANGER, 2));
					}
					break;
				case DUKE:
					if (id == 12198)
					{
						next.add(new Dt2SceneMarker(location, "GAS VENT", DANGER, 3));
					}
					break;
				case WHISPERER:
					if (id == 12208)
					{
						next.add(new Dt2SceneMarker(location, "TENTACLE", DANGER, 1));
					}
					else if (id == 12209 || id == 12210)
					{
						next.add(new Dt2SceneMarker(location, "HIDE", SAFE, 1));
					}
					else if (id == 12211 || id == 12212)
					{
						next.add(new Dt2SceneMarker(location, "SOUL", TARGET, 1));
					}
					break;
				default:
					break;
			}
		}

		next.sort(Comparator.comparing(Dt2SceneMarker::getLabel));
		sceneMarkers = Collections.unmodifiableList(next);
	}

	private TimedMarker markerForGraphic(Dt2Boss activeBoss, int id, LocalPoint location)
	{
		switch (activeBoss)
		{
			case VARDORVIS:
				if (id >= 2508 && id <= 2518)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "SPIKE", DANGER, 1), tick + 5);
				}
				break;
			case DUKE:
				if (id == 2431 || id == 2432)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "GAS", DANGER, 3), tick + 7);
				}
				if (id >= 2440 && id <= 2443)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "SLAM", DANGER, 1), tick + 3);
				}
				break;
			case LEVIATHAN:
				if (id >= 2475 && id <= 2480)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "BOULDER", DANGER, 1), tick + 7);
				}
				if (id >= 2494 && id <= 2506)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "DANGER", DANGER, 1), tick + 6);
				}
				if (id == 2507)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "TORNADO", DANGER, 2), tick + 4);
				}
				break;
			case WHISPERER:
				if (id >= 2452 && id <= 2454)
				{
					return new TimedMarker(new Dt2SceneMarker(location, "TENTACLE", DANGER, 1), tick + 4);
				}
				break;
			default:
				break;
		}
		return null;
	}

	private void refreshInstruction()
	{
		if (boss == Dt2Boss.NONE)
		{
			instruction = "Enter a DT2 boss arena";
		}
		else if (warningUntilTick < tick)
		{
			instruction = baselineInstruction(boss);
		}
	}

	private String baselineInstruction(Dt2Boss activeBoss)
	{
		switch (activeBoss)
		{
			case VARDORVIS:
				return config.awakenedMode()
					? "Protect Melee; flick paired heads and prioritise four-axe movement"
					: "Protect Melee; flick the head and dodge axes, spikes, and strangle";
			case DUKE:
				return config.awakenedMode()
					? "Protect Melee; avoid bile pools and the moving shadow orb"
					: "Protect Melee; step attacks and hide from the freezing gaze";
			case LEVIATHAN:
				return config.awakenedMode()
					? "Match every volley; kite the tornado and stay near the damage buff"
					: "Match every volley; stun, move behind, and use the damage buff";
			case WHISPERER:
				return config.awakenedMode()
					? "Match the five-hit pattern; keep moving through enhanced tentacles"
					: "Match Range/Magic; move after attacks and enter Shadow Realm for specials";
			default:
				return "Enter a DT2 boss arena";
		}
	}

	private void showWarning(String message, int durationTicks)
	{
		instruction = message;
		warningUntilTick = Math.max(warningUntilTick, tick + durationTicks);
		trace("WARNING message={} until={}", message, warningUntilTick);
	}

	private static Dt2PrayerStyle prayerForProjectile(Dt2Boss activeBoss, int projectileId)
	{
		switch (activeBoss)
		{
			case VARDORVIS:
				if (projectileId == 2520)
				{
					return Dt2PrayerStyle.MAGIC;
				}
				if (projectileId == 2521)
				{
					return Dt2PrayerStyle.RANGE;
				}
				break;
			case DUKE:
				if (projectileId == 2434)
				{
					return Dt2PrayerStyle.MAGIC;
				}
				break;
			case LEVIATHAN:
				if (projectileId == 2487)
				{
					return Dt2PrayerStyle.RANGE;
				}
				if (projectileId == 2488)
				{
					return Dt2PrayerStyle.MELEE;
				}
				if (projectileId == 2489)
				{
					return Dt2PrayerStyle.MAGIC;
				}
				break;
			case WHISPERER:
				if (projectileId == 2444)
				{
					return Dt2PrayerStyle.RANGE;
				}
				if (projectileId == 2445)
				{
					return Dt2PrayerStyle.MAGIC;
				}
				break;
			default:
				break;
		}
		return Dt2PrayerStyle.NONE;
	}

	private static String projectileSource(Dt2Boss activeBoss, int projectileId, Dt2PrayerStyle style)
	{
		if (activeBoss == Dt2Boss.VARDORVIS)
		{
			return "Vardorvis head " + style.getDisplayName();
		}
		if (activeBoss == Dt2Boss.LEVIATHAN)
		{
			return "Leviathan volley";
		}
		if (activeBoss == Dt2Boss.WHISPERER)
		{
			return "Whisperer projectile";
		}
		if (activeBoss == Dt2Boss.DUKE && projectileId == 2434)
		{
			return "Duke magic projectile";
		}
		return activeBoss.getDisplayName();
	}

	private boolean isBossEnabled(Dt2Boss candidate)
	{
		switch (candidate)
		{
			case VARDORVIS:
				return config.vardorvis();
			case DUKE:
				return config.duke();
			case LEVIATHAN:
				return config.leviathan();
			case WHISPERER:
				return config.whisperer();
			default:
				return false;
		}
	}

	private static boolean isCombatActive(NPC npc, Dt2Boss candidate)
	{
		if (npc == null || candidate == Dt2Boss.NONE || npc.getHealthRatio() == 0)
		{
			return false;
		}
		final int id = npc.getId();
		switch (candidate)
		{
			case VARDORVIS:
				return id == 12223 || id == 12224 || npc.getHealthRatio() > 0;
			case DUKE:
				return id == 12191 || id == 12195 || npc.getHealthRatio() > 0;
			case LEVIATHAN:
				return id == 12214 || id == 12215 || npc.getHealthRatio() > 0;
			case WHISPERER:
				return id >= 12204 && id <= 12207 || npc.getHealthRatio() > 0;
			default:
				return false;
		}
	}

	private static boolean isHelperNpc(int id)
	{
		return id == 12198 || id == 12208 || id == 12209 || id == 12210 || id == 12211 || id == 12212
			|| id == 12216 || id == 12217 || id == 12218 || id == 12220 || id == 12222
			|| id == 12225 || id == 12226 || id == 12227 || id == 12229;
	}

	private static boolean isHelperForBoss(Dt2Boss activeBoss, int id)
	{
		switch (activeBoss)
		{
			case VARDORVIS:
				return id == 12225 || id == 12226 || id == 12227 || id == 12229;
			case LEVIATHAN:
				return id == 12216 || id == 12217 || id == 12218 || id == 12220 || id == 12222;
			case WHISPERER:
				return id >= 12208 && id <= 12212;
			case DUKE:
				return id == 12198;
			default:
				return false;
		}
	}

	private String activeProtectionPrayer()
	{
		if (client == null || client.getGameState() != GameState.LOGGED_IN)
		{
			return "None";
		}
		if (client.isPrayerActive(Prayer.PROTECT_FROM_MAGIC))
		{
			return "Magic";
		}
		if (client.isPrayerActive(Prayer.PROTECT_FROM_MISSILES))
		{
			return "Range";
		}
		if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
		{
			return "Melee";
		}
		return "None";
	}

	private static int cyclesToTicks(int cycles)
	{
		return Math.max(0, (cycles + CYCLES_PER_TICK - 1) / CYCLES_PER_TICK);
	}

	private static String actorName(Actor actor)
	{
		return actor == null || actor.getName() == null ? "none" : actor.getName();
	}

	private void trace(String format, Object... args)
	{
		if (config != null && config.diagnosticLogging())
		{
			log.info("[Dt2BossHelperTrace] tick={} " + format, prependTick(args));
		}
	}

	private Object[] prependTick(Object[] args)
	{
		final Object[] combined = new Object[args.length + 1];
		combined[0] = client == null ? tick : client.getTickCount();
		System.arraycopy(args, 0, combined, 1, args.length);
		return combined;
	}

	private void resetEncounter()
	{
		boss = Dt2Boss.NONE;
		bossNpc = null;
		bossCombatActive = false;
		incomingProjectiles.clear();
		seenUnknownProjectiles.clear();
		timedMarkers.clear();
		sceneMarkers = Collections.emptyList();
		lastCombatStyle = Dt2PrayerStyle.NONE;
		recommendedPrayer = Dt2PrayerStyle.NONE;
		recommendationSource = "Waiting";
		instruction = "Enter a DT2 boss arena";
		activePrayer = "None";
		incomingLabel = "None";
		incomingTicks = -1;
		lastAnimation = -1;
		warningUntilTick = -1;
		missingBossTicks = 0;
		lastPrayerInvokeTick = -1;
		lastInvokedPrayer = Dt2PrayerStyle.NONE;
		forcedPrayer = Dt2PrayerStyle.NONE;
		forcedPrayerSource = "";
		forcedPrayerUntilTick = -1;
	}

	Dt2Boss getBoss()
	{
		return boss;
	}

	Dt2PrayerStyle getRecommendedPrayer()
	{
		return recommendedPrayer;
	}

	String getRecommendationSource()
	{
		return recommendationSource;
	}

	String getInstruction()
	{
		return instruction;
	}

	String getActivePrayer()
	{
		return activePrayer;
	}

	String getIncomingLabel()
	{
		return incomingLabel;
	}

	int getIncomingTicks()
	{
		return incomingTicks;
	}

	int getLastAnimation()
	{
		return lastAnimation;
	}

	List<Dt2SceneMarker> getSceneMarkers()
	{
		return sceneMarkers;
	}

	boolean isEncounterActive()
	{
		return boss != Dt2Boss.NONE && isBossEnabled(boss);
	}

	private static final class IncomingAttack
	{
		private final Dt2PrayerStyle style;
		private final String source;

		private IncomingAttack(Dt2PrayerStyle style, String source)
		{
			this.style = style;
			this.source = source;
		}
	}

	private static final class TimedMarker
	{
		private final Dt2SceneMarker marker;
		private final int expiresAtTick;

		private TimedMarker(Dt2SceneMarker marker, int expiresAtTick)
		{
			this.marker = marker;
			this.expiresAtTick = expiresAtTick;
		}
	}
}
