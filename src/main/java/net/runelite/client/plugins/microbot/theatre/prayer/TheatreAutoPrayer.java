package net.runelite.client.plugins.microbot.theatre.prayer;

import java.awt.Rectangle;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Prayer;
import net.runelite.api.Projectile;
import net.runelite.api.Skill;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.theatre.TheatreConfig;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Event-driven defensive prayer controller for Theatre of Blood bosses.
 *
 * <p>Boss discovery is rebuilt from Microbot's all-world-view scene snapshot on
 * every game tick so dynamic instances and NPC transformations cannot leave a stale boss.
 * Projectile references live only until impact and are compared by identity.</p>
 */
@Singleton
public class TheatreAutoPrayer
{
	private static final Logger log = LoggerFactory.getLogger(TheatreAutoPrayer.class);

	private static final int SOTETSEG_MAGE_ORB = 1606;
	private static final int SOTETSEG_RANGE_ORB = 1607;
	private static final int VERZIK_P3_RANGE_PROJECTILE = 1593;
	private static final int VERZIK_P3_MAGE_PROJECTILE = 1594;

	private final Map<Projectile, Recommendation> incomingProjectiles = new IdentityHashMap<>();

	@Inject
	private Client client;

	@Inject
	private TheatreConfig config;

	private Prayer lastPrayer;
	private String lastSource = "";
	private int tick;

	public void startUp()
	{
		reset();
	}

	public void shutDown()
	{
		reset();
	}

	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() != GameState.LOGGED_IN)
		{
			reset();
		}
	}

	public void onProjectileMoved(ProjectileMoved event)
	{
		if (!config.autoPrayer())
		{
			return;
		}

		Projectile projectile = event.getProjectile();
		Recommendation recommendation = projectileRecommendation(projectile);
		if (recommendation == null || !isRoomEnabled(recommendation.boss)
			|| !targetsLocalPlayer(event) || projectile.getRemainingCycles() <= 0)
		{
			return;
		}

		incomingProjectiles.put(projectile, recommendation);
		Recommendation earliest = earliestIncoming(recommendation.boss);
		if (earliest != null)
		{
			setRecommendation(earliest);
			ensurePrayer(earliest);
		}
	}

	public void onGameTick()
	{
		tick++;
		removeExpiredProjectiles();

		if (!config.autoPrayer() || client.getGameState() != GameState.LOGGED_IN
			|| client.getLocalPlayer() == null)
		{
			return;
		}

		Recommendation baseline = findActiveBossRecommendation();
		if (baseline == null || !isRoomEnabled(baseline.boss))
		{
			setRecommendation(null);
			return;
		}

		Recommendation incoming = earliestIncoming(baseline.boss);
		Recommendation recommendation = incoming == null ? baseline : incoming;
		setRecommendation(recommendation);
		ensurePrayer(recommendation);
	}

	private Recommendation findActiveBossRecommendation()
	{
		return Microbot.getRs2NpcCache().getStream()
			.map(Rs2NpcModel::getNpc)
			.filter(Objects::nonNull)
			.filter(npc -> npc.getHealthRatio() != 0)
			.map(this::bossRecommendation)
			.filter(Objects::nonNull)
			.findFirst()
			.orElse(null);
	}

	private Recommendation bossRecommendation(NPC npc)
	{
		int id = npc.getId();
		switch (id)
		{
			case 8360:
			case 8361:
			case 8362:
			case 8363:
			case 8364:
			case 8365:
			case 10814:
			case 10815:
			case 10816:
			case 10817:
			case 10818:
			case 10819:
			case 10822:
			case 10823:
			case 10824:
			case 10825:
			case 10826:
			case 10827:
				return new Recommendation(Boss.MAIDEN, Prayer.PROTECT_FROM_MAGIC, "Maiden magic");
			case 8359:
			case 10812:
			case 10813:
				return new Recommendation(Boss.BLOAT, Prayer.PROTECT_FROM_MISSILES, "Bloat ranged");
			case 8355:
			case 10787:
			case 10804:
			case 10808:
				return new Recommendation(Boss.NYLOCAS, Prayer.PROTECT_FROM_MELEE, "Nylocas melee form");
			case 8356:
			case 10788:
			case 10805:
			case 10809:
				return new Recommendation(Boss.NYLOCAS, Prayer.PROTECT_FROM_MAGIC, "Nylocas magic form");
			case 8357:
			case 10789:
			case 10806:
			case 10810:
				return new Recommendation(Boss.NYLOCAS, Prayer.PROTECT_FROM_MISSILES, "Nylocas ranged form");
			case 8387:
			case 8388:
			case 10864:
			case 10865:
			case 10867:
			case 10868:
				return new Recommendation(Boss.SOTETSEG, Prayer.PROTECT_FROM_MAGIC, "Sotetseg baseline");
			case 8370:
			case 10831:
			case 10848:
				return new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MAGIC, "Verzik phase 1");
			case 8372:
			case 10833:
			case 10850:
				return verzikPhaseTwoRecommendation(npc);
			case 8374:
			case 10835:
			case 10852:
				return new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MAGIC, "Verzik phase 3 baseline");
			default:
				return null;
		}
	}

	private Recommendation verzikPhaseTwoRecommendation(NPC npc)
	{
		int healthRatio = npc.getHealthRatio();
		int healthScale = npc.getHealthScale();
		boolean magicPhase = healthRatio >= 0 && healthScale > 0
			&& healthRatio * 100 <= healthScale * 35;
		return magicPhase
			? new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MAGIC, "Verzik phase 2 below 35%")
			: new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MISSILES, "Verzik phase 2");
	}

	private Recommendation projectileRecommendation(Projectile projectile)
	{
		if (projectile == null)
		{
			return null;
		}

		switch (projectile.getId())
		{
			case SOTETSEG_MAGE_ORB:
				return new Recommendation(Boss.SOTETSEG, Prayer.PROTECT_FROM_MAGIC, "Sotetseg red orb");
			case SOTETSEG_RANGE_ORB:
				return new Recommendation(Boss.SOTETSEG, Prayer.PROTECT_FROM_MISSILES, "Sotetseg black orb");
			case VERZIK_P3_MAGE_PROJECTILE:
				return new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MAGIC, "Verzik phase 3 magic");
			case VERZIK_P3_RANGE_PROJECTILE:
				return new Recommendation(Boss.VERZIK, Prayer.PROTECT_FROM_MISSILES, "Verzik phase 3 ranged");
			default:
				return null;
		}
	}

	private boolean targetsLocalPlayer(ProjectileMoved event)
	{
		Projectile projectile = event.getProjectile();
		Player localPlayer = client.getLocalPlayer();
		if (projectile == null || localPlayer == null)
		{
			return false;
		}

		Actor target = projectile.getInteracting();
		if (target == localPlayer)
		{
			return true;
		}

		LocalPoint localLocation = localPlayer.getLocalLocation();
		return localLocation != null && localLocation.equals(event.getPosition());
	}

	private void removeExpiredProjectiles()
	{
		incomingProjectiles.entrySet().removeIf(entry -> entry.getKey() == null
			|| entry.getKey().getRemainingCycles() <= 0);
	}

	private Recommendation earliestIncoming(Boss boss)
	{
		return incomingProjectiles.entrySet().stream()
			.filter(entry -> entry.getValue().boss == boss)
			.min(Comparator.comparingInt(entry -> entry.getKey().getRemainingCycles()))
			.map(Map.Entry::getValue)
			.orElse(null);
	}

	private boolean isRoomEnabled(Boss boss)
	{
		switch (boss)
		{
			case MAIDEN:
				return config.autoPrayerMaiden();
			case BLOAT:
				return config.autoPrayerBloat();
			case NYLOCAS:
				return config.autoPrayerNylocas();
			case SOTETSEG:
				return config.autoPrayerSotetseg();
			case VERZIK:
				return config.autoPrayerVerzik();
			default:
				return false;
		}
	}

	private void ensurePrayer(Recommendation recommendation)
	{
		if (recommendation == null || client.getBoostedSkillLevel(Skill.PRAYER) <= 0
			|| client.isPrayerActive(recommendation.prayer))
		{
			return;
		}

		Rs2PrayerEnum prayer = toMicrobotPrayer(recommendation.prayer);
		if (prayer == null)
		{
			return;
		}

		if (config.autoPrayerDiagnostics())
		{
			log.info("[TheatrePrayerTrace] tick={} ACTION prayer={} source={}",
				tick, prayer, recommendation.source);
		}

		NewMenuEntry entry = new NewMenuEntry()
			.param0(-1)
			.param1(prayer.getIndex())
			.opcode(MenuAction.CC_OP.getId())
			.identifier(1)
			.itemId(-1)
			.option("Activate");
		Rectangle bounds = Rs2UiHelper.getDefaultRectangle();
		Microbot.doInvoke(entry, bounds);
	}

	private static Rs2PrayerEnum toMicrobotPrayer(Prayer prayer)
	{
		if (prayer == Prayer.PROTECT_FROM_MAGIC)
		{
			return Rs2PrayerEnum.PROTECT_MAGIC;
		}
		if (prayer == Prayer.PROTECT_FROM_MISSILES)
		{
			return Rs2PrayerEnum.PROTECT_RANGE;
		}
		if (prayer == Prayer.PROTECT_FROM_MELEE)
		{
			return Rs2PrayerEnum.PROTECT_MELEE;
		}
		return null;
	}

	private void setRecommendation(Recommendation recommendation)
	{
		Prayer prayer = recommendation == null ? null : recommendation.prayer;
		String source = recommendation == null ? "" : recommendation.source;
		if (prayer == lastPrayer && source.equals(lastSource))
		{
			return;
		}

		lastPrayer = prayer;
		lastSource = source;
		if (config.autoPrayerDiagnostics())
		{
			log.info("[TheatrePrayerTrace] tick={} RECOMMEND prayer={} source={}",
				tick, prayer == null ? "NONE" : prayer, source.isEmpty() ? "none" : source);
		}
	}

	private void reset()
	{
		incomingProjectiles.clear();
		lastPrayer = null;
		lastSource = "";
		tick = 0;
	}

	private enum Boss
	{
		MAIDEN,
		BLOAT,
		NYLOCAS,
		SOTETSEG,
		VERZIK
	}

	private static final class Recommendation
	{
		private final Boss boss;
		private final Prayer prayer;
		private final String source;

		private Recommendation(Boss boss, Prayer prayer, String source)
		{
			this.boss = boss;
			this.prayer = prayer;
			this.source = source;
		}
	}
}
