package net.runelite.client.plugins.microbot.solheredit;

import com.google.inject.Provides;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GraphicChanged;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.OverheadTextChanged;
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
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@PluginDescriptor(
	name = PluginConstants.DEFAULT_PREFIX + "Sol Heredit Helper",
	description = "Safe-tile, grapple, Solarflare, and triple-parry assistance for Sol Heredit",
	tags = {"sol", "heredit", "colosseum", "boss", "helper", "near reality"},
	authors = {"elite", "Codex"},
	version = SolHereditPlugin.version,
	minClientVersion = "2.0.1",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
public class SolHereditPlugin extends Plugin
{
	public static final String version = "1.0.6";

	static final int SOL_ID = 12821;
	static final int SOLARFLARE_ID = 12826;
	static final int SPEAR_ANIMATION = 10883;
	static final int GRAPPLE_ANIMATION = 10884;
	static final int SHIELD_ANIMATION = 10885;
	static final int TRIPLE_LONG_ANIMATION = 10886;
	static final int TRIPLE_SHORT_ANIMATION = 10887;
	static final int DEATH_ANIMATION = 10888;

	private static final int ACTIVE_ATTACK_DISPLAY_TICKS = 3;
	// Near Reality commits each parry on the server tick after these client
	// events. Send the prayer action here so it reaches the server before the
	// damage is committed and displayed one client tick later.
	private static final int[] SHORT_TRIPLE_PRAYER_TICKS = {1, 4, 7};
	private static final int[] LONG_TRIPLE_PRAYER_TICKS = {1, 4, 8};
	private static final Logger log = LoggerFactory.getLogger(SolHereditPlugin.class);

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private SolHereditConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private SolHereditSceneOverlay sceneOverlay;
	@Inject
	private SolHereditOverlay panelOverlay;

	private NPC sol;
	private SolAttack currentAttack = SolAttack.UNKNOWN;
	private SolAttack lastRegularAttack = SolAttack.UNKNOWN;
	private boolean firstSpear = true;
	private boolean firstShield = true;
	private int attackStartTick = -1;
	private int tripleStartTick = -1;
	private boolean tripleLong;
	private final boolean[] parryActionsSent = new boolean[3];
	private int prayerCleanupTick = -1;
	private int lastAnimation = -1;
	private String grappleInstruction = "";
	private volatile boolean running;

	@Provides
	SolHereditConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(SolHereditConfig.class);
	}

	@Override
	protected void startUp()
	{
		running = true;
		resetEncounter();
		overlayManager.add(sceneOverlay);
		overlayManager.add(panelOverlay);
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				findExistingSol();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		running = false;
		overlayManager.remove(sceneOverlay);
		overlayManager.remove(panelOverlay);
		resetEncounter();
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		if (isSol(event.getNpc()))
		{
			bindSol(event.getNpc());
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		if (event.getNpc() == sol)
		{
			trace("DESPAWN id={} local={}", sol.getId(), sol.getLocalLocation());
			resetEncounter();
		}
	}

	@Subscribe
	public void onAnimationChanged(AnimationChanged event)
	{
		if (!(event.getActor() instanceof NPC))
		{
			return;
		}

		final NPC npc = (NPC) event.getActor();
		if (!isSol(npc))
		{
			return;
		}

		if (sol != npc)
		{
			bindSol(npc);
		}

		lastAnimation = npc.getAnimation();
		trace("ANIMATION animation={} pose={} hp={}/{} local={} playerLocal={} melee={}",
			lastAnimation, npc.getPoseAnimation(), npc.getHealthRatio(), npc.getHealthScale(), npc.getLocalLocation(),
			client.getLocalPlayer() == null ? null : client.getLocalPlayer().getLocalLocation(),
			client.isPrayerActive(Prayer.PROTECT_FROM_MELEE));

		switch (lastAnimation)
		{
			case SPEAR_ANIMATION:
				setRegularAttack(firstSpear ? SolAttack.SPEAR_ONE : SolAttack.SPEAR_TWO);
				firstSpear = !firstSpear;
				firstShield = true;
				break;
			case SHIELD_ANIMATION:
				setRegularAttack(firstShield ? SolAttack.SHIELD_ONE : SolAttack.SHIELD_TWO);
				firstShield = !firstShield;
				firstSpear = true;
				break;
			case TRIPLE_SHORT_ANIMATION:
				startTriple(false);
				break;
			case TRIPLE_LONG_ANIMATION:
				startTriple(true);
				break;
			case GRAPPLE_ANIMATION:
				currentAttack = SolAttack.GRAPPLE;
				attackStartTick = client.getTickCount();
				lastRegularAttack = SolAttack.UNKNOWN;
				firstSpear = true;
				firstShield = true;
				break;
			case DEATH_ANIMATION:
				currentAttack = SolAttack.DEATH;
				tripleStartTick = -1;
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		if (sol == null && client.getGameState() == GameState.LOGGED_IN)
		{
			findExistingSol();
		}

		if (sol == null || tripleStartTick < 0 || !config.autoTriplePrayer())
		{
			return;
		}

		final int now = client.getTickCount();
		final int elapsed = now - tripleStartTick;
		final int[] prayerTicks = tripleLong ? LONG_TRIPLE_PRAYER_TICKS : SHORT_TRIPLE_PRAYER_TICKS;

		if (prayerCleanupTick >= 0 && now >= prayerCleanupTick)
		{
			if (client.isPrayerActive(Prayer.PROTECT_FROM_MELEE))
			{
				setProtectionPrayer(Rs2PrayerEnum.PROTECT_MELEE, false, "post-parry cleanup");
			}
			prayerCleanupTick = -1;
		}

		for (int i = 0; i < prayerTicks.length; i++)
		{
			final int targetTick = prayerTicks[i] + config.prayerTimingAdjustment();
			if (!parryActionsSent[i] && elapsed >= targetTick)
			{
				parryActionsSent[i] = true;
				setProtectionPrayer(Rs2PrayerEnum.PROTECT_MELEE, true, "triple parry " + (i + 1));
				prayerCleanupTick = now + 1;
			}
		}

		trace("TRIPLE_TICK elapsed={} melee={} cleanup={} sent={}", elapsed,
			client.isPrayerActive(Prayer.PROTECT_FROM_MELEE), prayerCleanupTick, Arrays.toString(parryActionsSent));

		if (elapsed > prayerTicks[prayerTicks.length - 1] + 3 + config.prayerTimingAdjustment())
		{
			tripleStartTick = -1;
			prayerCleanupTick = -1;
		}
	}

	@Subscribe
	public void onOverheadTextChanged(OverheadTextChanged event)
	{
		if (event.getActor() != sol)
		{
			return;
		}

		final String text = Text.removeTags(event.getOverheadText()).toUpperCase();
		trace("OVERHEAD text={}", text);
		if (text.contains("BODY"))
		{
			grappleInstruction = "UNEQUIP BODY";
		}
		else if (text.contains("BACK"))
		{
			grappleInstruction = "UNEQUIP CAPE";
		}
		else if (text.contains("HANDS"))
		{
			grappleInstruction = "UNEQUIP GLOVES";
		}
		else if (text.contains("LEGS"))
		{
			grappleInstruction = "UNEQUIP LEGS";
		}
		else if (text.contains("FEET"))
		{
			grappleInstruction = "UNEQUIP BOOTS";
		}
	}

	@Subscribe
	public void onGraphicChanged(GraphicChanged event)
	{
		if (event.getActor() == sol || event.getActor() == client.getLocalPlayer())
		{
			trace("GRAPHIC actor={} graphic={}", event.getActor() == sol ? "sol" : "player", event.getActor().getGraphic());
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		if (sol == null || !config.diagnosticLogging())
		{
			return;
		}

		final Projectile projectile = event.getProjectile();
		final Actor source = projectile.getSourceActor();
		final Actor target = projectile.getTargetActor();
		if (source == sol || target == client.getLocalPlayer())
		{
			trace("PROJECTILE id={} remaining={} source={} target={} destination={}", projectile.getId(),
				projectile.getRemainingCycles(), source == sol ? "sol" : source, target == client.getLocalPlayer() ? "player" : target,
				event.getPosition());
		}
	}

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied event)
	{
		if (sol != null && (event.getActor() == sol || event.getActor() == client.getLocalPlayer()))
		{
			final Object hitsplat = event.getHitsplat();
			trace("HITSPLAT actor={} amount={} type={} melee={}", event.getActor() == sol ? "sol" : "player",
				readHitsplatInt(hitsplat, "getAmount"), readHitsplatInt(hitsplat, "getHitsplatType"),
				client.isPrayerActive(Prayer.PROTECT_FROM_MELEE));
		}
	}

	/**
	 * Near Reality exposes {@code Hitsplat} as a class while upstream RuneLite
	 * exposes it as an interface. Calling either accessor directly emits an
	 * {@code invokeinterface} instruction and crashes on the Near Reality class.
	 */
	static int readHitsplatInt(Object hitsplat, String accessor)
	{
		if (hitsplat == null)
		{
			return -1;
		}

		try
		{
			final Object value = hitsplat.getClass().getMethod(accessor).invoke(hitsplat);
			return value instanceof Number ? ((Number) value).intValue() : -1;
		}
		catch (ReflectiveOperationException | LinkageError e)
		{
			log.debug("Unable to read hitsplat accessor {}", accessor, e);
			return -1;
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			resetEncounter();
		}
	}

	private void setRegularAttack(SolAttack attack)
	{
		currentAttack = attack;
		lastRegularAttack = attack;
		attackStartTick = client.getTickCount();
		grappleInstruction = "";
		tripleStartTick = -1;
		trace("GUIDANCE attack={} solArea={} localTiles={}", attack,
			sol == null ? null : sol.getWorldArea(), getGuidanceTiles());
	}

	private void startTriple(boolean longTriple)
	{
		currentAttack = longTriple ? SolAttack.TRIPLE_LONG : SolAttack.TRIPLE_SHORT;
		attackStartTick = client.getTickCount();
		tripleStartTick = client.getTickCount();
		tripleLong = longTriple;
		lastRegularAttack = SolAttack.UNKNOWN;
		firstSpear = true;
		firstShield = true;
		grappleInstruction = "";
		prayerCleanupTick = -1;
		Arrays.fill(parryActionsSent, false);

		if (config.autoTriplePrayer())
		{
			setProtectionPrayer(Rs2PrayerEnum.PROTECT_MELEE, false, "clear early triple prayer");
			setProtectionPrayer(Rs2PrayerEnum.PROTECT_RANGE, false, "clear early triple prayer");
			setProtectionPrayer(Rs2PrayerEnum.PROTECT_MAGIC, false, "clear early triple prayer");
		}
	}

	private void setProtectionPrayer(Rs2PrayerEnum prayer, boolean enabled, String reason)
	{
		if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0)
		{
			return;
		}

		final Prayer apiPrayer;
		switch (prayer)
		{
			case PROTECT_MELEE:
				apiPrayer = Prayer.PROTECT_FROM_MELEE;
				break;
			case PROTECT_RANGE:
				apiPrayer = Prayer.PROTECT_FROM_MISSILES;
				break;
			case PROTECT_MAGIC:
				apiPrayer = Prayer.PROTECT_FROM_MAGIC;
				break;
			default:
				return;
		}

		if (client.isPrayerActive(apiPrayer) == enabled)
		{
			return;
		}

		trace("PRAYER action={} enabled={} reason={}", prayer, enabled, reason);
		final NewMenuEntry entry = new NewMenuEntry()
			.param0(-1)
			.param1(prayer.getIndex())
			.opcode(MenuAction.CC_OP.getId())
			.identifier(1)
			.itemId(-1)
			.option(enabled ? "Activate" : "Deactivate");
		final Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
		Microbot.doInvoke(entry, bounds);
	}

	private void findExistingSol()
	{
		for (NPC npc : client.getNpcs())
		{
			if (isSol(npc))
			{
				bindSol(npc);
				return;
			}
		}
	}

	private void bindSol(NPC npc)
	{
		if (sol == npc)
		{
			return;
		}

		resetEncounter();
		sol = npc;
		lastAnimation = npc.getAnimation();
		trace("SPAWN id={} name={} world={} local={} worldView={}", npc.getId(), npc.getName(),
			npc.getWorldLocation(), npc.getLocalLocation(), npc.getWorldView() == null ? null : npc.getWorldView().getId());
	}

	private boolean isSol(NPC npc)
	{
		if (npc == null)
		{
			return false;
		}
		if (npc.getId() == SOL_ID)
		{
			return true;
		}
		return npc.getName() != null && "Sol Heredit".equalsIgnoreCase(Text.removeTags(npc.getName()));
	}

	private void resetEncounter()
	{
		sol = null;
		currentAttack = SolAttack.UNKNOWN;
		lastRegularAttack = SolAttack.UNKNOWN;
		firstSpear = true;
		firstShield = true;
		attackStartTick = -1;
		tripleStartTick = -1;
		tripleLong = false;
		Arrays.fill(parryActionsSent, false);
		prayerCleanupTick = -1;
		lastAnimation = -1;
		grappleInstruction = "";
	}

	private void trace(String format, Object... args)
	{
		if (config != null && config.diagnosticLogging())
		{
			log.info("[SolHereditTrace] tick={} " + format, prepend(client == null ? -1 : client.getTickCount(), args));
		}
	}

	private static Object[] prepend(Object first, Object[] rest)
	{
		final Object[] values = new Object[rest.length + 1];
		values[0] = first;
		System.arraycopy(rest, 0, values, 1, rest.length);
		return values;
	}

	NPC getSol()
	{
		return sol;
	}

	SolAttack getCurrentAttack()
	{
		return currentAttack;
	}

	int getLastAnimation()
	{
		return lastAnimation;
	}

	String getGrappleInstruction()
	{
		return grappleInstruction;
	}

	int getTripleTicksElapsed()
	{
		return tripleStartTick < 0 ? -1 : client.getTickCount() - tripleStartTick;
	}

	String getGuidanceText()
	{
		if (currentAttack == SolAttack.GRAPPLE && !grappleInstruction.isEmpty())
		{
			return grappleInstruction;
		}
		if (isCurrentAttackFresh() || !currentAttack.isRegular())
		{
			return currentAttack.getInstruction();
		}
		return "Hover: " + getHoverInstruction();
	}

	List<LocalPoint> getGuidanceTiles()
	{
		if (sol == null || client.getLocalPlayer() == null)
		{
			return Collections.emptyList();
		}

		final Pattern pattern = isCurrentAttackFresh() ? getAttackPattern(currentAttack) : getHoverPattern();
		if (pattern == null)
		{
			return Collections.emptyList();
		}

		return buildLocalTiles(sol, client.getLocalPlayer().getLocalLocation(), pattern.distance, pattern.offsets);
	}

	List<NPC> getSolarflares()
	{
		if (sol == null || !config.highlightSolarflare())
		{
			return Collections.emptyList();
		}

		final List<NPC> flares = new ArrayList<>();
		for (NPC npc : client.getNpcs())
		{
			if (npc != null && (npc.getId() == SOLARFLARE_ID || "Solarflare".equalsIgnoreCase(npc.getName())))
			{
				flares.add(npc);
			}
		}
		return flares;
	}

	private boolean isCurrentAttackFresh()
	{
		return currentAttack.isRegular() && attackStartTick >= 0
			&& client.getTickCount() - attackStartTick <= ACTIVE_ATTACK_DISPLAY_TICKS;
	}

	private Pattern getAttackPattern(SolAttack attack)
	{
		switch (attack)
		{
			case SPEAR_ONE:
				return new Pattern(1, -2, 0, 2);
			case SPEAR_TWO:
				return new Pattern(1, -1, 1);
			case SHIELD_ONE:
				return new Pattern(1, -2, -1, 0, 1, 2);
			case SHIELD_TWO:
				return new Pattern(2, -2, -1, 0, 1, 2);
			default:
				return null;
		}
	}

	private Pattern getHoverPattern()
	{
		switch (lastRegularAttack)
		{
			case SPEAR_ONE:
				return new Pattern(1, -1, 1);
			case SHIELD_ONE:
				return new Pattern(2, -2, 0, 2);
			case SPEAR_TWO:
			case SHIELD_TWO:
			case UNKNOWN:
			default:
				return new Pattern(1, -2, 0, 2);
		}
	}

	private String getHoverInstruction()
	{
		switch (lastRegularAttack)
		{
			case SPEAR_ONE:
				return "1 back, off-centre";
			case SHIELD_ONE:
				return "2 back";
			case SPEAR_TWO:
			case SHIELD_TWO:
			case UNKNOWN:
			default:
				return "1 back, edge or centre";
		}
	}

	private static List<LocalPoint> buildLocalTiles(NPC sol, LocalPoint player, int distance, int[] offsets)
	{
		if (sol == null || sol.getLocalLocation() == null || player == null)
		{
			return Collections.emptyList();
		}

		final WorldArea area = sol.getWorldArea();
		if (area == null)
		{
			return Collections.emptyList();
		}

		// Near Reality exposes template-world coordinates for actors in the Sol
		// instance. Build from live local coordinates so the tiles remain in the
		// active scene and preserve the actor's world-view id.
		final int tileSize = Perspective.LOCAL_TILE_SIZE;
		final LocalPoint solCenter = sol.getLocalLocation();
		final int centerX = solCenter.getX();
		final int centerY = solCenter.getY();
		final int xDistance = (area.getWidth() / 2 + distance) * tileSize;
		final int yDistance = (area.getHeight() / 2 + distance) * tileSize;
		final Side side = getPlayerSide(player, centerX, centerY);
		final List<LocalPoint> points = new ArrayList<>(offsets.length);

		for (int offset : offsets)
		{
			final int localOffset = offset * tileSize;
			switch (side)
			{
				case NORTH:
					points.add(new LocalPoint(centerX + localOffset, centerY + yDistance, sol.getWorldView()));
					break;
				case SOUTH:
					points.add(new LocalPoint(centerX + localOffset, centerY - yDistance, sol.getWorldView()));
					break;
				case EAST:
					points.add(new LocalPoint(centerX + xDistance, centerY + localOffset, sol.getWorldView()));
					break;
				case WEST:
					points.add(new LocalPoint(centerX - xDistance, centerY + localOffset, sol.getWorldView()));
					break;
				default:
					break;
			}
		}
		return points;
	}

	private static Side getPlayerSide(LocalPoint player, int centerX, int centerY)
	{
		final int dx = player.getX() - centerX;
		final int dy = player.getY() - centerY;
		if (Math.abs(dx) > Math.abs(dy))
		{
			return dx >= 0 ? Side.EAST : Side.WEST;
		}
		return dy >= 0 ? Side.NORTH : Side.SOUTH;
	}

	private enum Side
	{
		NORTH,
		SOUTH,
		EAST,
		WEST
	}

	private static final class Pattern
	{
		private final int distance;
		private final int[] offsets;

		private Pattern(int distance, int... offsets)
		{
			this.distance = distance;
			this.offsets = offsets;
		}
	}
}
