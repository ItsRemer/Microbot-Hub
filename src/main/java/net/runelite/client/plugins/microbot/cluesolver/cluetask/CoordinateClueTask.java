package net.runelite.client.plugins.microbot.cluesolver.cluetask;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.ItemID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameTick;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.clues.CoordinateClue;
import net.runelite.client.plugins.cluescrolls.clues.Enemy;
import net.runelite.client.plugins.microbot.cluesolver.ClueSolverPlugin;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

@Slf4j
public class CoordinateClueTask extends ClueTask {
    private Future<?> tickTask;
    private final CoordinateClue clue;
    private final EventBus eventBus;
    private final ExecutorService backgroundExecutor;
    private final WorldPoint location;
    private final Enemy enemy;
    private boolean enemyEngaged;

    private enum State {
        WALKING_TO_LOCATION,
        DIGGING_INITIAL,
        FIGHTING_ENEMY,
        DIGGING_FINAL,
        COMPLETED
    }

    private State state = State.WALKING_TO_LOCATION;

    public CoordinateClueTask(Client client, CoordinateClue clue, ClueScrollPlugin clueScrollPlugin,
                              ClueSolverPlugin clueSolverPlugin, EventBus eventBus, ExecutorService backgroundExecutor) {
        super(client, clueScrollPlugin, clueSolverPlugin);
        this.clue = clue;
        this.eventBus = eventBus;
        this.backgroundExecutor = backgroundExecutor;
        this.location = clue.getLocation(clueScrollPlugin);
        this.enemy = clue.getEnemy();
    }

    @Override
    protected boolean executeTask() throws Exception {
        eventBus.register(this);
        log.info("Starting CoordinateClueTask.");
        walkToLocation();
        return true; // Task lifecycle is handled asynchronously by `onGameTick`.
    }

    private void walkToLocation() {
        if (location == null) {
            log.error("Clue location is null.");
            completeTask(false);
            return;
        }

        log.info("Walking to clue location: {}", location);

        if (!travelTo(location, 1)) {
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
            log.debug("Coordinate clue tick worker is still active.");
            return;
        }
        tickTask = backgroundExecutor.submit(() -> {
            try {
                processGameTick(event);
            } catch (Exception ex) {
                log.error("Error processing game tick", ex);
            }
        });
    }

    private void processGameTick(GameTick event) {
        if (isComplete() || Thread.currentThread().isInterrupted()) {
            return;
        }

        // v1.0.5 fix: client-thread-safe location read.
        net.runelite.api.coords.WorldPoint playerLocation = getPlayerLocationSafe();
        if (playerLocation == null) return;

        switch (state) {
            case WALKING_TO_LOCATION:
                if (isWithinRadius(location, playerLocation, 5)) {
                    log.info("Arrived at coordinate clue location.");
                    state = State.DIGGING_INITIAL;
                }
                break;

            case DIGGING_INITIAL:
                if (prepareToDig()) {
                    if (enemy == null) {
                        log.info("Dug at coordinate clue location.");
                        state = State.COMPLETED;
                        completeTask(true);
                    } else {
                        log.info("Dug at coordinate clue location; waiting for {}.", enemy.getText());
                        state = State.FIGHTING_ENEMY;
                    }
                }
                break;

            case FIGHTING_ENEMY:
                if (enemy != null && engageEnemy()) {
                    log.info("Enemy defeated, ready to dig.");
                    state = State.DIGGING_FINAL;
                }
                break;

            case DIGGING_FINAL:
                if (prepareToDig()) {
                    log.info("Final dig at coordinate clue location.");
                    state = State.COMPLETED;
                    completeTask(true);
                }
                break;

            case COMPLETED:
                log.info("Coordinate clue task completed.");
                completeTask(true);
                break;

            default:
                log.error("Unknown state: {}", state);
                completeTask(false);
                break;
        }
    }

    private boolean engageEnemy() {
        Rs2NpcModel targetNpc = Microbot.getRs2NpcCache().query().withName(enemy.getText()).nearestOnClientThread();
        if (targetNpc == null) {
            return enemyEngaged;
        }

        boolean dead = Microbot.getClientThread().runOnClientThreadOptional(
                () -> targetNpc.getNpc().isDead()).orElse(false);
        if (dead) {
            return true;
        }

        if (!enemyEngaged && targetNpc.click("Attack")) {
            enemyEngaged = true;
            log.info("Engaging enemy: {}", enemy.getText());
            return false;
        }

        return false;
    }

    private boolean prepareToDig() {
        // v1.0.5 fix: client-thread-safe location read. Called from processGameTick (background executor).
        net.runelite.api.coords.WorldPoint playerLocation = getPlayerLocationSafe();
        if (playerLocation == null) return false;
        if (!isWithinRadius(location, playerLocation, 1)) {
            log.info("Adjusting position to exact location.");
            Rs2Walker.walkFastCanvas(location);
            return false;
        }
        if (!Rs2Inventory.contains("Spade")) {
            log.warn("Spade not found in inventory.");
            completeTask(false);
            return false;
        }
        return Rs2Inventory.interact(ItemID.SPADE, "Dig");
    }

    @Override
    protected void completeTask(boolean success) {
        if (isComplete()) {
            return;
        }
        if (tickTask != null && !tickTask.isDone()) {
            tickTask.cancel(true);
        }
        super.completeTask(success);
        eventBus.unregister(this);
        log.info("Coordinate clue task completed with status: {}", success ? "Success" : "Failure");
    }
}
