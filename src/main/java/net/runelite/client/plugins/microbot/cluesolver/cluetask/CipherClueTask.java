package net.runelite.client.plugins.microbot.cluesolver.cluetask;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.clues.CipherClue;
import net.runelite.client.plugins.microbot.cluesolver.ClueSolverPlugin;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.keyboard.Rs2Keyboard;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

@Slf4j
public class CipherClueTask extends ClueTask {
    private static final int MAX_INTERACTION_ATTEMPTS = 5;
    private static final long DIALOGUE_TIMEOUT_MS = 15_000;

    private final CipherClue clue;
    private final EventBus eventBus;
    private final ExecutorService backgroundExecutor;
    private final WorldPoint location;
    private Future<?> tickTask;
    private int interactionAttempts;
    private long dialogueDeadline;

    private enum State {
        WALKING_TO_LOCATION,
        INTERACTING_WITH_NPC,
        HANDLING_DIALOGUE,
        COMPLETED
    }

    private State state = State.WALKING_TO_LOCATION;

    public CipherClueTask(Client client, CipherClue clue, ClueScrollPlugin clueScrollPlugin,
                          ClueSolverPlugin clueSolverPlugin, EventBus eventBus, ExecutorService backgroundExecutor) {
        super(client, clueScrollPlugin, clueSolverPlugin);
        this.clue = clue;
        this.eventBus = eventBus;
        this.backgroundExecutor = backgroundExecutor;
        this.location = clue.getLocation(clueScrollPlugin);
    }

    @Override
    protected boolean executeTask() {
        eventBus.register(this);
        log.info("Starting CipherClueTask.");
        walkToLocation();
        return true;
    }

    private void walkToLocation() {
        if (location == null) {
            log.error("Clue location is null.");
            completeTask(false);
            return;
        }

        log.info("Walking to location: {}", location);
        if (!travelTo(location)) {
            log.error("Failed to initiate walking to location: {}", location);
            completeTask(false);
        }
    }

    private boolean isWithinRadius(WorldPoint targetLocation, WorldPoint playerLocation, int radius) {
        int deltaX = Math.abs(targetLocation.getX() - playerLocation.getX());
        int deltaY = Math.abs(targetLocation.getY() - playerLocation.getY());
        return deltaX <= radius && deltaY <= radius;
    }

    @Subscribe
    public void onGameTick(GameTick event) {
        if (isComplete()) {
            return;
        }
        if (tickTask != null && !tickTask.isDone()) {
            return;
        }

        tickTask = backgroundExecutor.submit(this::processGameTick);
    }

    private void processGameTick() {
        if (isComplete() || Thread.currentThread().isInterrupted()) {
            return;
        }

        WorldPoint playerLocation = getPlayerLocationSafe();
        if (playerLocation == null) {
            return;
        }

        switch (state) {
            case WALKING_TO_LOCATION:
                if (isWithinRadius(location, playerLocation, 5)) {
                    log.info("Arrived at clue location.");
                    state = State.INTERACTING_WITH_NPC;
                }
                break;

            case INTERACTING_WITH_NPC:
                if (interactWithNpc()) {
                    dialogueDeadline = System.currentTimeMillis() + DIALOGUE_TIMEOUT_MS;
                    state = State.HANDLING_DIALOGUE;
                } else if (++interactionAttempts >= MAX_INTERACTION_ATTEMPTS) {
                    log.warn("Failed to interact with NPC.");
                    completeTask(false);
                }
                break;

            case HANDLING_DIALOGUE:
                if (handleDialogue()) {
                    state = State.COMPLETED;
                    completeTask(true);
                } else if (System.currentTimeMillis() >= dialogueDeadline) {
                    log.warn("Cipher clue dialogue timed out.");
                    completeTask(false);
                }
                break;

            case COMPLETED:
                log.info("Cipher clue task completed.");
                completeTask(true);
                break;
        }
    }

    private boolean interactWithNpc() {
        var npc = Microbot.getRs2NpcCache().query().withId(clue.getNpc()).nearest();
        if (npc == null) {
            log.warn("NPC with ID {} not found at the location.", clue.getNpc());
            return false;
        }

        if (npc.click("Talk-to")) {
            log.info("Interacting with NPC for cipher clue.");
            return true;
        }

        log.warn("Failed to initiate interaction with NPC ID: {}", clue.getNpc());
        return false;
    }

    private boolean handleDialogue() {
        if (clue.getAnswer() != null && Rs2Widget.isWidgetVisible(162, 43)) {
            log.info("Answering cipher clue question.");
            Rs2Keyboard.typeString(clue.getAnswer());
            Rs2Keyboard.enter();
            return true;
        }

        if (Rs2Dialogue.hasContinue()) {
            Rs2Dialogue.clickContinue();
            log.debug("Advanced cipher clue dialogue.");
        }

        return false;
    }

    @Override
    protected void completeTask(boolean success) {
        if (isComplete()) {
            return;
        }
        super.completeTask(success);
        if (tickTask != null && !tickTask.isDone()) {
            tickTask.cancel(true);
        }
        eventBus.unregister(this);
        log.info("Cipher clue task completed with status: {}", success ? "Success" : "Failure");
    }
}
