package net.runelite.client.plugins.microbot.wintertodt;

import net.runelite.api.*;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.breakhandler.BreakHandlerScript;
import net.runelite.client.plugins.microbot.util.antiban.Rs2Antiban;
import net.runelite.client.plugins.microbot.util.antiban.Rs2AntibanSettings;
import net.runelite.client.plugins.microbot.util.antiban.enums.Activity;
import net.runelite.client.plugins.microbot.util.antiban.enums.PlayStyle;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.combat.Rs2Combat;
import net.runelite.client.plugins.microbot.util.equipment.Rs2Equipment;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.keyboard.Rs2Keyboard;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;
import net.runelite.client.plugins.microbot.wintertodt.enums.State;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.runelite.api.Constants.GAME_TICK_LENGTH;
import static net.runelite.api.ObjectID.BRAZIER_29312;
import static net.runelite.api.ObjectID.BURNING_BRAZIER_29314;
import static net.runelite.client.plugins.microbot.util.player.Rs2Player.eatAt;


/**
 * 27/04/2024 - Reworking the MWintertodtScript.java
 */

public class MWintertodtScript extends Script {

    public static State state = State.BANKING;
    public static boolean resetActions = false;
    static MWintertodtConfig config;
    static MWintertodtPlugin plugin;
    private static boolean lockState = false;
    final WorldPoint BOSS_ROOM = new WorldPoint(1630, 3982, 0);
    private static final WorldPoint EAST_CRATE_LOCATION = new WorldPoint(1634, 3982, 0);
    private static final WorldPoint EAST_SPROUTING_ROOTS = new WorldPoint(1635, 3978, 0);
    private static final WorldPoint WEST_CRATE_LOCATION = new WorldPoint(1626, 3982, 0);
    private static final WorldPoint WEST_SPROUTING_ROOTS = new WorldPoint(1625, 3978, 0);
    private static final int POTION_CRATE_OBJECT_ID = 29320;
    String axe = "";
    int wintertodtHp = -1;
    private Rs2TileObjectModel brazierModel;
    private boolean brumaPickingCancelled = false;
    private volatile long manualWalkDiagnosticPauseUntil = 0L;
    boolean init = false;

    private static void changeState(State scriptState) {
        changeState(scriptState, false);
    }

    private static void changeState(State scriptState, boolean lock) {
        if (state == scriptState || lockState) return;
        System.out.println("Changing current script state from: " + state + " to " + scriptState);
        state = scriptState;
        Microbot.status = "Wintertodt: " + scriptState.toString().replace('_', ' ');
        resetActions = true;
        setLockState(scriptState, lock);
        lockState = lock;
    }

    private static void setLockState(State state, boolean lock) {
        if (lockState == lock) return;
        lockState = lock;
        System.out.println("State " + state.toString() + " has set lockState to " + lockState);
    }

    private static boolean shouldFletchRoots() {
        if (!config.fletchRoots()) return false;
        if (!Rs2Inventory.hasItem(ItemID.BRUMA_ROOT)) {
            setLockState(State.FLETCH_LOGS, false);
            return false;
        }
        changeState(State.FLETCH_LOGS, true);
        return true;
    }

    public static void onHitsplatApplied(HitsplatApplied hitsplatApplied) {
        Actor actor = hitsplatApplied.getActor();

        if (actor != Microbot.getClient().getLocalPlayer()) {
            return;
        }

        resetActions = true;

    }

    public boolean run(MWintertodtConfig config, MWintertodtPlugin plugin) {
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (!Microbot.isLoggedIn()) {
                    init = false;
                    return;
                }
                if (!super.run()) return;
                if (System.currentTimeMillis() < manualWalkDiagnosticPauseUntil) return;
                if (Rs2AntibanSettings.actionCooldownActive) return;

                long startTime = System.currentTimeMillis();

                if (!init) {
                    Microbot.log("Script starting...");
                    MWintertodtScript.config = config;
                    MWintertodtScript.plugin = plugin;
                    Rs2Antiban.resetAntibanSettings();
                    Rs2Antiban.antibanSetupTemplates.applyGeneralBasicSetup();
                    Rs2Antiban.setActivity(Activity.GENERAL_WOODCUTTING);
                    Rs2Antiban.setPlayStyle(PlayStyle.EXTREME_AGGRESSIVE);
                    brumaPickingCancelled = false;
                    state = State.BANKING;
                    sleep(2000);
                    Microbot.log("Validating inventory...");
                    if (config.axeInInventory()) {
                        if (!Rs2Inventory.hasItem("axe")) {
                            Microbot.showMessage("It seems that you selected axeInInventory option but no axe was found in your inventory.");
                            sleep(5000);
                            return;
                        }
                        axe = Rs2Inventory.get("axe").getName();
                    } else if (!Rs2Equipment.isWearing("axe")) {
                        if (Rs2Inventory.hasItem("axe")) {
                            Rs2Inventory.wear("axe");
                            sleepUntil(() -> Rs2Equipment.isWearing("axe"));
                            return;
                        }
                        Microbot.showMessage("Please wear an axe OR If you'd like to have an axe in your inventory, you can enable the setting 'Axe In Inventory'.");
                        sleep(5000);
                        return;
                    }
                    init = true;
                }

                boolean wintertodtRespawning = Rs2Widget.hasWidget("returns in");
                boolean isWintertodtAlive = Rs2Widget.hasWidget("Wintertodt's Energy");
                brazierModel = Microbot.getRs2TileObjectCache().query().withId(BRAZIER_29312)
                        .where(o -> o.getWorldLocation().equals(config.brazierLocation().getOBJECT_BRAZIER_LOCATION())).nearest();
                Rs2TileObjectModel brokenBrazierModel = Microbot.getRs2TileObjectCache().query().withId(ObjectID.BRAZIER_29313)
                        .where(o -> o.getWorldLocation().equals(config.brazierLocation().getOBJECT_BRAZIER_LOCATION())).nearest();
                Rs2TileObjectModel fireBrazierModel = Microbot.getRs2TileObjectCache().query().withId(ObjectID.BURNING_BRAZIER_29314)
                        .where(o -> o.getWorldLocation().equals(config.brazierLocation().getOBJECT_BRAZIER_LOCATION())).nearest();
                boolean playerIsLowWarmth = getWarmthLevel() < config.warmthTreshhold();
                boolean needBanking = !usesRejuvenationPotions()
                        && (!Rs2Inventory.hasItemAmount(config.food().getName(), config.minFood(), false, false)
                        && playerIsLowWarmth || !Rs2Inventory.hasItemAmount(config.food().getName(), config.minFood(), false, false)
                        && !isWintertodtAlive);
                Widget wintertodtHealthbar = Rs2Widget.getWidget(396, 26);

                if (wintertodtHealthbar != null && isWintertodtAlive) {
                    String widgetText = wintertodtHealthbar.getText();
                    wintertodtHp = Integer.parseInt(widgetText.split("\\D+")[1]);
                } else {
                    wintertodtHp = -1;
                }

                if (Rs2Widget.hasWidget("Leave and lose all progress")) {
                    Rs2Keyboard.typeString("1");
                    sleep(1600, 2000);
                    return;
                }

                dropUnnecessaryItems();
                boolean soloPriority = handleSoloPriorities();
                if (!soloPriority) {
                    shouldLightBrazier(isWintertodtAlive, needBanking, fireBrazierModel, brazierModel);
                    shouldBank(needBanking);
                    shouldEat();
                }
                dodgeOrbDamage();

                if (!soloPriority && !needBanking) {
                    if (!isWintertodtAlive) {
                        if (state != State.ENTER_ROOM && state != State.WAITING && state != State.BANKING) {
                            setLockState(State.GLOBAL, false);
                            changeState(State.WAITING);
                        }
                    } else {
                        handleMainLoop();
                    }
                } else {
                    if (!soloPriority) {
                        setLockState(State.BANKING, false);
                    }
                }

                if (soloPriority && state != State.MAKE_POTIONS && state != State.HELP_PYROMANCER) {
                    return;
                }

                switch (state) {
                    case BANKING:
                        if (!handleBankLogic(config)) return;
                        if (BreakHandlerScript.isLockState())
                            BreakHandlerScript.setLockState(false);

                        if (Rs2Player.isFullHealth() && Rs2Inventory.hasItemAmount(config.food().getName(), config.foodAmount(), false, true)) {
                            MWintertodtScript.plugin.setTimesBanked(plugin.getTimesBanked() + 1);
                            if (Rs2Antiban.takeMicroBreakByChance() || BreakHandlerScript.isBreakActive())
                                break;
                            changeState(State.ENTER_ROOM);
                        }
                        break;
                    case ENTER_ROOM:
                        if (!BreakHandlerScript.isLockState() && !BreakHandlerScript.isBreakActive())
                            BreakHandlerScript.setLockState(true);
                        if (!wintertodtRespawning && !isWintertodtAlive) {
                            Rs2Walker.walkTo(BOSS_ROOM, 12);
                        } else {
                            state = State.WAITING;
                        }
                        break;


                    case WAITING:
                        walkToBrazier();
                        shouldLightBrazier(isWintertodtAlive, needBanking, fireBrazierModel, brazierModel);
                        break;
                    case LIGHT_BRAZIER:
                        if (brazierModel != null && !Rs2Player.isAnimating()) {
                            if (brazierModel.click("light")) {
                                sleepGaussian(600, 150);
                            }
                            return;
                        }
                        break;
                    case CHOP_ROOTS:
                        if (Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.DRAGON_AXE) || Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.DRAGON_AXE_2H) || Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.CRYSTAL_AXE) ||
                            Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.CRYSTAL_AXE_2H) || Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.INFERNAL_AXE) ||
                            Rs2Equipment.isWearing(net.runelite.api.gameval.ItemID.TRAILBLAZER_AXE)) {
                            Rs2Combat.setSpecState(true, 1000);
                        }
                        if (!Rs2Player.isAnimating()) {
                            Microbot.getRs2TileObjectCache().query().interact(ObjectID.BRUMA_ROOTS, "Chop");
                            sleepUntil(Rs2Player::isAnimating, 2000);
                            resetActions = false;
                            Rs2Antiban.actionCooldown();
                        }
                        break;
                    case FLETCH_LOGS:
                        if (Rs2Player.getAnimation() != AnimationID.FLETCHING_BOW_CUTTING || resetActions) {
                            Rs2ItemModel knife = Rs2Inventory.get("knife");
                            if (knife == null) {
                                Microbot.log("Cannot fletch bruma roots: knife not found");
                                break;
                            }

                            int rootsBefore = Rs2Inventory.count(ItemID.BRUMA_ROOT);
                            int kindlingBefore = Rs2Inventory.count(ItemID.BRUMA_KINDLING);
                            if (Rs2Inventory.combineClosest(ItemID.KNIFE, ItemID.BRUMA_ROOT)) {
                                Microbot.log("Fletching bruma roots in place");
                                sleepUntil(() -> Rs2Player.getAnimation() == AnimationID.FLETCHING_BOW_CUTTING
                                        || Rs2Inventory.count(ItemID.BRUMA_ROOT) < rootsBefore
                                        || Rs2Inventory.count(ItemID.BRUMA_KINDLING) > kindlingBefore, 2500);
                                resetActions = false;
                                Rs2Antiban.actionCooldown();
                            }
                        }
                        break;
                    case BURN_LOGS:
                        if (!Microbot.isGainingExp || resetActions) {
                            if (brokenBrazierModel != null && config.fixBrazier()) {
                                if (brokenBrazierModel.click("fix")) {
                                    Microbot.log("Fixing brazier");
                                    sleepUntil(() -> Microbot.getRs2TileObjectCache().query()
                                            .withId(ObjectID.BRAZIER_29313)
                                            .where(o -> o.getWorldLocation().equals(config.brazierLocation()
                                                    .getOBJECT_BRAZIER_LOCATION())).nearest() == null, 8000);
                                }
                                return;
                            }

                            if (fireBrazierModel == null) {
                                if (brazierModel != null && config.relightBrazier()
                                        && brazierModel.click("light")) {
                                    Microbot.log("Lighting brazier");
                                    sleepUntil(() -> Microbot.getRs2TileObjectCache().query()
                                            .withId(ObjectID.BURNING_BRAZIER_29314)
                                            .where(o -> o.getWorldLocation().equals(config.brazierLocation()
                                                    .getOBJECT_BRAZIER_LOCATION())).nearest() != null, 8000);
                                }
                                return;
                            }

                            if (hasItemsToBurn()) {
                                int fuelBefore = Rs2Inventory.count(ItemID.BRUMA_KINDLING)
                                        + Rs2Inventory.count(ItemID.BRUMA_ROOT);
                                if (fireBrazierModel.click("feed")) {
                                    Microbot.log("Feeding brazier");
                                    resetActions = false;
                                    sleepUntil(() -> Rs2Inventory.count(ItemID.BRUMA_KINDLING)
                                            + Rs2Inventory.count(ItemID.BRUMA_ROOT) < fuelBefore
                                            || Microbot.isGainingExp, 8000);
                                    Rs2Antiban.actionCooldown();
                                }
                            }
                        }
                        break;
                    case MAKE_POTIONS:
                        handleMakePotionsState();
                        break;
                    case HELP_PYROMANCER:
                        handleHelpPyromancerState();
                        break;
                }

                long endTime = System.currentTimeMillis();
                long totalTime = endTime - startTime;
                System.out.println("Total time for loop " + totalTime);

            } catch (AssertionError | LinkageError ex) {
                Microbot.log("Wintertodt loop recovered from "
                        + ex.getClass().getSimpleName() + ": " + ex.getMessage());
                ex.printStackTrace();
            } catch (Exception ex) {
                Microbot.log(ex.getMessage());
                ex.printStackTrace();
            }
        }, 0, 100, TimeUnit.MILLISECONDS);
        return true;
    }

    private void handleMainLoop() {
        if (isWintertodtAlmostDead()) {
            setLockState(State.BURN_LOGS, false);
            if (shouldBurnLogs()) {
            }
        } else {
            if (shouldChopRoots()) return;
            if (shouldFletchRoots()) return;
            if (shouldBurnLogs()) {
            }
        }
    }

    private boolean shouldBurnLogs() {
        if (!hasItemsToBurn()) {
            setLockState(State.BURN_LOGS, false);
            return false;
        }
        changeState(State.BURN_LOGS, true);
        return true;
    }

    private boolean shouldEat() {
        if (getWarmthLevel() <= config.eatAtWarmthLevel()) {
            if (usesRejuvenationPotions()) {
                Rs2ItemModel rejuvenationPotion = getRejuvenationPotion();
                if (rejuvenationPotion == null) {
                    return false;
                }
                int dosesBefore = getRejuvenationPotionDoses();
                int warmthBefore = getWarmthLevel();
                if (!Rs2Inventory.interact(rejuvenationPotion, "Drink")) {
                    return false;
                }
                boolean consumed = sleepUntil(() -> getRejuvenationPotionDoses() < dosesBefore
                        || getWarmthLevel() > warmthBefore, 2500);
                if (consumed) {
                    plugin.setFoodConsumed(plugin.getFoodConsumed() + 1);
                }
                resetActions = true;
                return true;
            }
            Rs2Player.useFood();
            sleepGaussian(600, 150);
            plugin.setFoodConsumed(plugin.getFoodConsumed() + 1);
            Rs2Inventory.dropAll("jug");
            resetActions = true;
            return true;
        }
        return false;
    }

    private boolean handleSoloPriorities() {
        if (!usesRejuvenationPotions()) {
            return false;
        }

        if (getRejuvenationPotionCount() > 0 && shouldEat()) {
            return true;
        }

        if (state == State.MAKE_POTIONS) {
            return true;
        }

        if (getRejuvenationPotionCount() == 0) {
            setLockState(State.GLOBAL, false);
            changeState(State.MAKE_POTIONS, true);
            Microbot.log("Solo mode: rejuvenation potions depleted; making " + getPotionRestockCount());
            return true;
        }

        if (state == State.HELP_PYROMANCER) {
            return true;
        }

        if (!config.helpPyromancer()) {
            return false;
        }

        if (getIncapacitatedPyromancer() != null) {
            setLockState(State.GLOBAL, false);
            changeState(State.HELP_PYROMANCER, true);
            return true;
        }

        return false;
    }

    private boolean usesRejuvenationPotions() {
        return config.rejuvenationPotions() || config.soloMode();
    }

    private int getPotionRestockCount() {
        return Math.max(1, Math.min(10, config.potionRestockCount()));
    }

    private int getRejuvenationPotionCount() {
        return Rs2Inventory.count(ItemID.REJUVENATION_POTION_4)
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_3)
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_2)
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_1);
    }

    private int getRejuvenationPotionDoses() {
        return Rs2Inventory.count(ItemID.REJUVENATION_POTION_4) * 4
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_3) * 3
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_2) * 2
                + Rs2Inventory.count(ItemID.REJUVENATION_POTION_1);
    }

    private Rs2ItemModel getRejuvenationPotion() {
        Rs2ItemModel potion = Rs2Inventory.get(ItemID.REJUVENATION_POTION_1);
        if (potion == null) potion = Rs2Inventory.get(ItemID.REJUVENATION_POTION_2);
        if (potion == null) potion = Rs2Inventory.get(ItemID.REJUVENATION_POTION_3);
        if (potion == null) potion = Rs2Inventory.get(ItemID.REJUVENATION_POTION_4);
        return potion;
    }

    private Rs2NpcModel getIncapacitatedPyromancer() {
        WorldPoint brazier = config.brazierLocation().getOBJECT_BRAZIER_LOCATION();
        return Microbot.getRs2NpcCache().query()
                .withId(NpcID.INCAPACITATED_PYROMANCER)
                .where(npc -> npc.getWorldLocation() != null
                        && npc.getWorldLocation().distanceTo(brazier) <= 6)
                .nearest();
    }

    private void handleHelpPyromancerState() {
        Rs2NpcModel pyromancer = getIncapacitatedPyromancer();
        if (pyromancer == null) {
            finishSoloPriority(State.HELP_PYROMANCER, "Pyromancer is active again");
            return;
        }

        Rs2ItemModel potion = getRejuvenationPotion();
        if (potion == null) {
            setLockState(State.HELP_PYROMANCER, false);
            changeState(State.MAKE_POTIONS, true);
            return;
        }

        int dosesBefore = getRejuvenationPotionDoses();
        if (pyromancer.click("Help")) {
            Microbot.log("Solo mode: clicked Help on incapacitated pyromancer"
                    + " (direct NPC interaction; client will approach automatically)");
            sleepUntil(() -> getIncapacitatedPyromancer() == null
                    || getRejuvenationPotionDoses() < dosesBefore, 12000);
        }
    }

    private void handleMakePotionsState() {
        int target = getPotionRestockCount();
        int finished = getRejuvenationPotionCount();
        int herbs = Rs2Inventory.count(ItemID.BRUMA_HERB);
        if (finished >= target) {
            if (herbs > 0) {
                if (!brumaPickingCancelled && cancelBrumaHerbPickingWithCrate()) {
                    return;
                }
                int herbsBefore = herbs;
                if (Rs2Inventory.drop(ItemID.BRUMA_HERB)) {
                    sleepUntil(() -> Rs2Inventory.count(ItemID.BRUMA_HERB) < herbsBefore, 1500);
                }
                return;
            }
            finishSoloPriority(State.MAKE_POTIONS,
                    "Solo mode: potion restock complete (" + finished + ")");
            return;
        }

        int unfinished = Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF);
        int unfinishedNeeded = target - finished;

        if (unfinished > unfinishedNeeded) {
            int unfinishedBefore = unfinished;
            if (Rs2Inventory.drop(ItemID.REJUVENATION_POTION_UNF)) {
                Microbot.log("Solo mode: discarding surplus unfinished potion ("
                        + (unfinished - 1) + "/" + unfinishedNeeded + ")");
                sleepUntil(() -> Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF)
                        < unfinishedBefore, 1500);
            }
            return;
        }

        if (unfinished > herbs) {
            int herbsNeeded = unfinished - herbs;
            if (!ensurePotionSpace(herbsNeeded)) {
                return;
            }

            WorldPoint rootsLocation = getSproutingRootsLocation();
            if (Rs2Player.getWorldLocation().distanceTo(rootsLocation) > 5) {
                Rs2Walker.walkTo(rootsLocation, 2);
                return;
            }

            Rs2TileObjectModel roots = Microbot.getRs2TileObjectCache().query()
                    .withId(ObjectID.SPROUTING_ROOTS)
                    .where(o -> o.getWorldLocation().distanceTo(rootsLocation) <= 2)
                    .nearest();
            if (roots != null) {
                if (roots.click("Pick")) {
                    brumaPickingCancelled = false;
                    Microbot.log("Solo mode: picking bruma herbs until " + unfinished + "/" + unfinished);
                    sleepUntil(() -> Rs2Inventory.count(ItemID.BRUMA_HERB) >= unfinished, 12000);
                    if (Rs2Inventory.count(ItemID.BRUMA_HERB) >= unfinished) {
                        cancelBrumaHerbPickingWithCrate();
                    }
                }
            }
            return;
        }

        if (unfinished > 0) {
            if (!brumaPickingCancelled && cancelBrumaHerbPickingWithCrate()) {
                return;
            }

            if (herbs > unfinished) {
                int herbsBefore = herbs;
                if (Rs2Inventory.drop(ItemID.BRUMA_HERB)) {
                    Microbot.log("Solo mode: discarding excess bruma herb ("
                            + (herbs - 1) + "/" + unfinished + ")");
                    sleepUntil(() -> Rs2Inventory.count(ItemID.BRUMA_HERB) < herbsBefore, 1500);
                }
                return;
            }

            int unfinishedBefore = unfinished;
            if (Rs2Inventory.combineClosest(ItemID.REJUVENATION_POTION_UNF, ItemID.BRUMA_HERB)) {
                Microbot.log("Solo mode: mixing rejuvenation potions");
                sleepUntil(() -> Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF) < unfinishedBefore, 4000);
            }
            return;
        }

        int missing = target - finished;
        int batch = missing >= 10 ? 10 : missing >= 5 ? 5 : 1;
        int futureUnfinished = unfinished + batch;
        int herbSlotsNeeded = Math.max(0, futureUnfinished - herbs);
        if (!ensurePotionSpace(batch + herbSlotsNeeded)) {
            return;
        }

        WorldPoint crateLocation = getPotionCrateLocation();
        if (Rs2Player.getWorldLocation().distanceTo(crateLocation) > 5) {
            Rs2Walker.walkTo(crateLocation, 2);
            return;
        }

        Rs2TileObjectModel crate = Microbot.getRs2TileObjectCache().query()
                .withId(POTION_CRATE_OBJECT_ID)
                .where(o -> o.getWorldLocation().distanceTo(crateLocation) <= 2)
                .nearest();
        if (crate == null) {
            return;
        }

        String action = batch == 10 ? "Take-10 concoctions"
                : batch == 5 ? "Take-5 concoctions" : "Take-concoction";
        int unfinishedBefore = unfinished;
        if (crate.click(action)) {
            brumaPickingCancelled = false;
            Microbot.log("Solo mode: taking " + batch + " unfinished concoction" + (batch == 1 ? "" : "s"));
            sleepUntil(() -> Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF) > unfinishedBefore, 3000);
        }
    }

    /**
     * Near-Reality's sprouting roots keep harvesting until another server-side
     * interaction replaces them. Movement clicks are unreliable in this fork,
     * while the nearby concoction crate's object interaction is mapped and known
     * to work. Any extra unfinished potion obtained here is trimmed above.
     */
    private boolean cancelBrumaHerbPickingWithCrate() {
        WorldPoint crateLocation = getPotionCrateLocation();
        Rs2TileObjectModel crate = Microbot.getRs2TileObjectCache().query()
                .withId(POTION_CRATE_OBJECT_ID)
                .where(o -> o.getWorldLocation().distanceTo(crateLocation) <= 2)
                .nearest();
        if (crate == null) {
            Microbot.log("Solo mode: cannot stop bruma picking; concoction crate not found");
            return false;
        }

        int unfinishedBefore = Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF);
        if (!crate.click("Take-concoction")) {
            return false;
        }

        brumaPickingCancelled = true;
        Microbot.log("Solo mode: stopping bruma herb picking with concoction crate");
        sleepUntil(() -> Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF) > unfinishedBefore
                || Rs2Player.getWorldLocation().distanceTo(getSproutingRootsLocation()) > 2, 3000);
        sleep(GAME_TICK_LENGTH);
        return true;
    }

    void pauseForManualWalkDiagnostic() {
        manualWalkDiagnosticPauseUntil = System.currentTimeMillis() + 6000L;
    }

    private boolean ensurePotionSpace(int requiredSlots) {
        if (Rs2Inventory.getEmptySlots() >= requiredSlots) {
            return true;
        }

        int emptySlotsBefore = Rs2Inventory.getEmptySlots();
        int disposableItem = Rs2Inventory.hasItem(ItemID.BRUMA_ROOT)
                ? ItemID.BRUMA_ROOT : ItemID.BRUMA_KINDLING;
        if (!Rs2Inventory.hasItem(disposableItem)) {
            Microbot.log("Solo mode: need " + requiredSlots
                    + " free inventory slots to make potions");
            return false;
        }

        if (Rs2Inventory.drop(disposableItem)) {
            sleepUntil(() -> Rs2Inventory.getEmptySlots() > emptySlotsBefore, 1500);
        }
        return false;
    }

    private WorldPoint getPotionCrateLocation() {
        return isUsingWestBrazier() ? WEST_CRATE_LOCATION : EAST_CRATE_LOCATION;
    }

    private WorldPoint getSproutingRootsLocation() {
        return isUsingWestBrazier() ? WEST_SPROUTING_ROOTS : EAST_SPROUTING_ROOTS;
    }

    private boolean isUsingWestBrazier() {
        return config.brazierLocation().getOBJECT_BRAZIER_LOCATION().getX() < 1630;
    }

    private void finishSoloPriority(State completedState, String message) {
        setLockState(completedState, false);
        changeState(State.WAITING);
        Microbot.status = message;
        resetActions = true;
        Microbot.log(message);
    }

    /**
     * Reconcile the potion state on the client game-tick thread. Potion mixing
     * continues server-side after the initial item-on-item action, so the
     * scheduled script can miss the final inventory transition if its loop is
     * interrupted while the batch is processing.
     */
    void reconcileCompletedPotionRestock() {
        if (state != State.MAKE_POTIONS || config == null) {
            return;
        }

        int finished = getRejuvenationPotionCount();
        if (finished < getPotionRestockCount()
                || Rs2Inventory.count(ItemID.REJUVENATION_POTION_UNF) > 0
                || Rs2Inventory.count(ItemID.BRUMA_HERB) > 0) {
            return;
        }

        finishSoloPriority(State.MAKE_POTIONS,
                "Solo mode: potion restock complete (" + finished + ")");
    }

    private boolean shouldBank(boolean needBanking) {
        if (!needBanking) return false;
        changeState(State.BANKING);
        return true;
    }

    private boolean shouldChopRoots() {
        if (Rs2Inventory.isFull()) {
            if (state == State.CHOP_ROOTS) {
                setLockState(State.CHOP_ROOTS, false);
            }
            return false;
        }
        if (hasItemsToBurn()) return false;
        changeState(State.CHOP_ROOTS, true);
        return true;
    }

    private boolean shouldLightBrazier(boolean isWintertodtAlive, boolean needBanking, Rs2TileObjectModel fireBrazier, Rs2TileObjectModel brazier) {
        if (!isWintertodtAlive) return false;
        if (needBanking) return false;
        if (state == State.CHOP_ROOTS) return false;// we are most likely to far from the brazier to light it in time

        if (brazier == null || fireBrazier != null) {
            setLockState(State.LIGHT_BRAZIER, false);
            return false;
        }

        changeState(State.LIGHT_BRAZIER, true);
        return true;
    }

    private boolean isWintertodtAlmostDead() {
        return wintertodtHp > 0 && wintertodtHp < 15;
    }

    private boolean hasItemsToBurn() {
        return Rs2Inventory.hasItem(ItemID.BRUMA_KINDLING) || Rs2Inventory.hasItem(ItemID.BRUMA_ROOT);
    }

    private void dropUnnecessaryItems() {
        if (!config.fletchRoots() && Rs2Inventory.hasItem(ItemID.KNIFE)) {
            Rs2Inventory.drop(ItemID.KNIFE);
        }
        if (!config.fixBrazier() && Rs2Inventory.hasItem(ItemID.HAMMER)) {
            Rs2Inventory.drop(ItemID.HAMMER);
        }
        if (Rs2Equipment.isWearing(ItemID.BRUMA_TORCH, ItemID.BRUMA_TORCH_OFFHAND) && Rs2Inventory.hasItem(ItemID.TINDERBOX)) {
            Rs2Inventory.drop(ItemID.TINDERBOX);
        }
    }

    @Override
    public void shutdown() {
        Rs2Antiban.resetAntibanSettings();
        super.shutdown();
    }

    private void walkToBrazier() {
        if (Rs2Player.getWorldLocation().distanceTo(config.brazierLocation().getBRAZIER_LOCATION()) > 6) {
            Rs2Walker.walkTo(config.brazierLocation().getBRAZIER_LOCATION(), 2);
        } else if (!Rs2Player.getWorldLocation().equals(config.brazierLocation().getBRAZIER_LOCATION())) {
            Rs2Walker.walkFastCanvas(config.brazierLocation().getBRAZIER_LOCATION());
            sleep(GAME_TICK_LENGTH);
//            if (Rs2Player.getWorldLocation().distanceTo(config.brazierLocation().getBRAZIER_LOCATION()) > 4) {
//                Rs2Player.waitForWalking();
//            } else {
//                //sleep(3000);
//            }
        } else if (Rs2Player.getWorldLocation().equals(config.brazierLocation().getBRAZIER_LOCATION()) && state == State.WAITING) {
            if (brazierModel != null && brazierModel.getClickbox() != null) {
                Microbot.getMouse().move(brazierModel.getClickbox().getBounds());
            }
        }
    }

    private void dodgeOrbDamage() {
        for (GraphicsObject graphicsObject : Microbot.getClient().getGraphicsObjects()) {
            if (!resetActions && graphicsObject.getId() == 502
                    && WorldPoint.fromLocalInstance(Microbot.getClient(),
                    graphicsObject.getLocation()).distanceTo(Rs2Player.getWorldLocation()) == 1) {
                //walk south
                List<Rs2TileObjectModel> gameObjects = Microbot.getRs2TileObjectCache().query().within(5).toList();
                // we only need to dodge if there are 2 or more snow fall objects
                if (gameObjects.size() > 2) {
                    Rs2Walker.walkFastCanvas(new WorldPoint(Rs2Player.getWorldLocation().getX(), Rs2Player.getWorldLocation().getY() - 1, Rs2Player.getWorldLocation().getPlane()));
                    Rs2Player.waitForWalking(1000);
                    resetActions = true;
                }

            }
        }
    }

    private boolean handleBankLogic(MWintertodtConfig config) {
        if (usesRejuvenationPotions()) {
            setLockState(State.BANKING, false);
            changeState(State.MAKE_POTIONS, true);
            return true;
        }
        if (!Rs2Player.isFullHealth() && Rs2Inventory.hasItem(config.food().getName(), false)) {
            eatAt(99);
            return true;
        }
        if (Rs2Inventory.hasItemAmount(config.food().getName(), config.foodAmount())) {
            state = State.ENTER_ROOM;
            return true;
        }
        WorldPoint bankLocation = new WorldPoint(1640, 3944, 0);
        if (Rs2Player.getWorldLocation().distanceTo(bankLocation) > 6) {
            Rs2Walker.walkTo(bankLocation);
            Rs2Player.waitForWalking();
        }
        Rs2Bank.openBank();
        if (!Rs2Bank.isOpen()) return true;
        Rs2Bank.depositAllExcept("hammer", "tinderbox", "knife", config.food().getName(), axe);
        int foodCount = Rs2Inventory.getInventoryFood().size();
        if (config.fixBrazier() && !Rs2Inventory.hasItem("hammer")) {
            Rs2Bank.withdrawDeficit("hammer", 1);
        }
        if (!Rs2Equipment.isWearing(ItemID.BRUMA_TORCH, ItemID.BRUMA_TORCH_OFFHAND)) {
            Rs2Bank.withdrawDeficit("tinderbox", 1, true);
        }
        if (config.fletchRoots()) {
            Rs2Bank.withdrawDeficit("knife", 1, true);
        }
        if (config.axeInInventory()) {
            Rs2Bank.withdrawDeficit(axe, 1);
        }
        if (!Rs2Bank.hasBankItem(config.food().getName(), config.foodAmount(), true)) {
            Microbot.showMessage("Insufficient food supply");
            Microbot.pauseAllScripts.compareAndSet(false, true);
            return true;
        }
        Rs2Bank.withdrawX(config.food().getId(), config.foodAmount() - foodCount);
        return sleepUntilTrue(() -> Rs2Inventory.hasItemAmount(config.food().getName(), config.foodAmount(), false, true), 100, 5000);
    }

    public int getWarmthLevel() {
        String warmthWidgetText = Rs2Widget.getChildWidgetText(396, 20);

        if (warmthWidgetText == null || warmthWidgetText.isEmpty()) {
            Microbot.log("No Warmth Level Found");
            return 100; // Default value if text not found
        }

        // Pattern to match digits before the % character
        Pattern pattern = Pattern.compile("(\\d+)%");
        Matcher matcher = pattern.matcher(warmthWidgetText);

        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }

        // Fallback pattern to match any digits if first pattern fails
        Pattern fallbackPattern = Pattern.compile("\\d+");
        Matcher fallbackMatcher = fallbackPattern.matcher(warmthWidgetText);

        if (fallbackMatcher.find()) {
            return Integer.parseInt(fallbackMatcher.group());
        }
        Microbot.log("No Warmth Level Found");
        return 100;
    }
}
