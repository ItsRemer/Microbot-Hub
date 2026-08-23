package net.runelite.client.plugins.microbot.moonsofperil.handlers;

import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ObjectComposition;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;
import net.runelite.client.plugins.microbot.breakhandler.BreakHandlerScript;
import net.runelite.client.plugins.microbot.moonsofperil.enums.State;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.misc.Rs2UiHelper;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.moonsofperil.MoonsOfPerilConfig;

import java.util.Comparator;
import java.util.List;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

public class ResupplyHandler implements BaseHandler {

    private static final int NR_TRAP_MARKER_WEST = 52994;
    private static final int NR_TRAP_MARKER_CENTRE = 52995;
    private static final int NR_TRAP_MARKER_EAST = 52996;

    private final int minMoonlightPotions;
    private final int minCookedLizards;
    private final int potionBatchSize;
    private final WorldPoint supplyLocation = new WorldPoint(1374, 9710, 0);
    private final WorldPoint lizardHuntingLocation = new WorldPoint(1378, 9683, 0);
    private final boolean debugLogging;

    public ResupplyHandler(MoonsOfPerilConfig cfg) {
        this.minMoonlightPotions = cfg.moonlightPotionsMinimum();
        this.minCookedLizards    = cfg.cookedLizardMinimum();
        this.potionBatchSize     = cfg.moonlightPotionsQuantum();
        this.debugLogging = cfg.debugLogging();
    }

    @Override
    public boolean validate() {
        return checkSupplies(minMoonlightPotions, minCookedLizards);
    }

    @Override
    public State execute() {
        BreakHandlerScript.setLockState(true);
        try {
            walkToSupplies();
            makeMoonlightPotions(potionBatchSize);
            obtainLizards();
            BossHandler.rechargeRunEnergy();
        } finally {
            BreakHandlerScript.setLockState(false);
        }
        return State.IDLE;
    }

    private boolean checkSupplies(int moonlightPotionMinimum, int cookedLizardMinimum) {
        if ((countMoonlightPotions() < moonlightPotionMinimum)
                || (liveInventoryCount(ItemID.COOKED_LIZARD) < cookedLizardMinimum)) {
            return true;
        } else {
            if (debugLogging) {Microbot.log("No need to resupply right now.");}
        }
        return false;
    }

    private void walkToSupplies() {
        if (debugLogging) {Microbot.log("Attempting to walk to supply area 1");}
        Rs2Walker.walkWithState(supplyLocation, 0);
        if (debugLogging) {Microbot.log("Arrived at supply area 1");}
    }

    private void makeMoonlightPotions(int moonlightPotionsQuantum) {
        if (debugLogging) {Microbot.log("Need a total of " + moonlightPotionsQuantum + " Moonlight potions");}
        cleanupPotionIngredients();
        int amountToCreate = checkPotionQuantum(moonlightPotionsQuantum);
        if (debugLogging) {Microbot.log("Need to create " + amountToCreate + " Moonlight potions");}

        if (amountToCreate <= 0 || Rs2Player.distanceTo(supplyLocation) > 10) {
            return;
        }

        int supplyAttempts = 0;
        while ((liveInventoryCount(ItemID.VIAL_WATER) < amountToCreate
                || liveInventoryCount(ItemID.PESTLE_AND_MORTAR) == 0)
                && supplyAttempts++ < 4
                && !Rs2Inventory.isFull()) {
            if (debugLogging) {Microbot.log("Taking Herblore supplies from supply crate");}
            Microbot.getRs2TileObjectCache().query().interact(
                    ObjectID.PMOON_SUPPLY_CRATE, "Take-from Herblore");
            sleepUntil(() -> liveInventoryCount(ItemID.VIAL_WATER) >= amountToCreate
                    && liveInventoryCount(ItemID.PESTLE_AND_MORTAR) > 0, 3_000);
        }

        if (liveInventoryCount(ItemID.VIAL_WATER) < amountToCreate
                || liveInventoryCount(ItemID.PESTLE_AND_MORTAR) == 0) {
            if (debugLogging) {Microbot.log("Unable to obtain the required Herblore supplies.");}
            cleanupPotionIngredients();
            return;
        }

        if (debugLogging) {Microbot.log("Collecting Moonlight grubs");}
        if (!Microbot.getRs2TileObjectCache().query().interact(ObjectID.PMOON_GRUB_SAPLING, "Collect-from")) {
            cleanupPotionIngredients();
            return;
        }

        boolean collectedEnough = sleepUntil(() -> liveInventoryCount(ItemID.MOONLIGHT_GRUB)
                + liveInventoryCount(ItemID.MOONLIGHT_GRUB_PASTE) >= amountToCreate, 8_000);
        if (!collectedEnough) {
            if (debugLogging) {Microbot.log("Timed out while collecting Moonlight grubs.");}
            cleanupPotionIngredients();
            return;
        }

        if (!Rs2Inventory.combine(ItemID.PESTLE_AND_MORTAR, ItemID.MOONLIGHT_GRUB)) {
            if (debugLogging) {Microbot.log("Unable to grind Moonlight grubs.");}
            cleanupPotionIngredients();
            return;
        }
        sleepUntil(() -> liveInventoryCount(ItemID.MOONLIGHT_GRUB) == 0, 8_000);

        int potionsBefore = countMoonlightPotions();
        if (Rs2Inventory.combine(ItemID.MOONLIGHT_GRUB_PASTE, ItemID.VIAL_WATER)) {
            sleepUntil(() -> countMoonlightPotions() > potionsBefore, 10_000);
        }

        cleanupPotionIngredients();
    }

    private int liveInventoryCount(int itemId) {
        return Microbot.getClientThread().runOnClientThreadOptional(() -> {
            ItemContainer inventory = Microbot.getClient().getItemContainer(InventoryID.INV);
            if (inventory == null) {
                return 0;
            }

            int count = 0;
            for (Item item : inventory.getItems()) {
                if (item.getId() == itemId) {
                    count += Math.max(item.getQuantity(), 1);
                }
            }
            return count;
        }).orElse(0);
    }

    private void cleanupPotionIngredients() {
        Rs2Inventory.dropAll(
                ItemID.PESTLE_AND_MORTAR,
                ItemID.MOONLIGHT_GRUB,
                ItemID.MOONLIGHT_GRUB_PASTE,
                ItemID.VIAL_WATER,
                ItemID.VIAL_EMPTY);
        sleepUntil(() -> liveInventoryCount(ItemID.PESTLE_AND_MORTAR) == 0
                && liveInventoryCount(ItemID.MOONLIGHT_GRUB) == 0
                && liveInventoryCount(ItemID.MOONLIGHT_GRUB_PASTE) == 0
                && liveInventoryCount(ItemID.VIAL_WATER) == 0
                && liveInventoryCount(ItemID.VIAL_EMPTY) == 0, 6_000);
    }

    private void obtainLizards() {
        if (Rs2Player.getHealthPercentage() < 100 && Rs2Inventory.contains(ItemID.COOKED_LIZARD)) {
            eatToFull("Cooked moss lizard");
        }

        // The Near Reality fishing spot is unreliable and is no longer used.
        if (liveInventoryCount(ItemID.BIG_NET) > 0) {
            Rs2Inventory.dropAll(ItemID.BIG_NET);
            sleepUntil(() -> liveInventoryCount(ItemID.BIG_NET) == 0, 3_000);
        }

        int failedAttempts = 0;
        while (liveInventoryCount(ItemID.COOKED_LIZARD) < minCookedLizards) {
            int availableFood = liveInventoryCount(ItemID.COOKED_LIZARD)
                    + liveInventoryCount(ItemID.RAW_LIZARD);

            if (availableFood < minCookedLizards && !Rs2Inventory.isFull()) {
                if (!ensureRope()) {
                    return;
                }

                Rs2Walker.walkWithState(lizardHuntingLocation, 0);
                if (catchLizard()) {
                    failedAttempts = 0;
                    continue;
                }

                failedAttempts++;
                if (failedAttempts >= 3) {
                    if (debugLogging) Microbot.log("Unable to catch a moss lizard after three attempts.");
                    return;
                }
                continue;
            }

            cookLizards();
            if (liveInventoryCount(ItemID.RAW_LIZARD) == 0
                    && liveInventoryCount(ItemID.COOKED_LIZARD) < minCookedLizards
                    && Rs2Inventory.isFull()) {
                if (debugLogging) Microbot.log("Inventory is full before the cooked moss lizard target was reached.");
                return;
            }
        }
    }

    private boolean ensureRope() {
        if (liveInventoryCount(ItemID.ROPE) > 0
                || Microbot.getRs2TileObjectCache().query().withId(ObjectID.PMOON_TRAP_SET).nearest() != null
                || Microbot.getRs2TileObjectCache().query().withId(ObjectID.PMOON_TRAP_ACTIVATED).nearest() != null) {
            return true;
        }

        Rs2Walker.walkWithState(supplyLocation, 0);
        long start = System.currentTimeMillis();
        while (liveInventoryCount(ItemID.ROPE) == 0 && System.currentTimeMillis() - start < 15_000) {
            if (Microbot.getRs2TileObjectCache().query().interact(
                    ObjectID.PMOON_SUPPLY_CRATE, "Take-from Hunting")) {
                sleepUntil(() -> liveInventoryCount(ItemID.ROPE) > 0, 3_000);
            }
            sleep(300, 600);
        }

        if (liveInventoryCount(ItemID.ROPE) == 0) {
            if (debugLogging) Microbot.log("Failed to obtain rope from the hunting supplies (timeout).");
            return false;
        }

        return true;
    }

    private boolean catchLizard() {
        int rawLizardsBefore = liveInventoryCount(ItemID.RAW_LIZARD);
        Rs2TileObjectModel caughtTrap = findCheckableTrap();

        if (caughtTrap == null
                && Microbot.getRs2TileObjectCache().query().withId(ObjectID.PMOON_TRAP_ACTIVATED).nearest() == null
                && Microbot.getRs2TileObjectCache().query().withId(ObjectID.PMOON_TRAP_SET).nearest() == null) {
            if (!setupLizardTrap()) return false;
        }

        caughtTrap = findCheckableTrap();
        if (caughtTrap == null
                && Microbot.getRs2TileObjectCache().query().withId(ObjectID.PMOON_TRAP_ACTIVATED).nearest() == null) {
            clearSelectedItem();
            if (!Microbot.getRs2TileObjectCache().query().interact(ObjectID.PMOON_LIZARD_BUSH, "Rustle")) {
                return false;
            }
            sleepUntil(() -> liveInventoryCount(ItemID.RAW_LIZARD) > rawLizardsBefore
                    || findCheckableTrap() != null
                    || Microbot.getRs2TileObjectCache().query()
                    .withId(ObjectID.PMOON_TRAP_ACTIVATED).nearest() != null, 6_000);
        }

        if (liveInventoryCount(ItemID.RAW_LIZARD) > rawLizardsBefore) return true;

        caughtTrap = findCheckableTrap();
        boolean checked = caughtTrap != null
                ? caughtTrap.click("Check")
                : Microbot.getRs2TileObjectCache().query()
                .interact(ObjectID.PMOON_TRAP_ACTIVATED, "Check");
        if (!checked) {
            return false;
        }
        sleepUntil(() -> liveInventoryCount(ItemID.RAW_LIZARD) > rawLizardsBefore, 5_000);
        return liveInventoryCount(ItemID.RAW_LIZARD) > rawLizardsBefore;
    }

    private Rs2TileObjectModel findCheckableTrap() {
        return Microbot.getRs2TileObjectCache().query()
                .withIds(
                        ObjectID.PMOON_LIZARD_ROCK,
                        ObjectID.PMOON_TRAP_SET,
                        ObjectID.PMOON_TRAP_ACTIVATED,
                        NR_TRAP_MARKER_WEST,
                        NR_TRAP_MARKER_CENTRE,
                        NR_TRAP_MARKER_EAST)
                .within(lizardHuntingLocation, 12)
                .where(object -> hasObjectAction(object, "Check"))
                .nearest();
    }

    private boolean hasObjectAction(Rs2TileObjectModel object, String action) {
        ObjectComposition composition = object.getObjectComposition();
        String[] actions = composition == null ? null : composition.getActions();
        if (actions == null) return false;

        for (String option : actions) {
            if (option != null && action.equalsIgnoreCase(Rs2UiHelper.stripColTags(option))) {
                return true;
            }
        }
        return false;
    }

    private boolean setupLizardTrap() {
        clearSelectedItem();

        List<Rs2TileObjectModel> rocks = Microbot.getRs2TileObjectCache().query()
                .withId(ObjectID.PMOON_LIZARD_ROCK)
                .within(lizardHuntingLocation, 12)
                .toList();
        WorldPoint playerLocation = Rs2Player.getWorldLocation();
        rocks.sort(Comparator.comparingInt(rock ->
                rock.getWorldLocation().distanceTo(playerLocation)));

        if (rocks.size() < 2) {
            if (debugLogging) Microbot.log("Unable to find both halves of a moss lizard trap.");
            return false;
        }

        Rs2TileObjectModel firstRock = rocks.get(0);
        Rs2TileObjectModel secondRock = rocks.stream()
                .skip(1)
                .filter(rock -> !rock.getWorldLocation().equals(firstRock.getWorldLocation()))
                .filter(rock -> rock.getWorldLocation().distanceTo(firstRock.getWorldLocation()) == 2)
                .min(Comparator.comparingInt(rock ->
                        rock.getWorldLocation().distanceTo(playerLocation)))
                .orElse(null);

        if (secondRock == null || !firstRock.click("Trap")) {
            if (debugLogging) Microbot.log("Unable to select the first half of a moss lizard trap.");
            return false;
        }

        boolean reachedFirstRock = sleepUntil(() ->
                Rs2Player.distanceTo(firstRock.getWorldLocation()) <= 1, 5_000);
        if (!reachedFirstRock) {
            if (debugLogging) Microbot.log("Unable to reach the first half of the moss lizard trap.");
            return false;
        }
        sleep(600, 900);

        // Near Reality reports that the first half is set but does not leave the
        // rope selected. Select it explicitly so the next rock receives an
        // item-on-object action instead of starting another first half.
        if (!isItemSelectedLive()) {
            if (!Rs2Inventory.use(ItemID.ROPE)
                    || !sleepUntil(this::isItemSelectedLive, 2_000)) {
                if (debugLogging) Microbot.log("Unable to select rope for the second half of the moss lizard trap.");
                return false;
            }
        }

        if (!secondRock.click()) {
            if (debugLogging) Microbot.log("Unable to connect the second half of the moss lizard trap.");
            clearSelectedItem();
            return false;
        }

        // Near Reality renders the connected rope without replacing either rock
        // with PMOON_TRAP_SET. The reliable completion signal is the item target
        // being consumed/cleared after the second-rock action.
        sleepUntil(() -> !isItemSelectedLive(), 3_000);
        clearSelectedItem();
        sleep(600, 900);
        return true;
    }

    private boolean isItemSelectedLive() {
        return Microbot.getClientThread().runOnClientThreadOptional(() ->
                Microbot.getClient().isWidgetSelected()).orElse(false);
    }

    private void clearSelectedItem() {
        if (!isItemSelectedLive()) return;
        Rs2Inventory.use(ItemID.ROPE);
        sleepUntil(() -> !isItemSelectedLive(), 2_000);
    }

    private void cookLizards() {
        if (debugLogging) {Microbot.log("Walking to cooking stove");}
        Rs2Walker.walkWithState(supplyLocation, 0);

        while (liveInventoryCount(ItemID.RAW_LIZARD) > 0) {
            if (!Rs2Player.isAnimating()) {
                if (Microbot.getRs2TileObjectCache().query().interact(ObjectID.PMOON_RANGE, "Cook")) {
                    sleep(600, 900);
                }
            }
            sleep(900, 1200);
        }
        if (debugLogging) {Microbot.log("Finished cooking moss lizards.");}
    }

    public void eatToFull(String foodName) {
        while (Rs2Player.getHealthPercentage() < 100) {

            if (!Rs2Inventory.contains(foodName)) {
                Microbot.log("Out of food!");
                return;
            }

            Rs2Inventory.interact(foodName, "Eat");
            Rs2Player.waitForAnimation(1200); // wait for eat animation
        }
    }

    /**
     * Return int: the total number of Moonlight Potions currently in inventory
     */
    private int countMoonlightPotions() {
        return liveInventoryCount(ItemID._4DOSEMOONLIGHTPOTION)
                + liveInventoryCount(ItemID._3DOSEMOONLIGHTPOTION)
                + liveInventoryCount(ItemID._2DOSEMOONLIGHTPOTION)
                + liveInventoryCount(ItemID._1DOSEMOONLIGHTPOTION);
    }

    /**
     * Return int: The number of new Moonlight potions we need to make
     */
    private int checkPotionQuantum(int target)
    {
        int desired = target - countMoonlightPotions();
        if (desired <= 0) return 0;

        final int overheadSlots = 2; // 1 mortar + 1 extra slot for double pulls from crate
        int requiredSlots = desired * 2 + overheadSlots;    // 2 per potion + 1 mortar + 1 space for double potion pulls from crate
        if (debugLogging) {Microbot.log("Required free inventory slots: " + requiredSlots);}
        int freeSlots     = Rs2Inventory.emptySlotCount();
        if (debugLogging) {Microbot.log("Current free inventory slots: " + freeSlots);}

        /* --------- Free inventory space by dropping food ---------------- */
        while (freeSlots < requiredSlots &&
                (Rs2Inventory.contains(ItemID.COOKED_LIZARD) ||
                        Rs2Inventory.contains(ItemID.RAW_LIZARD)))
        {
            if (Rs2Inventory.contains(ItemID.RAW_LIZARD)) {
                Rs2Inventory.drop(ItemID.RAW_LIZARD);
            } else {
                Rs2Inventory.drop(ItemID.COOKED_LIZARD);
            }
            sleep(400, 600);
            freeSlots = Rs2Inventory.emptySlotCount();
        }
        if (freeSlots < requiredSlots) {
            desired = Math.max((freeSlots - overheadSlots) / 2, 0);
        }
        return desired;
    }
}
