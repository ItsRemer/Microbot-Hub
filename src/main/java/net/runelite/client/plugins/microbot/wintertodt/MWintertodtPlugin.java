package net.runelite.client.plugins.microbot.wintertodt;

import com.google.inject.Provides;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.MenuAction;
import net.runelite.api.MessageNode;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.StatChanged;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.PluginConstants;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.misc.TimeUtils;
import net.runelite.client.plugins.microbot.util.mouse.BotEventGuard;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.ui.overlay.OverlayManager;

import javax.inject.Inject;
import java.awt.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Arrays;

@PluginDescriptor(
        name = PluginDescriptor.Mocrosoft + "Wintertodt",
        description = "Wintertodt Minigame Bot",
        tags = {"Wintertodt", "microbot", "firemaking", "minigame"},
        authors = {"Mocrosoft"},
        version = MWintertodtPlugin.version,
        minClientVersion = "2.0.7",
        cardUrl = "https://chsami.github.io/Microbot-Hub/MWintertodtPlugin/assets/card.jpg",
        iconUrl = "https://chsami.github.io/Microbot-Hub/MWintertodtPlugin/assets/icon.jpg",
        enabledByDefault = PluginConstants.DEFAULT_ENABLED,
        isExternal = PluginConstants.IS_EXTERNAL
)
@Slf4j
public class MWintertodtPlugin extends Plugin {
    public static final String version = "1.5.12-nr";
    private static final Path INPUT_DIAGNOSTIC_PATH = Paths.get(
            System.getProperty("user.home"), ".near-reality", "diagnostics",
            "wintertodt-manual-input.txt");
    @Inject
    MWintertodtScript wintertodtScript;
    @Inject
    private MWintertodtConfig config;
    @Inject
    private OverlayManager overlayManager;
    @Inject
    private MWintertodtOverlay wintertodtOverlay;

    @Getter(AccessLevel.PACKAGE)
    private int won;

    @Getter(AccessLevel.PACKAGE)
    private int lost;

    @Getter(AccessLevel.PACKAGE)
    private int logsCut;

    @Getter(AccessLevel.PACKAGE)
    private int logsFletched;

    @Getter(AccessLevel.PACKAGE)
    private int braziersFixed;

    @Getter(AccessLevel.PACKAGE)
    private int braziersLit;

    @Getter
    @Setter
    private int foodConsumed;

    @Getter
    @Setter
    private int timesBanked;

    @Getter(AccessLevel.PACKAGE)
    private boolean scriptStarted;

    private Instant scriptStartTime;
    private int manualWalkCaptureTicks;

    @Provides
    MWintertodtConfig provideConfig(ConfigManager configManager) {
        return configManager.getConfig(MWintertodtConfig.class);
    }

    protected String getTimeRunning() {
        return scriptStartTime != null ? TimeUtils.getFormattedDurationBetween(scriptStartTime, Instant.now()) : "";
    }

    private void reset() {
        this.won = 0;
        this.lost = 0;
        this.logsCut = 0;
        this.logsFletched = 0;
        this.braziersFixed = 0;
        this.braziersLit = 0;
        this.foodConsumed = 0;
        this.timesBanked = 0;
        this.scriptStartTime = null;
        this.scriptStarted = false;
        this.manualWalkCaptureTicks = 0;
    }

    @Override
    protected void startUp() throws AWTException {
        reset();
        writeInputDiagnostic("Wintertodt manual input diagnostic " + Instant.now(), false);
        this.scriptStartTime = Instant.now();
        this.scriptStarted = true;
        if (overlayManager != null) {
            overlayManager.add(wintertodtOverlay);
        }
        wintertodtScript.run(config, this);
    }

    protected void shutDown() {
        wintertodtScript.shutdown();
        overlayManager.remove(wintertodtOverlay);
    }

    @Subscribe
    public void onChatMessage(ChatMessage chatMessage) {
        ChatMessageType chatMessageType = chatMessage.getType();
        MessageNode messageNode = chatMessage.getMessageNode();

        if (!scriptStarted
                || !isInWintertodtRegion()
                || chatMessageType != ChatMessageType.GAMEMESSAGE
                && chatMessageType != ChatMessageType.SPAM) {
            return;
        }


        if (messageNode.getValue().startsWith("You fix the brazier")) {
            braziersFixed++;
        }

        if (messageNode.getValue().startsWith("You light the brazier")) {
            braziersLit++;
        }

        if (messageNode.getValue().startsWith("You have helped enough to earn a supply crate")) {
            won++;
        }

        if (messageNode.getValue().startsWith("You did not earn enough points")) {
            lost++;
        }

        if (chatMessage.getType() != ChatMessageType.GAMEMESSAGE) return;

        if (chatMessage.getMessage().equalsIgnoreCase("oh dear, you are dead!")) {
            Rs2Walker.setTarget(null);
            shutDown();
        }
    }

    private boolean isInWintertodtRegion() {
        return Microbot.getClient().getLocalPlayer().getWorldLocation().getRegionID() == 6462;
    }

    private int getResourcesInInventory() {
        return Rs2Inventory.count(ItemID.WINT_BRUMA_ROOT) + Rs2Inventory.count(ItemID.WINT_BRUMA_KINDLING);
    }

    @Subscribe
    public void onHitsplatApplied(HitsplatApplied hitsplatApplied) {
        MWintertodtScript.onHitsplatApplied(hitsplatApplied);
    }

    @Subscribe
    public void onStatChanged(StatChanged event) {


        if (event.getSkill() == Skill.WOODCUTTING) {
            logsCut++;
        }

        if (event.getSkill() == Skill.FLETCHING) {
            logsFletched++;
        }
    }

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked event) {
        MenuAction action = event.getMenuAction();
        boolean synthetic = BotEventGuard.isSynthetic();
        if (action == MenuAction.CANCEL
                || action.getId() >= MenuAction.RUNELITE_WIDGET.getId()) {
            return;
        }

        if (!synthetic) {
            wintertodtScript.pauseForManualWalkDiagnostic();
        }
        manualWalkCaptureTicks = 8;
        String menu = "MANUAL_ACTION option=" + event.getMenuOption()
                + " target=" + event.getMenuTarget()
                + " action=" + action
                + " id=" + event.getId()
                + " param0=" + event.getParam0()
                + " param1=" + event.getParam1()
                + " itemId=" + event.getItemId()
                + " worldViewId=" + event.getMenuEntry().getWorldViewId()
                + " consumed=" + event.isConsumed()
                + " synthetic=" + synthetic;
        writeInputDiagnostic(menu, true);
        try {
            writeInputDiagnostic("ACTION_DETAIL itemOp=" + event.getItemOp()
                    + " widget=" + widgetState(event.getWidget()), true);
            writeInputDiagnostic("CLICK_STATE " + currentInputState(), true);
        } catch (Throwable throwable) {
            writeInputDiagnostic("CAPTURE_DETAIL_ERROR "
                    + throwable.getClass().getName() + ": " + throwable.getMessage(), true);
        }
        Microbot.log("Wintertodt manual input captured at " + INPUT_DIAGNOSTIC_PATH);
    }

    @Subscribe
    public void onGameTick(GameTick event) {
        if (scriptStarted) {
            wintertodtScript.reconcileCompletedPotionRestock();
            if (!wintertodtScript.isRunning() && isInWintertodtRegion()) {
                writeInputDiagnostic("SCRIPT_WATCHDOG restarting state="
                        + MWintertodtScript.state, true);
                Microbot.log("Wintertodt script loop stopped unexpectedly; restarting it");
                wintertodtScript.run(config, this);
            }
        }

        if (manualWalkCaptureTicks <= 0) {
            return;
        }
        int sample = 9 - manualWalkCaptureTicks--;
        writeInputDiagnostic("TICK_" + sample + " " + currentInputState(), true);
    }

    private String currentInputState() {
        Client client = Microbot.getClient();
        Tile selected = client.getTopLevelWorldView() == null
                ? null : client.getTopLevelWorldView().getSelectedSceneTile();
        Widget selectedWidget = client.getSelectedWidget();
        return "clientTick=" + client.getTickCount()
                + " player=" + (client.getLocalPlayer() == null
                ? null : client.getLocalPlayer().getWorldLocation())
                + " mouse=" + client.getMouseCanvasPosition()
                + " localDestination=" + client.getLocalDestinationLocation()
                + " selectedTile=" + (selected == null ? null : selected.getWorldLocation())
                + " yellowClickAction=" + (client.getTopLevelWorldView() == null
                ? null : client.getTopLevelWorldView().getYellowClickAction())
                + " widgetSelected=" + client.isWidgetSelected()
                + " selectedWidget=" + widgetState(selectedWidget)
                + " menuOpen=" + client.isMenuOpen();
    }

    private String widgetState(Widget widget) {
        if (widget == null) {
            return "null";
        }
        try {
            return "{id=" + widget.getId()
                    + ",index=" + widget.getIndex()
                    + ",itemId=" + widget.getItemId()
                    + ",quantity=" + widget.getItemQuantity()
                    + ",actions=" + Arrays.toString(widget.getActions()) + "}";
        } catch (Throwable throwable) {
            return "{unavailable=" + throwable.getClass().getSimpleName()
                    + ":" + throwable.getMessage() + "}";
        }
    }

    private void writeInputDiagnostic(String line, boolean append) {
        try {
            Files.createDirectories(INPUT_DIAGNOSTIC_PATH.getParent());
            if (append) {
                Files.writeString(INPUT_DIAGNOSTIC_PATH, line + System.lineSeparator(),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND);
            } else {
                Files.writeString(INPUT_DIAGNOSTIC_PATH, line + System.lineSeparator(),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                        StandardOpenOption.TRUNCATE_EXISTING);
            }
        } catch (IOException ex) {
            log.warn("Unable to write Wintertodt walk diagnostic", ex);
        }
    }
}
