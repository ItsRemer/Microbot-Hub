package net.runelite.client.plugins.microbot.cluesolver.cluetask;

import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.cluesolver.ClueSolverPlugin;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportResult;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportService;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;

import java.util.concurrent.CompletableFuture;
import java.util.Optional;

/**
 * Abstract class representing a generic task for solving a clue.
 * Specific tasks should extend this class.
 */
@Slf4j
public abstract class ClueTask implements Runnable {

    private static final int MINIMUM_TELEPORT_SAVINGS = 32;

    protected final Client client;
    protected final ClueScrollPlugin clueScrollPlugin;
    protected final ClueSolverPlugin clueSolverPlugin;

    @Setter
    private CompletableFuture<Boolean> future;  // Future to indicate task completion
    private volatile boolean complete;

    public ClueTask(Client client, ClueScrollPlugin clueScrollPlugin, ClueSolverPlugin clueSolverPlugin) {
        this.client = client;
        this.clueScrollPlugin = clueScrollPlugin;
        this.clueSolverPlugin = clueSolverPlugin;
    }

    @Override
    public void run() {
        try {
            boolean success = executeTask();
            //completeTask(success);
        } catch (Exception e) {
            log.error("Error executing ClueTask: {}", e.getMessage(), e);
            completeTask(false);
        }
    }

    /**
     * Abstract method that specific tasks must implement to define their own task logic.
     * @return true if the task succeeds, false otherwise.
     * @throws Exception if any error occurs during task execution.
     */
    protected abstract boolean executeTask() throws Exception;

    /**
     * Completes the task and sets the result of the future.
     * @param success whether the task completed successfully.
     */
    protected void completeTask(boolean success) {
        complete = true;
        if (future != null && !future.isDone()) {
            future.complete(success);
            log.info("ClueTask completed with status: {}", success ? "Success" : "Failure");
        }
    }

    /**
     * Stops an event-driven clue task when the visible clue changes or the
     * plugin shuts down. Subclasses route completion through their overridden
     * completeTask method, which also unregisters their event subscribers.
     */
    public void cancel() {
        if (!complete) {
            completeTask(false);
        }
    }

    protected boolean isComplete() {
        return complete;
    }

    /**
     * Utility method for subclasses to perform necessary checks or preparations.
     * This can be overridden by subclasses for specific preconditions.
     * @return true if the task can proceed, false otherwise.
     */
    protected boolean preTaskCheck() {
        return client != null && client.getLocalPlayer() != null;
    }

    /**
     * v1.0.3 fix: thread-safe player location read.
     *
     * <p>Subclasses submit {@code processGameTick} to a background executor, so direct
     * {@code client.getLocalPlayer().getWorldLocation()} calls from those code paths throw
     * {@code IllegalStateException: must be called on client thread}. Use this helper instead --
     * it hops to the client thread, reads the location, and returns null if the player isn't available.
     */
    protected WorldPoint getPlayerLocationSafe() {
        return Microbot.getClientThread().runOnClientThreadOptional(() -> {
            if (client == null || client.getLocalPlayer() == null) return null;
            return client.getLocalPlayer().getWorldLocation();
        }).orElse(null);
    }

    /**
     * Uses the nearest learned Near-Reality destination when it saves a
     * meaningful walk. This method blocks and must only be called by a clue
     * worker thread.
     */
    protected boolean teleportCloserTo(WorldPoint target) {
        if (target == null || client == null || client.isClientThread()) {
            return false;
        }

        WorldPoint current = getPlayerLocationSafe();
        Optional<String> destination = NearRealityTeleportService.getNearestDestination(target);
        if (current == null || !destination.isPresent()) {
            return false;
        }

        WorldPoint arrival = NearRealityTeleportService.getArrival(destination.get()).orElse(null);
        if (arrival == null) {
            return false;
        }

        int arrivalDistance = arrival.distanceTo2D(target);
        if (current.getPlane() == target.getPlane()
                && current.distanceTo2D(target) - arrivalDistance < MINIMUM_TELEPORT_SAVINGS) {
            return false;
        }

        NearRealityTeleportResult result =
                NearRealityTeleportService.teleport(destination.get(), 12_000);
        log.info("Clue travel teleport '{}' target={} result={}",
                destination.get(), target, result);
        return result.isSuccess();
    }

    protected boolean travelTo(WorldPoint target) {
        teleportCloserTo(target);
        return !isComplete()
                && !Thread.currentThread().isInterrupted()
                && Rs2Walker.walkTo(target);
    }

    protected boolean travelTo(WorldPoint target, int distance) {
        teleportCloserTo(target);
        return !isComplete()
                && !Thread.currentThread().isInterrupted()
                && Rs2Walker.walkTo(target, distance);
    }
}
