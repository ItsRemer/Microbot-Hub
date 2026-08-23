package net.runelite.client.plugins.microbot.inferno;

import com.google.inject.Provides;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.AnimationChanged;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.api.gameval.AnimationID;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.SpotanimID;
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
	name = PluginConstants.DEFAULT_PREFIX + "Inferno Final Waves Prayer",
	description = "Automatic prayer handling for Inferno waves 67, 68, and Zuk",
	tags = {"inferno", "jad", "triple jad", "zuk", "prayer", "near reality"},
	authors = {"elite", "Codex"},
	version = InfernoPrayerPlugin.version,
	minClientVersion = "2.0.1",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
public class InfernoPrayerPlugin extends Plugin
{
	public static final String version = "1.0.0";

	private static final Logger log = LoggerFactory.getLogger(InfernoPrayerPlugin.class);
	private static final Pattern WAVE_PATTERN = Pattern.compile("Wave:\\s*(\\d+)", Pattern.CASE_INSENSITIVE);
	private static final int FINAL_RANGER_ID = NpcID.INFERNO_RANGER_FINALWAVE;
	private static final int FINAL_MAGER_ID = NpcID.INFERNO_MAGER_FINALWAVE;
	private static final int ZUK_HEALER_ID = NpcID.INFERNO_ZUK_HEALER;

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private InfernoPrayerConfig config;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private InfernoPrayerOverlay overlay;

	private final Set<NPC> jads = identitySet();
	private final Set<NPC> rangers = identitySet();
	private final Set<NPC> magers = identitySet();
	private final Set<NPC> zukHealers = identitySet();
	private final Set<Projectile> seenProjectiles = identitySet();
	private boolean zukPresent;
	private boolean running;
	private int wave = -1;
	private int lastScanTick = -1;
	private int lastThreatTick = -1;
	private InfernoStage stage = InfernoStage.INACTIVE;
	private InfernoPrayerStyle lastThreat = InfernoPrayerStyle.NONE;
	private String lastSource = "Waiting";

	@Provides
	InfernoPrayerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(InfernoPrayerConfig.class);
	}

	@Override
	protected void startUp()
	{
		running = true;
		resetEncounter(true);
		overlayManager.add(overlay);
		clientThread.invokeLater(() ->
		{
			if (running)
			{
				scanExistingNpcs();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		running = false;
		overlayManager.remove(overlay);
		resetEncounter(true);
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE)
		{
			return;
		}

		final Matcher matcher = WAVE_PATTERN.matcher(Text.removeTags(event.getMessage()));
		if (matcher.find())
		{
			wave = Integer.parseInt(matcher.group(1));
			trace("WAVE wave={}", wave);
			updateStage();
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		classifyNpc(event.getNpc(), true);
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		final NPC npc = event.getNpc();
		final boolean changed = jads.remove(npc) | rangers.remove(npc) | magers.remove(npc) | zukHealers.remove(npc);
		if (isZuk(npc))
		{
			zukPresent = false;
		}
		if (changed || isZuk(npc))
		{
			trace("DESPAWN id={} name={} animation={}", npc.getId(), npc.getName(), npc.getAnimation());
			updateStage();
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
		if (!isRelevantNpc(npc))
		{
			return;
		}

		classifyNpc(npc, false);
		final int animation = npc.getAnimation();
		trace("ANIMATION id={} name={} animation={} pose={} interacting={} stage={}", npc.getId(), npc.getName(),
			animation, npc.getPoseAnimation(), npc.getInteracting() == client.getLocalPlayer() ? "player" : npc.getInteracting(), stage);

		InfernoPrayerStyle prayer = prayerForNpcAnimation(npc.getId(), cleanName(npc), animation);
		if (prayer == InfernoPrayerStyle.NONE && magers.contains(npc)
			&& animation > 0 && animation != npc.getPoseAnimation()
			&& npc.getInteracting() == client.getLocalPlayer())
		{
			// Near Reality may remap Jal-Zek's attack animation. Its combat style
			// remains magic, so a live attack animation targeting us is sufficient.
			prayer = InfernoPrayerStyle.MAGIC;
		}

		if (jads.contains(npc))
		{
			if (config.handleJads())
			{
				applyThreat(prayer, "Jad " + npc.getIndex() + " anim " + animation);
			}
		}
		else if (stage == InfernoStage.ZUK && config.handleZukAdds())
		{
			applyThreat(prayer, cleanName(npc) + " anim " + animation);
		}
	}

	@Subscribe
	public void onProjectileMoved(ProjectileMoved event)
	{
		final Projectile projectile = event.getProjectile();
		final InfernoPrayerStyle prayer = prayerForProjectile(projectile.getId());
		if (prayer == InfernoPrayerStyle.NONE || !isProjectileForPlayer(projectile, event.getPosition()))
		{
			return;
		}

		if (!seenProjectiles.add(projectile))
		{
			return;
		}

		trace("PROJECTILE id={} remaining={} source={} target={} stage={}", projectile.getId(),
			projectile.getRemainingCycles(), projectile.getSourceActor(), projectile.getTargetActor(), stage);
		if (prayer == InfernoPrayerStyle.UNBLOCKABLE)
		{
			applyThreat(prayer, "Zuk projectile - stay behind shield");
		}
		else if (config.handleZukAdds())
		{
			applyThreat(prayer, projectile.getId() == SpotanimID.INFERNO_ZEK_PROJECTILE
				? "Jal-Zek projectile" : "Jal-Xil projectile");
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		pruneProjectiles();
		final int tick = client.getTickCount();
		if (tick - lastScanTick >= 2 && (stage == InfernoStage.INACTIVE || !hasTrackedActors()))
		{
			scanExistingNpcs();
		}

		if (stage == InfernoStage.ZUK && config.handleZukAdds() && config.zukFallbackPrayer()
			&& tick - lastThreatTick >= 3)
		{
			if (!magers.isEmpty() && rangers.isEmpty())
			{
				applyThreat(InfernoPrayerStyle.MAGIC, "Jal-Zek fallback");
			}
			else if (!rangers.isEmpty() && magers.isEmpty())
			{
				applyThreat(InfernoPrayerStyle.RANGE, "Jal-Xil fallback");
			}
			else if (magers.isEmpty() && rangers.isEmpty() && !zukHealers.isEmpty())
			{
				applyThreat(InfernoPrayerStyle.RANGE, "Zuk healer fallback");
			}
		}
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			resetEncounter(true);
		}
	}

	private void scanExistingNpcs()
	{
		lastScanTick = client.getTickCount();
		for (NPC npc : client.getNpcs())
		{
			classifyNpc(npc, false);
		}
		updateStage();
	}

	private void classifyNpc(NPC npc, boolean spawned)
	{
		if (npc == null)
		{
			return;
		}

		boolean relevant = true;
		if (isJad(npc))
		{
			jads.add(npc);
		}
		else if (isZuk(npc))
		{
			zukPresent = true;
		}
		else if (isFinalRanger(npc))
		{
			rangers.add(npc);
		}
		else if (isFinalMager(npc))
		{
			magers.add(npc);
		}
		else if (isZukHealer(npc))
		{
			zukHealers.add(npc);
		}
		else
		{
			relevant = false;
		}

		if (relevant)
		{
			if (spawned)
			{
				trace("SPAWN id={} index={} name={} animation={} local={} worldView={}", npc.getId(), npc.getIndex(),
					npc.getName(), npc.getAnimation(), npc.getLocalLocation(),
					npc.getWorldView() == null ? null : npc.getWorldView().getId());
			}
			updateStage();
		}
	}

	private void updateStage()
	{
		final InfernoStage previous = stage;
		if (zukPresent || wave == 69)
		{
			stage = InfernoStage.ZUK;
		}
		else if (jads.size() >= 2 || wave == 68)
		{
			stage = InfernoStage.TRIPLE_JAD;
		}
		else if (!jads.isEmpty() || wave == 67)
		{
			stage = InfernoStage.SINGLE_JAD;
		}
		else
		{
			stage = InfernoStage.INACTIVE;
		}

		if (stage != previous)
		{
			trace("STAGE from={} to={} wave={} jads={} rangers={} magers={} healers={} zuk={}", previous, stage,
				wave, jads.size(), rangers.size(), magers.size(), zukHealers.size(), zukPresent);
		}
	}

	private void applyThreat(InfernoPrayerStyle threat, String source)
	{
		if (threat == InfernoPrayerStyle.NONE)
		{
			return;
		}
		if (threat == InfernoPrayerStyle.MELEE && !config.handleJadMelee())
		{
			return;
		}

		lastThreat = threat;
		lastSource = source;
		lastThreatTick = client.getTickCount();
		if (config.autoPrayer() && threat.getPrayer() != null)
		{
			setProtectionPrayer(threat, source);
		}
	}

	private void setProtectionPrayer(InfernoPrayerStyle threat, String source)
	{
		if (client.getBoostedSkillLevel(Skill.PRAYER) <= 0 || client.isPrayerActive(threat.getPrayer()))
		{
			return;
		}

		final Rs2PrayerEnum prayer = threat.getMicrobotPrayer();
		trace("PRAYER action={} source={} activeBefore={}", prayer, source, getActiveProtectionPrayer());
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

	private boolean isProjectileForPlayer(Projectile projectile, LocalPoint destination)
	{
		if (stage != InfernoStage.ZUK || client.getLocalPlayer() == null)
		{
			return false;
		}
		final Actor target = projectile.getTargetActor();
		if (target != null)
		{
			return target == client.getLocalPlayer();
		}
		final LocalPoint player = client.getLocalPlayer().getLocalLocation();
		return destination != null && player != null
			&& destination.getWorldView() == player.getWorldView()
			&& destination.distanceTo(player) <= 2 * 128;
	}

	private void pruneProjectiles()
	{
		for (Iterator<Projectile> iterator = seenProjectiles.iterator(); iterator.hasNext(); )
		{
			if (iterator.next().getRemainingCycles() <= 0)
			{
				iterator.remove();
			}
		}
	}

	private boolean hasTrackedActors()
	{
		return zukPresent || !jads.isEmpty() || !rangers.isEmpty() || !magers.isEmpty() || !zukHealers.isEmpty();
	}

	private boolean isRelevantNpc(NPC npc)
	{
		return isJad(npc) || isZuk(npc) || isFinalRanger(npc) || isFinalMager(npc) || isZukHealer(npc);
	}

	private static InfernoPrayerStyle prayerForNpcAnimation(int npcId, String name, int animation)
	{
		if (isJad(npcId, name))
		{
			switch (animation)
			{
				case AnimationID.JALTOKJAD_ATTACK_MAGIC:
					return InfernoPrayerStyle.MAGIC;
				case AnimationID.JALTOKJAD_ATTACK_RANGED:
					return InfernoPrayerStyle.RANGE;
				case AnimationID.JALTOKJAD_ATTACK_MELEE:
					return InfernoPrayerStyle.MELEE;
				default:
					return InfernoPrayerStyle.NONE;
			}
		}
		if (npcId == FINAL_RANGER_ID || "Jal-Xil".equalsIgnoreCase(name))
		{
			if (animation == AnimationID.JALXIL_ATTACK_RANGED)
			{
				return InfernoPrayerStyle.RANGE;
			}
			if (animation == AnimationID.JALXIL_ATTACK_MELEE)
			{
				return InfernoPrayerStyle.MELEE;
			}
		}
		if (npcId == FINAL_MAGER_ID || "Jal-Zek".equalsIgnoreCase(name))
		{
			if (animation == AnimationID.JALAK_ATTACK_MAGIC || animation == AnimationID.JALAKXIL_ATTACK_MAGIC)
			{
				return InfernoPrayerStyle.MAGIC;
			}
		}
		if ((npcId == ZUK_HEALER_ID || "Jal-MejJak".equalsIgnoreCase(name))
			&& animation == AnimationID.JALMEJRAH_ATTACK)
		{
			return InfernoPrayerStyle.RANGE;
		}
		return InfernoPrayerStyle.NONE;
	}

	private static InfernoPrayerStyle prayerForProjectile(int projectileId)
	{
		if (projectileId == SpotanimID.INFERNO_ZEK_PROJECTILE)
		{
			return InfernoPrayerStyle.MAGIC;
		}
		if (projectileId == SpotanimID.INFERNO_XIL_PROJECTILE)
		{
			return InfernoPrayerStyle.RANGE;
		}
		if (projectileId == SpotanimID.INFERNO_ZUK_PROJECTILE
			|| projectileId == SpotanimID.INFERNO_ZUK_PROJECTILE_SMALL
			|| projectileId == SpotanimID.INFERNO_ZUK_PROJECTILE_MID
			|| projectileId == SpotanimID.INFERNO_ZUK_PROJECTILE_MID_SHORT
			|| projectileId == SpotanimID.INFERNO_ZUK_PROJECTILE_GIGANTIC)
		{
			return InfernoPrayerStyle.UNBLOCKABLE;
		}
		return InfernoPrayerStyle.NONE;
	}

	private boolean isJad(NPC npc)
	{
		return npc != null && isJad(npc.getId(), cleanName(npc));
	}

	private static boolean isJad(int id, String name)
	{
		return id == NpcID.INFERNO_JAD || id == NpcID.INFERNO_JAD_FINALWAVE
			|| "JalTok-Jad".equalsIgnoreCase(name);
	}

	private boolean isZuk(NPC npc)
	{
		return npc != null && (npc.getId() == NpcID.INFERNO_TZKALZUK_PLACEHOLDER
			|| "TzKal-Zuk".equalsIgnoreCase(cleanName(npc)));
	}

	private boolean isFinalRanger(NPC npc)
	{
		return npc != null && (npc.getId() == FINAL_RANGER_ID || "Jal-Xil".equalsIgnoreCase(cleanName(npc)));
	}

	private boolean isFinalMager(NPC npc)
	{
		return npc != null && (npc.getId() == FINAL_MAGER_ID || "Jal-Zek".equalsIgnoreCase(cleanName(npc)));
	}

	private boolean isZukHealer(NPC npc)
	{
		return npc != null && (npc.getId() == ZUK_HEALER_ID || "Jal-MejJak".equalsIgnoreCase(cleanName(npc)));
	}

	private static String cleanName(NPC npc)
	{
		return npc == null || npc.getName() == null ? "" : Text.removeTags(npc.getName());
	}

	private void resetEncounter(boolean resetWave)
	{
		jads.clear();
		rangers.clear();
		magers.clear();
		zukHealers.clear();
		seenProjectiles.clear();
		zukPresent = false;
		stage = InfernoStage.INACTIVE;
		lastThreat = InfernoPrayerStyle.NONE;
		lastSource = "Waiting";
		lastThreatTick = -1;
		lastScanTick = -1;
		if (resetWave)
		{
			wave = -1;
		}
	}

	private void trace(String format, Object... args)
	{
		if (config != null && config.diagnosticLogging())
		{
			log.info("[InfernoPrayerTrace] tick={} " + format, prepend(client == null ? -1 : client.getTickCount(), args));
		}
	}

	private static Object[] prepend(Object first, Object[] rest)
	{
		final Object[] values = new Object[rest.length + 1];
		values[0] = first;
		System.arraycopy(rest, 0, values, 1, rest.length);
		return values;
	}

	private static <T> Set<T> identitySet()
	{
		return Collections.newSetFromMap(new IdentityHashMap<>());
	}

	InfernoStage getStage()
	{
		return stage;
	}

	InfernoPrayerStyle getLastThreat()
	{
		return lastThreat;
	}

	String getLastSource()
	{
		return lastSource;
	}

	int getJadCount()
	{
		return jads.size();
	}

	boolean shouldShowPanel()
	{
		return stage != InfernoStage.INACTIVE || (wave >= 67 && wave <= 69);
	}

	String getActiveProtectionPrayer()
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
}
