package net.runelite.client.plugins.microbot.slayer;

import com.google.inject.Provides;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Projectile;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.ProjectileMoved;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.PluginConstants;
import net.runelite.client.plugins.microbot.slayer.combat.SlayerDodgeScript;
import net.runelite.client.plugins.microbot.slayer.combat.SlayerFlickerScript;
import net.runelite.client.plugins.microbot.slayer.combat.SlayerHighAlchScript;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Text;

import javax.inject.Inject;
import java.awt.*;

@PluginDescriptor(
        name = PluginConstants.BIGL + "Slayer",
        description = "Automated slayer with banking and travel support",
        tags = {"slayer", "combat", "task"},
        authors = {"Big L"},
        version = SlayerPlugin.version,
        minClientVersion = "2.1.11",
        enabledByDefault = PluginConstants.DEFAULT_ENABLED,
        isExternal = PluginConstants.IS_EXTERNAL
)
@Slf4j
public class SlayerPlugin extends Plugin {

    static final String version = "1.2.21-nr";

    @Inject
    private SlayerConfig config;

    @Inject
    private SlayerScript slayerScript;

    @Inject
    private SlayerOverlay slayerOverlay;

    @Inject
    private OverlayManager overlayManager;

    @Getter
    private static SlayerFlickerScript flickerScript = new SlayerFlickerScript();

    @Getter
    private static SlayerDodgeScript dodgeScript = new SlayerDodgeScript();

    @Getter
    private static SlayerHighAlchScript highAlchScript = new SlayerHighAlchScript();

    @Getter
    private static String currentTask = "";

    @Getter
    private static int taskRemaining = 0;

    @Getter
    private static boolean hasTask = false;

    @Getter
    @Setter
    private static volatile SlayerState state = SlayerState.IDLE;

    @Getter
    @Setter
    private static String currentLocation = "";

    @Getter
    @Setter
    private static int slayerPoints = 0;

    @Provides
    SlayerConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(SlayerConfig.class);
    }

    @Override
    protected void startUp() throws AWTException {
        log.info("Slayer plugin started");
        if (overlayManager != null) {
            overlayManager.add(slayerOverlay);
        }
        flickerScript.start(config);
        dodgeScript.setEnabled(config.dodgeProjectiles());
        dodgeScript.run();
        highAlchScript.run(config);
        slayerScript.run(config);
    }

    @Override
    protected void shutDown() {
        log.info("Slayer plugin stopped");
        slayerScript.shutdown();
        flickerScript.stop();
        dodgeScript.shutdown();
        highAlchScript.shutdown();
        if (overlayManager != null) {
            overlayManager.remove(slayerOverlay);
        }
        resetTaskInfo();
    }

    @Subscribe
    public void onGameTick(GameTick gameTick) {
        try {
            if (state == SlayerState.RECOVERING_FROM_DEATH) {
                dodgeScript.setEnabled(false);
                flickerScript.suspendForNonCombat();
                return;
            }

            boolean activeSlayerCombat =
                    isActiveSlayerCombat();
            dodgeScript.setEnabled(
                    config.dodgeProjectiles()
                            && activeSlayerCombat);
            if (!activeSlayerCombat) {
                flickerScript.suspendForNonCombat();
                return;
            }

            PrayerFlickStyle style = config.prayerFlickStyle();
            if (style == PrayerFlickStyle.LAZY_FLICK ||
                style == PrayerFlickStyle.PERFECT_LAZY_FLICK ||
                style == PrayerFlickStyle.MIXED_LAZY_FLICK ||
                style == PrayerFlickStyle.PERFECT_FLICK) {
                flickerScript.onGameTick();
            }
        } catch (Exception e) {
            log.error("Slayer Plugin onGameTick Error: " + e.getMessage());
        }
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned npcDespawned) {
        try {
            if (!isActiveSlayerCombat()) return;
            PrayerFlickStyle style = config.prayerFlickStyle();
            if (style == PrayerFlickStyle.LAZY_FLICK ||
                style == PrayerFlickStyle.PERFECT_LAZY_FLICK ||
                style == PrayerFlickStyle.MIXED_LAZY_FLICK) {
                flickerScript.onNpcDespawned(npcDespawned);
            }
        } catch (Exception e) {
            log.error("Slayer Plugin onNpcDespawned Error: " + e.getMessage());
        }
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied event) {
        try {
            if (!isActiveSlayerCombat()) return;
            if (event.getActor() != Microbot.getClient().getLocalPlayer()) return;

            final Object hitsplat = event.getHitsplat();
            PrayerFlickStyle style = config.prayerFlickStyle();

            if (isMineHitsplat(hitsplat) && event.getActor().getInteracting() instanceof NPC &&
                (style == PrayerFlickStyle.LAZY_FLICK ||
                 style == PrayerFlickStyle.PERFECT_LAZY_FLICK ||
                 style == PrayerFlickStyle.MIXED_LAZY_FLICK)) {
                flickerScript.onPlayerHit();
            }
        } catch (Exception e) {
            log.error("Slayer Plugin onHitsplatApplied Error: " + e.getMessage());
        }
    }

    @Subscribe
    public void onChatMessage(ChatMessage event) {
        if (event.getType() != ChatMessageType.GAMEMESSAGE
                && event.getType() != ChatMessageType.SPAM) {
            return;
        }

        slayerScript.observeTaskText(Text.removeTags(event.getMessage()));
    }

    /**
     * Near-Reality exposes Hitsplat as a class while upstream RuneLite exposes
     * it as an interface. Reflective dispatch keeps this external plugin
     * binary-compatible with either API shape.
     */
    private static boolean isMineHitsplat(Object hitsplat) {
        if (hitsplat == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(
                hitsplat.getClass().getMethod("isMine").invoke(hitsplat));
        } catch (ReflectiveOperationException e) {
            log.debug("Unable to inspect hitsplat ownership", e);
            return false;
        }
    }

    @Subscribe
    public void onProjectileMoved(ProjectileMoved event) {
        try {
            if (!isActiveSlayerCombat()) return;

            Projectile projectile = event.getProjectile();
            flickerScript.onProjectileMoved(projectile);

            if (!config.dodgeProjectiles()) return;
            // Only track projectiles targeting a WorldPoint (AOE attacks), not those targeting actors
            if (projectile.getTargetActor() == null) {
                dodgeScript.addProjectile(projectile);
            }
        } catch (Exception e) {
            log.error("Slayer Plugin onProjectileMoved Error: " + e.getMessage());
        }
    }

    private static boolean isActiveSlayerCombat() {
        return state == SlayerState.FIGHTING
                && hasTask
                && taskRemaining > 0;
    }

    @Subscribe
    public void onActorDeath(ActorDeath event) {
        try {
            // Only handle local player death
            if (!(event.getActor() instanceof Player)) {
                return;
            }

            Player player = (Player) event.getActor();
            if (player != Microbot.getClient().getLocalPlayer()) {
                return;
            }

            log.warn("Player died in League mode; waiting for the Home "
                    + "respawn and then resuming the Slayer task");

            Rs2Prayer.disableAllPrayers();
            flickerScript.resetCombatTracking();
            dodgeScript.clearProjectiles();
            slayerScript.requestDeathRecovery();
            Microbot.getClient().addChatMessage(
                    ChatMessageType.GAMEMESSAGE,
                    "",
                    "<col=00ffff>[Slayer] Death detected; recovering at "
                            + "Home and resuming the current task.</col>",
                    null);
        } catch (Exception e) {
            log.error("Slayer Plugin onActorDeath Error: " + e.getMessage());
        }
    }

    public static void updateTaskInfo(boolean hasSlayerTask, String taskName, int remaining) {
        hasTask = hasSlayerTask;
        currentTask = taskName != null ? taskName : "";
        taskRemaining = remaining;
    }

    private static void resetTaskInfo() {
        hasTask = false;
        currentTask = "";
        taskRemaining = 0;
        state = SlayerState.IDLE;
        currentLocation = "";
    }
}
