package net.runelite.client.plugins.microbot.toahelper;

import com.google.inject.Provides;
import java.awt.Color;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.Animation;
import net.runelite.api.Client;
import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GraphicsObject;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Renderable;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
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
	name = PluginConstants.DEFAULT_PREFIX + "TOA Boss Helper",
	description = "Near Reality Tombs of Amascut helper for Akkha, Ba-Ba, Kephri, Zebak, and Wardens; no puzzles",
	tags = {"toa", "tombs of amascut", "akkha", "baba", "kephri", "zebak", "wardens", "prayer", "near reality"},
	authors = {"elite", "Codex"},
	version = ToaHelperPlugin.version,
	minClientVersion = "2.6.14",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
public class ToaHelperPlugin extends Plugin
{
	public static final String version = "1.0.5";

	private static final Logger log = LoggerFactory.getLogger(ToaHelperPlugin.class);
	private static final int CYCLES_PER_TICK = 30;
	private static final int AKKHA_GLOW_ANIMATION = 9759;
	private static final int AKKHA_GLOW_BURN = 45868;
	private static final int AKKHA_GLOW_LIGHTNING = 45869;
	private static final int AKKHA_GLOW_FREEZE = 45870;
	private static final int AKKHA_GLOW_DARKNESS = 45871;
	private static final int WARDEN_SAFE_LINE_LENGTH = 9;
	private static final int WARDEN_SAFE_LINE_Y_OFFSET = 7 * 128;
	private static final Color DANGER = new Color(255, 45, 45);
	private static final Color SAFE = new Color(30, 255, 100);
	private static final Color TARGET = new Color(60, 210, 255);
	private static final Color WARNING = new Color(255, 180, 40);
	private static final Color ORB = new Color(220, 70, 255);

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private ToaHelperConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private ToaHelperOverlay overlay;
	@Inject
	private ToaSceneOverlay sceneOverlay;

	private final Map<Projectile, IncomingProjectile> incomingProjectiles = new IdentityHashMap<>();
	private final Set<Projectile> seenProjectiles = Collections.newSetFromMap(new IdentityHashMap<>());
	private final Map<NPC, LocalPoint> orbLastLocations = new IdentityHashMap<>();
	private final List<TimedMarker> timedMarkers = new ArrayList<>();
	private final List<AkkhaMemoryStep> akkhaMemorySteps = new ArrayList<>();

	private volatile ToaBossRoom room = ToaBossRoom.NONE;
	private volatile ToaPrayerStyle recommendedPrayer = ToaPrayerStyle.NONE;
	private volatile String recommendationSource = "Waiting";
	private volatile String phase = "Inactive";
	private volatile String instruction = "Enter a TOA boss room";
	private volatile String activePrayer = "None";
	private volatile String incomingLabel = "None";
	private volatile int incomingTicks = -1;
	private volatile int lastAnimation = -1;
	private volatile List<ToaSceneMarker> sceneMarkers = Collections.emptyList();

	private ToaPrayerStyle lastProjectilePrayer = ToaPrayerStyle.NONE;
	private ToaSceneMarker wardenSafeLine;
	private WardenSafeSide nextWardenSafeSide = WardenSafeSide.RIGHT;
	private boolean running;
	private int tick;
	private int warningUntilTick = -1;
	private int lastAkkhaMemoryTick = -1;
	private int wardenArenaCenterX = Integer.MIN_VALUE;
	private int wardenArenaCenterY = Integer.MIN_VALUE;
	private int wardenArenaWorldView = -1;

	@Provides
	ToaHelperConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ToaHelperConfig.class);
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
				refreshRoom();
				refreshEncounterState();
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
	public void onNpcSpawned(NpcSpawned event)
	{
		final NPC npc = event.getNpc();
		final ToaBossRoom detected = ToaBossRoom.fromNpc(npc.getId(), npc.getName());
		if (detected != ToaBossRoom.NONE)
		{
			trace("NPC_SPAWN room={} id={} index={} name={} animation={} local={} worldView={}", detected,
				npc.getId(), npc.getIndex(), npc.getName(), npc.getAnimation(), npc.getLocalLocation(),
				npc.getWorldView() == null ? null : npc.getWorldView().getId());
			refreshRoom();
		}
	}

	@Subscribe
	public void onNpcChanged(NpcChanged event)
	{
		final NPC npc = event.getNpc();
		if (ToaBossRoom.fromNpc(npc.getId(), npc.getName()) != ToaBossRoom.NONE)
		{
			trace("NPC_CHANGED id={} name={} animation={}", npc.getId(), npc.getName(), npc.getAnimation());
			refreshRoom();
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		final NPC npc = event.getNpc();
		if (ToaBossRoom.fromNpc(npc.getId(), npc.getName()) != ToaBossRoom.NONE || npc.getId() == 11804)
		{
			trace("NPC_DESPAWN id={} name={}", npc.getId(), npc.getName());
			orbLastLocations.remove(npc);
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		if (room == ToaBossRoom.NONE || !isRoomEnabled(room))
		{
			return;
		}

		final Projectile projectile = event.getProjectile();
		if (projectile == null || !seenProjectiles.add(projectile))
		{
			return;
		}

		if (!isProjectileForPlayer(projectile, event.getPosition()))
		{
			return;
		}

		final int id = projectile.getId();
		if (room == ToaBossRoom.KEPHRI && (id == 2164 || id == 2165))
		{
			showWarning("DUNG TARGET: move away from teammates and preserve arena space", 5);
		}
		else if (room == ToaBossRoom.BABA && (id == 2244 || id == 2245))
		{
			showWarning("ROCK THROW: stand beside highlighted rubble or sarcophagus", 5);
		}

		final ToaPrayerStyle style = prayerForProjectile(id);
		if (style == ToaPrayerStyle.NONE)
		{
			if (config.diagnosticLogging())
			{
				trace("PROJECTILE_OTHER room={} id={} remaining={} source={} target={} destination={}", room, id,
					projectile.getRemainingCycles(), actorName(projectile.getSourceActor()),
					actorName(projectile.getTargetActor()), event.getPosition());
			}
			return;
		}

		final String source = projectileSource(projectile, id);
		incomingProjectiles.put(projectile, new IncomingProjectile(style, source));
		if (room == ToaBossRoom.ZEBAK || room == ToaBossRoom.WARDENS)
		{
			lastProjectilePrayer = style;
		}
		trace("PROJECTILE room={} id={} style={} remaining={} source={} target={} destination={}", room, id,
			style, projectile.getRemainingCycles(), actorName(projectile.getSourceActor()),
			actorName(projectile.getTargetActor()), event.getPosition());
		setRecommendation(style, source);
		ensureRecommendedPrayer();
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (!(event.getActor() instanceof NPC))
		{
			return;
		}

		final NPC npc = (NPC) event.getActor();
		final ToaBossRoom actorRoom = ToaBossRoom.fromNpc(npc.getId(), npc.getName());
		if (actorRoom == ToaBossRoom.NONE || (room != ToaBossRoom.NONE && actorRoom != room))
		{
			return;
		}

		if (room == ToaBossRoom.NONE)
		{
			setRoom(actorRoom);
		}
		if (!isRoomEnabled(room))
		{
			return;
		}
		lastAnimation = npc.getAnimation();
		trace("ANIMATION room={} id={} name={} animation={} pose={} interacting={}", room, npc.getId(), npc.getName(),
			lastAnimation, npc.getPoseAnimation(), actorName(npc.getInteracting()));
		if (room == ToaBossRoom.WARDENS && isWarden(npc) && isWardenSlamAnimation(lastAnimation))
		{
			refreshWardenArena(npc);
			advanceWardenSlamPrediction(lastAnimation);
		}
		handleAnimation(room, lastAnimation);
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		final Player player = client.getLocalPlayer();
		if (room == ToaBossRoom.KEPHRI && config.kephri()
			&& player != null && event.getActor() == player && player.getGraphic() == 2146)
		{
			showWarning("DUNG TARGET: move away from teammates and do not box in the arena", 6);
			trace("PLAYER_GRAPHIC room={} graphic={}", room, player.getGraphic());
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		if (room != ToaBossRoom.AKKHA || !config.akkha())
		{
			return;
		}

		final GameObject gameObject = event.getGameObject();
		if (gameObject == null || !isAkkhaGlowObject(gameObject.getId()))
		{
			return;
		}

		final Renderable renderable = gameObject.getRenderable();
		if (!(renderable instanceof DynamicObject))
		{
			return;
		}
		final Animation animation = ((DynamicObject) renderable).getAnimation();
		if (animation == null || animation.getId() != AKKHA_GLOW_ANIMATION)
		{
			return;
		}

		recordAkkhaMemoryGlow(gameObject.getId(), gameObject.getLocalLocation());
	}

	@Subscribe
	public void onGraphicsObjectCreated(GraphicsObjectCreated event)
	{
		if (room == ToaBossRoom.NONE || !isRoomEnabled(room))
		{
			return;
		}

		final GraphicsObject graphicsObject = event.getGraphicsObject();
		if (graphicsObject == null || graphicsObject.getLocation() == null)
		{
			return;
		}

		final int id = graphicsObject.getId();
		if (room == ToaBossRoom.AKKHA && isAkkhaMemoryImpactGraphic(id))
		{
			// These are impact-time graphics. The numbered guide is deliberately driven by the earlier floor glows.
			return;
		}

		final TimedMarker marker = markerForGraphic(room, id, graphicsObject.getLocation());
		if (marker != null)
		{
			timedMarkers.add(marker);
			trace("GRAPHIC room={} id={} local={} worldView={}", room, id, graphicsObject.getLocation(),
				graphicsObject.getWorldView() == null ? null : graphicsObject.getWorldView().getId());
		}
		else if (config.diagnosticLogging() && isInterestingGraphic(id))
		{
			trace("GRAPHIC_OTHER room={} id={} local={}", room, id, graphicsObject.getLocation());
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (!running || client.getGameState() != GameState.LOGGED_IN || client.getLocalPlayer() == null)
		{
			return;
		}

		tick = client.getTickCount();
		refreshRoom();
		finalizePendingGuidance();
		if (room == ToaBossRoom.NONE || !isRoomEnabled(room))
		{
			sceneMarkers = Collections.emptyList();
			activePrayer = activeProtectionPrayer();
			return;
		}

		refreshEncounterState();
		refreshIncomingProjectile();
		ensureRecommendedPrayer();
		activePrayer = activeProtectionPrayer();
		publishSceneMarkers();
	}

	private void refreshRoom()
	{
		ToaBossRoom detected = ToaBossRoom.NONE;
		for (NPC npc : client.getNpcs())
		{
			final ToaBossRoom candidate = ToaBossRoom.fromNpc(npc.getId(), npc.getName());
			if (candidate == ToaBossRoom.WARDENS)
			{
				detected = candidate;
				break;
			}
			if (candidate != ToaBossRoom.NONE)
			{
				detected = candidate;
			}
		}

		if (detected == ToaBossRoom.NONE)
		{
			detected = ToaBossRoom.fromRegions(client.getMapRegions());
		}
		if (detected != room)
		{
			setRoom(detected);
		}
	}

	private void setRoom(ToaBossRoom nextRoom)
	{
		final ToaBossRoom previous = room;
		room = nextRoom;
		incomingProjectiles.clear();
		seenProjectiles.clear();
		orbLastLocations.clear();
		timedMarkers.clear();
		resetPositiveGuidance();
		lastProjectilePrayer = ToaPrayerStyle.NONE;
		recommendedPrayer = ToaPrayerStyle.NONE;
		recommendationSource = "Waiting";
		incomingLabel = "None";
		incomingTicks = -1;
		lastAnimation = -1;
		warningUntilTick = -1;
		phase = nextRoom == ToaBossRoom.NONE ? "Inactive" : "Entering";
		instruction = nextRoom == ToaBossRoom.NONE ? "Enter a TOA boss room" : "Scanning " + nextRoom.getDisplayName();
		sceneMarkers = Collections.emptyList();
		trace("ROOM from={} to={} regions={}", previous, nextRoom, java.util.Arrays.toString(client.getMapRegions()));
	}

	private void refreshEncounterState()
	{
		final List<NPC> npcs = client.getNpcs();
		switch (room)
		{
			case AKKHA:
				refreshAkkha(npcs);
				break;
			case BABA:
				phase = containsNpc(npcs, 11782, 11783) ? "Rolling boulders" : "Fight";
				setRecommendation(ToaPrayerStyle.MELEE, "Ba-Ba melee");
				setBaselineInstruction(phase.equals("Rolling boulders")
					? "Attack the highlighted cracked boulder and keep moving"
					: "Protect Melee; watch rock shadows, shockwaves, and the center gap");
				break;
			case KEPHRI:
				if (containsNpc(npcs, 11723))
				{
					phase = "Shield intermission";
					setBaselineInstruction("Prioritize healing swarms, then the combat scarabs");
				}
				else if (containsNpc(npcs, 11721))
				{
					phase = "Enrage";
					setBaselineInstruction("Keep moving from fireball shadows and preserve escape lanes");
				}
				else
				{
					phase = containsNpc(npcs, 11719) ? "Shielded" : "Fight";
					setBaselineInstruction("Protect Magic; avoid fireball shadows and manage dung walls");
				}
				setRecommendation(ToaPrayerStyle.MAGIC, "Kephri fireballs");
				break;
			case ZEBAK:
				phase = containsNpc(npcs, 11732) ? "Enrage" : "Fight";
				if (containsNpc(npcs, 11738, 11739))
				{
					setBaselineInstruction("TIDAL WAVES: move through a highlighted gap");
				}
				else if (containsNpc(npcs, 11737))
				{
					setBaselineInstruction("GREAT ROAR: stand behind a highlighted rock");
				}
				else
				{
					setBaselineInstruction(phase.equals("Enrage")
						? "Pray on projectile; attack speed is faster below 25%"
						: "Pray on projectile impact; stay clear of acid and blood clouds");
				}
				setRecommendation(lastProjectilePrayer, lastProjectilePrayer == ToaPrayerStyle.NONE
					? "Waiting for Zebak projectile" : "Last Zebak projectile");
				break;
			case WARDENS:
				refreshWardens(npcs);
				setRecommendation(lastProjectilePrayer, lastProjectilePrayer == ToaPrayerStyle.NONE
					? "Waiting for Warden attack" : "Last Warden attack");
				break;
			default:
				break;
		}
	}

	private void refreshAkkha(List<NPC> npcs)
	{
		NPC styledAkkha = null;
		boolean enrage = false;
		for (NPC npc : npcs)
		{
			if (npc.getId() >= 11790 && npc.getId() <= 11792)
			{
				styledAkkha = npc;
			}
			else if (npc.getId() >= 11793 && npc.getId() <= 11795)
			{
				enrage = true;
			}
		}

		if (enrage)
		{
			phase = "Enrage";
			setBaselineInstruction("Move one tile each tick and avoid highlighted unstable-orb paths");
			setRecommendation(config.akkhaEnrageMagic() ? ToaPrayerStyle.MAGIC : ToaPrayerStyle.NONE,
				"Akkha unstable orbs");
			return;
		}

		final ToaPrayerStyle style = styledAkkha == null ? ToaPrayerStyle.NONE
			: ToaPrayerStyle.forAkkhaNpc(styledAkkha.getId());
		phase = style == ToaPrayerStyle.NONE ? "Shadows / transition" : style.getDisplayName().replace("Protect ", "");
		setBaselineInstruction("Match Akkha's style; watch detonate, memory blast, and trailing orbs");
		setRecommendation(style, style == ToaPrayerStyle.NONE ? "Akkha transition" : "Akkha combat style");
	}

	private void refreshWardens(List<NPC> npcs)
	{
		for (NPC npc : npcs)
		{
			if (npc.getId() == 11761 || npc.getId() == 11762)
			{
				refreshWardenArena(npc);
				break;
			}
		}

		if (containsNpcRange(npcs, 11759, 11764))
		{
			phase = containsNpc(npcs, 11763, 11764) ? "P3 charging" : "P3/P4";
			setBaselineInstruction(phase.equals("P3 charging")
				? "Kill red skulls; the green line shows where slamming resumes"
				: "Move toward the green line before the next floor slam");
		}
		else if (containsNpcRange(npcs, 11753, 11758))
		{
			phase = "P2";
			setBaselineInstruction("Pray the incoming Warden projectile; attack only while its core is exposed");
		}
		else
		{
			phase = "P1";
			setBaselineInstruction("Charge the chosen Warden while avoiding obelisk bombs and windmill beams");
		}
	}

	private void refreshWardenArena(NPC warden)
	{
		final LocalPoint location = warden.getLocalLocation();
		if (location == null)
		{
			return;
		}

		final int centerX = location.getX();
		final int centerY = location.getY() + WARDEN_SAFE_LINE_Y_OFFSET;
		final int worldView = location.getWorldView();
		if (centerX == wardenArenaCenterX && centerY == wardenArenaCenterY
			&& worldView == wardenArenaWorldView && wardenSafeLine != null)
		{
			return;
		}

		wardenArenaCenterX = centerX;
		wardenArenaCenterY = centerY;
		wardenArenaWorldView = worldView;
		updateWardenSafeLine("arena detected");
	}

	private void advanceWardenSlamPrediction(int currentAnimation)
	{
		final WardenSafeSide currentSafeSide = WardenSafeSide.fromAnimation(currentAnimation);
		if (currentSafeSide == null)
		{
			return;
		}

		// Slam animations arrive with the current floor hit. Advance the known
		// right -> left -> middle pattern so the line guides the following hit.
		nextWardenSafeSide = currentSafeSide.next();
		updateWardenSafeLine("after animation " + currentAnimation);
		showWarning("NEXT SLAM: move toward the green line", 6);
	}

	private void updateWardenSafeLine(String reason)
	{
		if (wardenArenaCenterX == Integer.MIN_VALUE || wardenArenaCenterY == Integer.MIN_VALUE)
		{
			return;
		}

		final int safeX;
		switch (nextWardenSafeSide)
		{
			case RIGHT:
				// With the player facing the Warden, screen-right is local -X.
				safeX = wardenArenaCenterX - 128;
				break;
			case LEFT:
				safeX = wardenArenaCenterX + 128;
				break;
			case MIDDLE:
				safeX = wardenArenaCenterX;
				break;
			default:
				return;
		}

		final LocalPoint lineCenter = new LocalPoint(safeX, wardenArenaCenterY, wardenArenaWorldView);
		wardenSafeLine = new ToaSceneMarker(lineCenter, "NEXT", SAFE, 1, WARDEN_SAFE_LINE_LENGTH);
		trace("WARDEN_NEXT_SLAM safeSide={} safeLine={} height={} reason={}", nextWardenSafeSide,
			lineCenter, WARDEN_SAFE_LINE_LENGTH, reason);
	}

	private void refreshIncomingProjectile()
	{
		IncomingProjectile nearest = null;
		int nearestTicks = Integer.MAX_VALUE;
		for (Iterator<Map.Entry<Projectile, IncomingProjectile>> iterator = incomingProjectiles.entrySet().iterator(); iterator.hasNext(); )
		{
			final Map.Entry<Projectile, IncomingProjectile> entry = iterator.next();
			final int remaining = entry.getKey().getRemainingCycles();
			if (remaining <= 0)
			{
				seenProjectiles.remove(entry.getKey());
				iterator.remove();
				continue;
			}
			final int ticksRemaining = Math.max(1, (remaining + CYCLES_PER_TICK - 1) / CYCLES_PER_TICK);
			if (ticksRemaining < nearestTicks)
			{
				nearestTicks = ticksRemaining;
				nearest = entry.getValue();
			}
		}

		if (nearest == null)
		{
			incomingLabel = "None";
			incomingTicks = -1;
			return;
		}
		incomingLabel = nearest.style.getDisplayName();
		incomingTicks = nearestTicks;
		setRecommendation(nearest.style, nearest.source);
	}

	private void handleAnimation(ToaBossRoom activeRoom, int animation)
	{
		switch (activeRoom)
		{
			case AKKHA:
				if (animation == 9770 || animation == 9771)
				{
					setRecommendation(ToaPrayerStyle.MELEE, "Akkha melee animation");
				}
				else if (animation == 9772 || animation == 9773)
				{
					setRecommendation(ToaPrayerStyle.RANGE, "Akkha ranged animation");
				}
				else if (animation == 9774 || animation == 9775)
				{
					setRecommendation(ToaPrayerStyle.MAGIC, "Akkha magic animation");
				}
				else if (animation >= 9776 && animation <= 9783)
				{
					showWarning("MEMORY BLAST: remember and move to the lit quadrant", 8);
				}
				else if (animation == 9788 || animation == 9789)
				{
					showWarning("DETONATE: spread away from teammates", 5);
				}
				break;
			case BABA:
				if (animation == 9748)
				{
					showWarning("MIND THE GAP: leave the center gap before Ba-Ba lands", 5);
				}
				else if (animation == 9749)
				{
					showWarning("ROCKFALL: stand beside highlighted cover", 6);
				}
				break;
			case KEPHRI:
				if (animation == 9578)
				{
					showWarning("EGGS: clear the incubation tiles before they hatch", 6);
				}
				break;
			case ZEBAK:
				if (animation == 9628 || animation == 9629)
				{
					showWarning("GREAT ROAR: get behind a highlighted rock", 8);
				}
				else if (animation == 9630 || animation == 9631)
				{
					showWarning("TIDAL WAVES: find a gap and move through it", 8);
				}
				else if (animation == 9632 || animation == 9633)
				{
					showWarning("SPECIAL: watch the arena for acid, blood, or wave setup", 6);
				}
				break;
			case WARDENS:
				if (animation == 9659)
				{
					setRecommendation(ToaPrayerStyle.MELEE, "Warden melee animation");
				}
				else if (animation == 9660)
				{
					setRecommendation(ToaPrayerStyle.RANGE, "Warden ranged animation");
				}
				else if (animation == 9661)
				{
					setRecommendation(ToaPrayerStyle.MAGIC, "Warden magic animation");
				}
				else if (animation == 9681 || animation == 9682)
				{
					showWarning("ENERGY SIPHON: kill the red skulls", 7);
				}
				break;
			default:
				break;
		}
		ensureRecommendedPrayer();
	}

	private void publishSceneMarkers()
	{
		final List<ToaSceneMarker> next = new ArrayList<>();
		if (room == ToaBossRoom.AKKHA)
		{
			addAkkhaMemoryMarkers(next);
		}
		else if (room == ToaBossRoom.WARDENS && wardenSafeLine != null)
		{
			next.add(wardenSafeLine);
		}

		final Set<NPC> currentOrbs = Collections.newSetFromMap(new IdentityHashMap<>());
		for (NPC npc : client.getNpcs())
		{
			final LocalPoint location = npc.getLocalLocation();
			if (location == null)
			{
				continue;
			}

			final int id = npc.getId();
			switch (room)
			{
				case AKKHA:
					if (id == 11797 || id == 11798)
					{
						next.add(new ToaSceneMarker(location, "SHADOW", TARGET, 1));
					}
					else if (id == 11804)
					{
						currentOrbs.add(npc);
						addOrbPath(next, npc, location);
					}
					break;
				case BABA:
					if (id == 11783)
					{
						next.add(new ToaSceneMarker(location, "CRACKED", TARGET, 1));
					}
					else if (id >= 11784 && id <= 11788)
					{
						next.add(new ToaSceneMarker(location, "COVER", SAFE, 1));
					}
					break;
				case KEPHRI:
					if (id == 11723)
					{
						next.add(new ToaSceneMarker(location, "SWARM", WARNING, 1));
					}
					else if (id >= 11724 && id <= 11727)
					{
						next.add(new ToaSceneMarker(location, scarabLabel(id), scarabColor(id), 1));
					}
					break;
				case ZEBAK:
					if (id == 11737)
					{
						next.add(new ToaSceneMarker(location, "ROCK", SAFE, 1));
					}
					else if (id == 11738 || id == 11739)
					{
						next.add(new ToaSceneMarker(location, "WAVE", DANGER, 1));
					}
					break;
				case WARDENS:
					if (id == 11772 || id == 11773)
					{
						next.add(new ToaSceneMarker(location, id == 11773 ? "RED SKULL" : "SKULL", TARGET, 1));
					}
					break;
				default:
					break;
			}
		}

		orbLastLocations.keySet().removeIf(orb -> !currentOrbs.contains(orb));
		for (Iterator<TimedMarker> iterator = timedMarkers.iterator(); iterator.hasNext(); )
		{
			final TimedMarker marker = iterator.next();
			if (marker.expiresAtTick < tick)
			{
				iterator.remove();
			}
			else
			{
				next.add(marker.marker);
			}
		}
		next.sort(Comparator.comparing(ToaSceneMarker::getLabel));
		sceneMarkers = Collections.unmodifiableList(next);
	}

	private void recordAkkhaMemoryGlow(int id, LocalPoint symbolLocation)
	{
		final int eventTick = client.getTickCount();
		if (lastAkkhaMemoryTick < 0 || eventTick - lastAkkhaMemoryTick > 8)
		{
			akkhaMemorySteps.clear();
		}

		final int dx;
		final int dy;
		switch (id)
		{
			case AKKHA_GLOW_DARKNESS:
				dx = -1;
				dy = -1;
				break;
			case AKKHA_GLOW_BURN:
				dx = 1;
				dy = -1;
				break;
			case AKKHA_GLOW_LIGHTNING:
				dx = -1;
				dy = 1;
				break;
			case AKKHA_GLOW_FREEZE:
				dx = 1;
				dy = 1;
				break;
			default:
				return;
		}

		final int order = akkhaMemorySteps.size() + 1;
		final LocalPoint standTile = symbolLocation.plus(dx * 128, dy * 128);
		akkhaMemorySteps.add(new AkkhaMemoryStep(order, standTile));
		lastAkkhaMemoryTick = eventTick;
		showWarning("MEMORY BLAST: follow the numbered green stand tiles", 20);
		trace("AKKHA_MEMORY_GLOW order={} element={} symbol={} standTile={}", order,
			akkhaElementName(id), symbolLocation, standTile);
	}

	private void finalizePendingGuidance()
	{
		if (lastAkkhaMemoryTick >= 0 && tick > lastAkkhaMemoryTick + 20)
		{
			akkhaMemorySteps.clear();
			lastAkkhaMemoryTick = -1;
		}
	}

	private void addAkkhaMemoryMarkers(List<ToaSceneMarker> markers)
	{
		if (lastAkkhaMemoryTick < 0 || tick > lastAkkhaMemoryTick + 20)
		{
			return;
		}

		final Map<LocalPoint, StringBuilder> labelsByTile = new LinkedHashMap<>();
		for (AkkhaMemoryStep step : akkhaMemorySteps)
		{
			final StringBuilder label = labelsByTile.computeIfAbsent(step.location, ignored -> new StringBuilder());
			if (label.length() > 0)
			{
				label.append(", ");
			}
			label.append(step.order);
		}

		for (Map.Entry<LocalPoint, StringBuilder> entry : labelsByTile.entrySet())
		{
			markers.add(new ToaSceneMarker(entry.getKey(), entry.getValue().toString(), SAFE, 1));
		}
	}

	private static String akkhaElementName(int id)
	{
		switch (id)
		{
			case AKKHA_GLOW_BURN:
				return "Burn";
			case AKKHA_GLOW_LIGHTNING:
				return "Lightning";
			case AKKHA_GLOW_FREEZE:
				return "Freeze";
			case AKKHA_GLOW_DARKNESS:
				return "Darkness";
			default:
				return "Unknown";
		}
	}

	private static boolean isAkkhaGlowObject(int id)
	{
		return id >= AKKHA_GLOW_BURN && id <= AKKHA_GLOW_DARKNESS;
	}

	private static boolean isAkkhaMemoryImpactGraphic(int id)
	{
		return id >= 2256 && id <= 2259;
	}

	private static boolean isWardenSlamAnimation(int animation)
	{
		return animation >= 9674 && animation <= 9679;
	}

	private static boolean isWarden(NPC npc)
	{
		return actorName(npc).toLowerCase().contains("warden");
	}

	private void addOrbPath(List<ToaSceneMarker> markers, NPC orb, LocalPoint current)
	{
		markers.add(new ToaSceneMarker(current, "ORB", ORB, 1));
		final LocalPoint previous = orbLastLocations.put(orb, current);
		if (previous == null || previous.getWorldView() != current.getWorldView())
		{
			return;
		}

		final int dx = Integer.signum(current.getX() - previous.getX()) * 128;
		final int dy = Integer.signum(current.getY() - previous.getY()) * 128;
		if (dx == 0 && dy == 0)
		{
			return;
		}
		markers.add(new ToaSceneMarker(current.plus(dx, dy), "ORB +1", ORB, 1));
		markers.add(new ToaSceneMarker(current.plus(dx * 2, dy * 2), "ORB +2", new Color(180, 50, 220), 1));
	}

	private TimedMarker markerForGraphic(ToaBossRoom activeRoom, int id, LocalPoint location)
	{
		if (activeRoom == ToaBossRoom.KEPHRI && (id == 2140 || id == 2145 || id == 2166))
		{
			return new TimedMarker(new ToaSceneMarker(location, id == 2140 ? "FIREBALL" : "DUNG", DANGER, 1), tick + 5);
		}
		if (activeRoom == ToaBossRoom.BABA && id >= 2250 && id <= 2252)
		{
			return new TimedMarker(new ToaSceneMarker(location, "ROCK", DANGER, 1), tick + 4);
		}
		if (activeRoom == ToaBossRoom.WARDENS && ((id >= 2197 && id <= 2203) || (id >= 2224 && id <= 2226)))
		{
			return new TimedMarker(new ToaSceneMarker(location, "DANGER", DANGER, 1), tick + 5);
		}
		return null;
	}

	private boolean isProjectileForPlayer(Projectile projectile, LocalPoint destination)
	{
		final Player player = client.getLocalPlayer();
		if (player == null)
		{
			return false;
		}
		final Actor target = projectile.getTargetActor();
		if (target != null)
		{
			return target == player;
		}
		final LocalPoint playerLocation = player.getLocalLocation();
		return destination != null && playerLocation != null
			&& destination.getWorldView() == playerLocation.getWorldView()
			&& destination.distanceTo(playerLocation) <= 2 * 128;
	}

	static ToaPrayerStyle prayerForProjectile(int projectileId)
	{
		switch (projectileId)
		{
			case 2152:
			case 2154:
			case 2178:
			case 2179:
			case 2182:
			case 2185:
			case 2187:
			case 2188:
			case 2189:
			case 2190:
			case 2206:
			case 2241:
			case 2242:
			case 2243:
			case 2255:
				return ToaPrayerStyle.RANGE;
			case 2176:
			case 2177:
			case 2181:
			case 2186:
			case 2208:
			case 2247:
			case 2248:
			case 2253:
				return ToaPrayerStyle.MAGIC;
			case 2175:
			case 2180:
			case 2204:
				return ToaPrayerStyle.MELEE;
			default:
				return ToaPrayerStyle.NONE;
		}
	}

	private void showWarning(String message, int durationTicks)
	{
		instruction = message;
		warningUntilTick = Math.max(warningUntilTick, tick + durationTicks);
		trace("WARNING message={} until={}", message, warningUntilTick);
	}

	private void setBaselineInstruction(String message)
	{
		if (tick > warningUntilTick)
		{
			instruction = message;
		}
	}

	private void setRecommendation(ToaPrayerStyle style, String source)
	{
		recommendedPrayer = style;
		recommendationSource = source;
	}

	private void ensureRecommendedPrayer()
	{
		if (!config.autoPrayer() || recommendedPrayer == ToaPrayerStyle.NONE
			|| client.getBoostedSkillLevel(Skill.PRAYER) <= 0
			|| client.isPrayerActive(recommendedPrayer.getPrayer()))
		{
			return;
		}

		final Rs2PrayerEnum prayer = recommendedPrayer.getMicrobotPrayer();
		trace("PRAYER action={} source={} activeBefore={}", prayer, recommendationSource, activeProtectionPrayer());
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

	private String activeProtectionPrayer()
	{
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

	private boolean isRoomEnabled(ToaBossRoom bossRoom)
	{
		switch (bossRoom)
		{
			case AKKHA:
				return config.akkha();
			case BABA:
				return config.baba();
			case KEPHRI:
				return config.kephri();
			case ZEBAK:
				return config.zebak();
			case WARDENS:
				return config.wardens();
			default:
				return false;
		}
	}

	private static boolean containsNpc(List<NPC> npcs, int... ids)
	{
		for (NPC npc : npcs)
		{
			for (int id : ids)
			{
				if (npc.getId() == id)
				{
					return true;
				}
			}
		}
		return false;
	}

	private static boolean containsNpcRange(List<NPC> npcs, int minId, int maxId)
	{
		for (NPC npc : npcs)
		{
			if (npc.getId() >= minId && npc.getId() <= maxId)
			{
				return true;
			}
		}
		return false;
	}

	private static String projectileSource(Projectile projectile, int id)
	{
		final Actor source = projectile.getSourceActor();
		return source == null ? "Projectile " + id : actorName(source) + " projectile";
	}

	private static String actorName(Actor actor)
	{
		return actor == null || actor.getName() == null ? "none" : actor.getName().replaceAll("<[^>]*>", "");
	}

	private static String scarabLabel(int id)
	{
		switch (id)
		{
			case 11724:
				return "MELEE";
			case 11725:
				return "RANGE";
			case 11726:
				return "MAGE";
			default:
				return "AGILE";
		}
	}

	private static Color scarabColor(int id)
	{
		if (id == 11724)
		{
			return ToaPrayerStyle.MELEE.getColor();
		}
		if (id == 11725)
		{
			return ToaPrayerStyle.RANGE.getColor();
		}
		if (id == 11726)
		{
			return ToaPrayerStyle.MAGIC.getColor();
		}
		return WARNING;
	}

	private static boolean isInterestingGraphic(int id)
	{
		return id >= 2140 && id <= 2260;
	}

	private void resetPositiveGuidance()
	{
		akkhaMemorySteps.clear();
		wardenSafeLine = null;
		nextWardenSafeSide = WardenSafeSide.RIGHT;
		lastAkkhaMemoryTick = -1;
		wardenArenaCenterX = Integer.MIN_VALUE;
		wardenArenaCenterY = Integer.MIN_VALUE;
		wardenArenaWorldView = -1;
	}

	private void resetEncounter()
	{
		room = ToaBossRoom.NONE;
		recommendedPrayer = ToaPrayerStyle.NONE;
		recommendationSource = "Waiting";
		phase = "Inactive";
		instruction = "Enter a TOA boss room";
		activePrayer = "None";
		incomingLabel = "None";
		incomingTicks = -1;
		lastAnimation = -1;
		lastProjectilePrayer = ToaPrayerStyle.NONE;
		warningUntilTick = -1;
		incomingProjectiles.clear();
		seenProjectiles.clear();
		orbLastLocations.clear();
		timedMarkers.clear();
		resetPositiveGuidance();
		sceneMarkers = Collections.emptyList();
	}

	private void trace(String format, Object... args)
	{
		if (config != null && config.diagnosticLogging())
		{
			final Object[] values = new Object[args.length + 1];
			values[0] = client == null ? -1 : client.getTickCount();
			System.arraycopy(args, 0, values, 1, args.length);
			log.info("[ToaBossHelperTrace] tick={} " + format, values);
		}
	}

	ToaBossRoom getRoom()
	{
		return room;
	}

	ToaPrayerStyle getRecommendedPrayer()
	{
		return recommendedPrayer;
	}

	String getRecommendationSource()
	{
		return recommendationSource;
	}

	String getPhase()
	{
		return phase;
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

	List<ToaSceneMarker> getSceneMarkers()
	{
		return sceneMarkers;
	}

	boolean shouldShowPanel()
	{
		return room != ToaBossRoom.NONE && isRoomEnabled(room);
	}

	private enum WardenSafeSide
	{
		RIGHT,
		LEFT,
		MIDDLE;

		private static WardenSafeSide fromAnimation(int animation)
		{
			// These are the safe sides as seen by a player facing the Warden.
			if (animation == 9674 || animation == 9675)
			{
				return RIGHT;
			}
			if (animation == 9676 || animation == 9677)
			{
				return LEFT;
			}
			if (animation == 9678 || animation == 9679)
			{
				return MIDDLE;
			}
			return null;
		}

		private WardenSafeSide next()
		{
			switch (this)
			{
				case RIGHT:
					return LEFT;
				case LEFT:
					return MIDDLE;
				case MIDDLE:
				default:
					return RIGHT;
			}
		}
	}

	private static final class IncomingProjectile
	{
		private final ToaPrayerStyle style;
		private final String source;

		private IncomingProjectile(ToaPrayerStyle style, String source)
		{
			this.style = style;
			this.source = source;
		}
	}

	private static final class TimedMarker
	{
		private final ToaSceneMarker marker;
		private final int expiresAtTick;

		private TimedMarker(ToaSceneMarker marker, int expiresAtTick)
		{
			this.marker = marker;
			this.expiresAtTick = expiresAtTick;
		}
	}

	private static final class AkkhaMemoryStep
	{
		private final int order;
		private final LocalPoint location;

		private AkkhaMemoryStep(int order, LocalPoint location)
		{
			this.order = order;
			this.location = location;
		}
	}

}
