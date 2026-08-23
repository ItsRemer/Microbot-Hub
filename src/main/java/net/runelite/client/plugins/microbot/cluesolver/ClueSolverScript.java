package net.runelite.client.plugins.microbot.cluesolver;

import com.google.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.plugins.cluescrolls.ClueScrollPlugin;
import net.runelite.client.plugins.cluescrolls.clues.*;
import net.runelite.client.plugins.cluescrolls.clues.item.ItemRequirement;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.cluesolver.cluetask.*;
import net.runelite.client.plugins.microbot.cluesolver.util.ReflectionHelper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

@Slf4j
public class ClueSolverScript extends Script {
    private volatile Future<?> currentTask;
    private volatile Future<?> itemRequirementsTask;
    private volatile ClueScroll currentClue;
    private volatile ClueTask activeTask;
    private volatile RequirementHandlerTask activeRequirementTask;
    private final ScheduledExecutorService executorService = Executors.newScheduledThreadPool(3);

    @Inject
    Client client;
    @Inject
    EventBus eventBus;
    @Inject
    ClueScrollPlugin clueScrollPlugin;
    @Inject
    ClueSolverOverlay overlay;
    @Inject
    ClueSolverPlugin clueSolverPlugin;

    // Factory map to link ClueScroll subclasses to ClueTask suppliers
    private final Map<Class<? extends ClueScroll>, Supplier<ClueTask>> taskFactoryMap = new HashMap<>();

    public ClueSolverScript() {
        initializeTaskFactoryMap();
    }

    private void initializeTaskFactoryMap() {
        taskFactoryMap.put(CoordinateClue.class, () -> new CoordinateClueTask(client, (CoordinateClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(EmoteClue.class, () -> new EmoteClueTask(client, (EmoteClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(CrypticClue.class, () -> new CrypticClueTask(client, (CrypticClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(MapClue.class, () -> new MapClueTask(client, (MapClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(FairyRingClue.class, () -> new FairyRingClueTask(client, (FairyRingClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(FaloTheBardClue.class, () -> new FaloTheBardClueTask(client, (FaloTheBardClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(MusicClue.class, () -> new MusicClueTask(client, (MusicClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(SkillChallengeClue.class, () -> new SkillChallengeClueTask(client, (SkillChallengeClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(AnagramClue.class, () -> new AnagramClueTask(client, (AnagramClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(ThreeStepCrypticClue.class, () -> new ThreeStepCrypticClueTask(client, (ThreeStepCrypticClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(HotColdClue.class, () -> new HotColdClueTask(client, (HotColdClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
        taskFactoryMap.put(CipherClue.class, () -> new CipherClueTask(client, (CipherClue) currentClue, clueScrollPlugin, clueSolverPlugin, eventBus, executorService));
    }

    public boolean start() {
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                processClues();
            } catch (Exception e) {
                log.error("Error in main scheduled task", e);
            }
        }, 0, 1, TimeUnit.SECONDS);

        return true;
    }



    private void processClues() {
        if (executorService.isShutdown()) {
            log.warn("Executor service is shut down; skipping task submission.");
            return;
        }

        ClueScroll clue = clueScrollPlugin.getClue();
        if (clue != null && !clue.equals(currentClue)) {
            cancelActiveWork("clue changed");
            currentClue = clue;
            overlay.updateTaskStatus("New Clue Detected: " + clue.getClass().getSimpleName());
            log.info("New Clue Detected: {}", clue.getClass().getSimpleName());

            List<ItemRequirement> requiredItems = determineRequiredItems(clue);
            if (!requiredItems.isEmpty()) {
                RequirementHandlerTask requirementHandlerTask = new RequirementHandlerTask(client, requiredItems, eventBus, clueScrollPlugin, clueSolverPlugin, executorService);
                activeRequirementTask = requirementHandlerTask;

                CompletableFuture<Boolean> requirementFuture = new CompletableFuture<>();
                requirementHandlerTask.setFuture(requirementFuture);

                ClueScroll clueForRequirements = clue;
                requirementFuture.thenAccept(success -> {
                            synchronized (this) {
                                if (activeRequirementTask == requirementHandlerTask) {
                                    activeRequirementTask = null;
                                }
                            }
                            if (Boolean.TRUE.equals(success)) {
                                onRequirementsMet(clueForRequirements);
                            } else if (clueForRequirements.equals(currentClue)) {
                                overlay.updateTaskStatus("Requirement fulfillment failed");
                            }
                        })
                        .exceptionally(ex -> {
                            log.error("Failed to fulfill requirements", ex);
                            overlay.updateTaskStatus("Requirement fulfillment failed");
                            return null;
                        });

                if (!executorService.isShutdown()) {
                   itemRequirementsTask = executorService.submit(requirementHandlerTask);
                }
            } else {
                startClueTask(createClueTaskForClue(clue));
            }
        } else if (clue == null && !hasActiveWork()) {
            currentClue = null;
        } else {
            log.debug("No new clue detected or clue already being processed.");
        }
    }


    private List<ItemRequirement> determineRequiredItems(ClueScroll clue) {
        List<ItemRequirement> requiredItems = new ArrayList<>();

        try {
            Field itemRequirementsField = ReflectionHelper.getFieldFromClassHierarchy(clue.getClass(), "itemRequirements");
            if (itemRequirementsField != null) {
                itemRequirementsField.setAccessible(true);
                ItemRequirement[] clueItemRequirements = (ItemRequirement[]) itemRequirementsField.get(clue);

                if (clueItemRequirements != null) {
                    log.info("Added item requirements via reflection. Number of items: {}", clueItemRequirements.length);
                    for (ItemRequirement req : clueItemRequirements) {
                        if (req != null) {
                            requiredItems.add(req);
                            log.info("Item requirement detected: {}", req);
                        }
                    }
                } else {
                    log.warn("The itemRequirements field is null.");
                }
            } else {
                log.info("The clue does not have an 'itemRequirements' field.");
            }
        } catch (Exception e) {
            log.error("Error determining required items via reflection", e);
        }

        return requiredItems;
    }

    private ClueTask createClueTaskForClue(ClueScroll clue) {
        Supplier<ClueTask> taskSupplier = taskFactoryMap.get(clue.getClass());
        return (taskSupplier != null) ? taskSupplier.get() : null;
    }

    private void onRequirementsMet(ClueScroll clue) {
        if (clue != null && clue.equals(currentClue)) {
            activeRequirementTask = null;
            overlay.updateTaskStatus("Starting clue task...");
            startClueTask(createClueTaskForClue(clue));
        }
    }

    private synchronized void startClueTask(ClueTask task) {
        if (task == null) {
            log.warn("No task found for clue type: {}", currentClue.getClass().getSimpleName());
            return;
        }

        activeTask = task;
        currentTask = executorService.submit(() -> {
            CompletableFuture<Boolean> future = new CompletableFuture<>();
            task.setFuture(future);
            task.run();

            try {
                boolean result = future.get();
                overlay.updateTaskStatus("Clue Task completed: " + (result ? "Success" : "Failed"));
                return result;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (ExecutionException e) {
                log.error("Error executing clue task", e);
                return false;
            } finally {
                synchronized (this) {
                    if (activeTask == task) {
                        activeTask = null;
                    }
                }
            }
        });
    }

    private synchronized boolean hasActiveWork() {
        return activeTask != null
                || activeRequirementTask != null
                || currentTask != null && !currentTask.isDone()
                || itemRequirementsTask != null && !itemRequirementsTask.isDone();
    }

    private synchronized void cancelActiveWork(String reason) {
        if (activeTask != null) {
            log.info("Cancelling active {} because {}.",
                    activeTask.getClass().getSimpleName(), reason);
            activeTask.cancel();
            activeTask = null;
        }
        if (activeRequirementTask != null) {
            activeRequirementTask.cancel();
            activeRequirementTask = null;
        }
        if (currentTask != null && !currentTask.isDone()) {
            currentTask.cancel(true);
        }
        if (itemRequirementsTask != null && !itemRequirementsTask.isDone()) {
            itemRequirementsTask.cancel(true);
        }
    }

    @Override
    public void shutdown() {
        super.shutdown();
        cancelActiveWork("plugin stopped");
        currentClue = null;
        eventBus.unregister(this);

        overlay.updateTaskStatus("Clue Solver Script stopped");
        log.info("Clue Solver Script stopped.");
    }

}
