package net.runelite.client.plugins.microbot.mixology;

import net.runelite.api.DynamicObject;
import net.runelite.api.GameObject;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;

import net.runelite.api.coords.WorldPoint;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.Script;
import net.runelite.client.plugins.microbot.mixology.enums.AlchemyObject;
import net.runelite.client.plugins.microbot.mixology.enums.MixologyState;
import net.runelite.client.plugins.microbot.mixology.enums.PotionComponent;
import net.runelite.client.plugins.microbot.mixology.enums.PotionModifier;
import net.runelite.client.plugins.microbot.mixology.enums.PotionType;
import net.runelite.client.plugins.microbot.util.antiban.Rs2AntibanSettings;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.dialogues.Rs2Dialogue;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.math.Rs2Random;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;
import net.runelite.client.plugins.microbot.api.tileobject.models.Rs2TileObjectModel;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static net.runelite.client.plugins.microbot.mixology.enums.AlchemyObject.MIXING_VESSEL;

public class MixologyScript extends Script {
    private static final Integer DIGWEED = ItemID.MM_LAB_SPECIAL_HERB;
    private static final int MOX_PASTE_WIDGET_INDEX = 8;
    private static final int AGA_PASTE_WIDGET_INDEX = 11;
    private static final int LYE_PASTE_WIDGET_INDEX = 14;
    private static final int PASTE_PER_COMPONENT = 10;

    public java.util.List<PotionOrder> potionOrders = Collections.emptyList();

    public static MixologyState mixologyState = MixologyState.IDLE;
    public static int lyePasteAmount, agaPasteAmount, moxPasteAmount = 0;
    private int storedLyePasteAmount, storedAgaPasteAmount, storedMoxPasteAmount = 0;
    public static int startLyePoints, startAgaPoints, startMoxPoints = 0;
    public static int currentLyePoints, currentAgaPoints, currentMoxPoints = 0;
    public int agitatorQuickActionTicks = 0;
    public int alembicQuickActionTicks = 0;
    private int vesselTakeRetries = 0;
    public AlchemyObject digweed;
    public int leverRetries = 0;
    public List<PotionModifier> customOrder = Arrays.asList(
            PotionModifier.CRYSTALISED,
            PotionModifier.CONCENTRATED,
            PotionModifier.HOMOGENOUS
    );
    /**
     * Get the total runtime of the script
     *
     * @return the total runtime of the script
     */
    public Instant startTime;
    public Duration getRunTime() {
        if (startTime == null) return Duration.ofSeconds(0);
        return Duration.between(startTime, Instant.now());
    }
    public boolean run(MixologyConfig config) {
        Microbot.enableAutoRunOn = false;
        mixologyState = MixologyState.IDLE;
        moxPasteAmount = 0;
        agaPasteAmount = 0;
        lyePasteAmount = 0;
        storedMoxPasteAmount = 0;
        storedAgaPasteAmount = 0;
        storedLyePasteAmount = 0;
        startMoxPoints = 0;
        startAgaPoints = 0;
        startLyePoints = 0;
        currentMoxPoints = 0;
        currentAgaPoints = 0;
        currentLyePoints = 0;
        vesselTakeRetries = 0;
        leverRetries = 0;
        if (!Rs2AntibanSettings.naturalMouse) {
            Microbot.log("Hey! Did you know this script works really well with natural mouse? Feel free to enable it in the antiban settings.");
        }
        startTime = Instant.now();
        mainScheduledFuture = scheduledExecutorService.scheduleWithFixedDelay(() -> {
            try {
                if (!Microbot.isLoggedIn()) return;
                if (!super.run()) return;
                long startTime = System.currentTimeMillis();

                if (leverRetries >= 20) {
                    Microbot.log("Failed to create a potion. Please do this step manually and restart the script.");
                    return;
                }


                Widget mixologyWidget = Rs2Widget.getWidget(882, 2);
                boolean isInMinigame = mixologyWidget != null;


                if (!isInMinigame && mixologyState != MixologyState.REFINER) {
                    Rs2Walker.walkTo(1395, 9322, 0, 2);
                    return;
                }

                if (isInMinigame) {

                    if (startLyePoints == 0 && startAgaPoints == 0 && startMoxPoints == 0) {
                        startMoxPoints = getMoxPoints();
                        startAgaPoints = getAgaPoints();
                        startLyePoints = getLyePoints();
                    }

                    if (digweed != null && !Rs2Player.isAnimating() && !Rs2Inventory.hasItem(DIGWEED)
                            && config.pickDigWeed()) {
                        Microbot.getRs2TileObjectCache().query().withId(digweed.objectId()).interact();
                        Rs2Player.waitForWalking();
                        Rs2Player.waitForAnimation();
                        return;
                    }

                    if (Rs2Inventory.hasItem(DIGWEED) && !Rs2Player.isAnimating()) {
                        Optional<Integer> potionItemId = potionOrders
                                .stream()
                                .filter(x -> !x.fulfilled() && Rs2Inventory.hasItem(x.potionType().itemId()))
                                .map(x -> x.potionType().itemId())
                                .findFirst();
                        if (potionItemId.isPresent()) {
                            Rs2Inventory.interact(DIGWEED, "use");
                            Rs2Inventory.interact(potionItemId.get(), "use");
                            Rs2Player.waitForAnimation();
                            return;
                        }
                    }

                    updatePasteAmounts(mixologyWidget);

                    if (potionOrders.isEmpty()) {
                        return;
                    }

                    boolean hasInventoryPaste = Rs2Inventory.hasItem(ItemID.MM_MOX_PASTE)
                            || Rs2Inventory.hasItem(ItemID.MM_LYE_PASTE)
                            || Rs2Inventory.hasItem(ItemID.MM_AGA_PASTE);

                    if (hasInventoryPaste) {
                        if (storedMoxPasteAmount >= 3000 && Rs2Inventory.hasItem(ItemID.MM_MOX_PASTE)) {
                            mixologyState = MixologyState.BANK;
                        } else if (storedAgaPasteAmount >= 3000 && Rs2Inventory.hasItem(ItemID.MM_AGA_PASTE)) {
                            mixologyState = MixologyState.BANK;
                        } else if (storedLyePasteAmount >= 3000 && Rs2Inventory.hasItem(ItemID.MM_LYE_PASTE)) {
                            mixologyState = MixologyState.BANK;
                        } else {
                            mixologyState = MixologyState.DEPOSIT_HOPPER;
                        }
                    } else if (shouldCheckPasteBeforeMixing()) {
                        MixologyState nextState = canContinueMinigame()
                                ? MixologyState.MIX_POTION_STAGE_1
                                : MixologyState.REFINER;
                        if (nextState == MixologyState.REFINER && mixologyState != MixologyState.REFINER) {
                            Microbot.log("No current Mixology order can be made from hopper paste "
                                    + "(Mox: " + storedMoxPasteAmount
                                    + ", Aga: " + storedAgaPasteAmount
                                    + ", Lye: " + storedLyePasteAmount + ").");
                        }
                        mixologyState = nextState;
                    }
                }

                if (mixologyState == MixologyState.IDLE) {
                    mixologyState = MixologyState.MIX_POTION_STAGE_1;
                }

                if (hasAllFulFilledItems()) {
                    mixologyState = MixologyState.CONVEYER_BELT;
                }

                switch (mixologyState) {
                    case BANK:
                        if (Rs2Inventory.hasItem("paste")) {
                            if (Rs2Bank.openBank()) {
                                Rs2Bank.depositAll();
                            }
                            return;
                        }
                        mixologyState = MixologyState.MIX_POTION_STAGE_1;
                        break;
                    case REFINER:
                        String herb = "";
                        WorldPoint bankLocation = new WorldPoint(1398, 9313, 0);
                        if (Rs2Player.getWorldLocation().distanceTo(bankLocation) > 10) {
                            Rs2Walker.walkTo(bankLocation);
                            return;
                        }

                        if (Rs2Inventory.hasItem(config.agaHerb().toString()) || Rs2Inventory.hasItem(config.lyeHerb().toString()) || Rs2Inventory.hasItem(config.moxHerb().toString())) {
                            Microbot.getRs2TileObjectCache().query().withId(ObjectID.MM_LAB_MILL).interact();
                            Rs2Player.waitForAnimation();
                            sleepGaussian(450, 150);
                            if (!config.useQuickActionRefiner()) {
                                sleepUntil(() -> !Microbot.isGainingExp, 30000);
                            }
                            return;
                        }
                        if (Rs2Bank.openBank()) {
                            sleepUntil(Rs2Bank::isOpen);
                            moxPasteAmount = Rs2Bank.count(ItemID.MM_MOX_PASTE);
                            lyePasteAmount = Rs2Bank.count(ItemID.MM_LYE_PASTE);
                            agaPasteAmount = Rs2Bank.count(ItemID.MM_AGA_PASTE);
                            if (moxPasteAmount < config.amtMoxHerb()) {
                                herb = config.moxHerb().toString();
                            } else if (lyePasteAmount < config.amtLyeHerb()) {
                                herb = config.lyeHerb().toString();
                            } else if (agaPasteAmount < config.amtAgaHerb()) {
                                herb = config.agaHerb().toString();
                            } else {
                                if (Rs2Bank.openBank()) {
                                    Rs2Bank.depositAll();
                                    Rs2Bank.withdrawAll(ItemID.MM_MOX_PASTE);
                                    Rs2Bank.withdrawAll(ItemID.MM_LYE_PASTE);
                                    Rs2Bank.withdrawAll(ItemID.MM_AGA_PASTE);
                                    mixologyState = MixologyState.DEPOSIT_HOPPER;
                                    return;
                                }
                            }
                            Rs2Bank.depositAll();
                            if (!Rs2Bank.hasItem(herb, true)) {
                                Microbot.showMessage("Failed to find " + herb + " in your bank. Shutting down script...");
                                shutdown();
                                return;
                            }
                            Rs2Bank.withdrawAll(herb, true);
                            Rs2Bank.closeBank();
                            sleepGaussian(600, 150);
                        }
                        break;
                    case DEPOSIT_HOPPER:
                        if (Microbot.getRs2TileObjectCache().query().withId(ObjectID.MM_LAB_HOPPER).interact()) {
                            Rs2Player.waitForWalking();
                            Rs2Inventory.waitForInventoryChanges(10000);
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                        }
                        break;
                    case MIX_POTION_STAGE_1:
                        PotionType vesselPotion = getReadyVesselPotion();
                        if (vesselPotion != null) {
                            mixologyState = MixologyState.TAKE_FROM_MIXIN_VESSEL;
                            return;
                        }

                        PotionOrder potionToMake = findPotionToMake();

                        if (potionToMake == null) {
                            if (hasMissingUnfinishedPotions()) {
                                mixologyState = MixologyState.REFINER;
                                return;
                            }
                            mixologyState = MixologyState.MIX_POTION_STAGE_2;
                            return;
                        }

                        if (canCreatePotion(potionToMake)) {
                            leverRetries = 0;
                            sleepUntil(() -> getReadyVesselPotion() != null, 3000);
                        } else {
                            createPotion(potionToMake, config);
                        }
                        break;
                    case TAKE_FROM_MIXIN_VESSEL:
                        if (Rs2Widget.hasWidget("enough inventory space")) {
                            Rs2Dialogue.clickContinue();
                            vesselTakeRetries++;
                            if (vesselTakeRetries >= 3) {
                                Microbot.log("Mixology could not take the vessel potion after three attempts. Stopping to prevent repeated clicks.");
                                shutdown();
                            }
                            return;
                        }

                        PotionType readyPotion = getReadyVesselPotion();
                        if (readyPotion == null) {
                            vesselTakeRetries = 0;
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                            return;
                        }

                        if (Rs2Inventory.isFull()) {
                            if (hasInventoryPotion(false)) {
                                mixologyState = MixologyState.MIX_POTION_STAGE_2;
                            } else if (hasInventoryPotion(true)) {
                                mixologyState = MixologyState.CONVEYER_BELT;
                            } else {
                                Microbot.log("Mixology needs one free inventory slot to take " + readyPotion.name() + ".");
                                shutdown();
                            }
                            return;
                        }

                        int potionItemId = readyPotion.itemId();
                        int potionAmountBefore = Rs2Inventory.itemQuantity(potionItemId);
                        boolean interactedWithVessel = Microbot.getRs2TileObjectCache().query()
                                .withId(MIXING_VESSEL.objectId())
                                .interact("Take-from");
                        if (!interactedWithVessel) {
                            return;
                        }

                        sleepUntil(() -> Rs2Inventory.itemQuantity(potionItemId) > potionAmountBefore
                                || getReadyVesselPotion() == null
                                || Rs2Widget.hasWidget("enough inventory space"), 5000);

                        if (Rs2Widget.hasWidget("enough inventory space")) {
                            Rs2Dialogue.clickContinue();
                            vesselTakeRetries++;
                            if (vesselTakeRetries >= 3) {
                                Microbot.log("Mixology could not take " + readyPotion.name()
                                        + " after three attempts. Stopping to prevent repeated clicks.");
                                shutdown();
                            }
                            return;
                        }

                        if (Rs2Inventory.itemQuantity(potionItemId) > potionAmountBefore) {
                            vesselTakeRetries = 0;
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                            return;
                        }

                        if (getReadyVesselPotion() == null) {
                            sleepUntil(() -> Rs2Inventory.itemQuantity(potionItemId) > potionAmountBefore, 2000);
                            vesselTakeRetries = 0;
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                            return;
                        }

                        vesselTakeRetries++;
                        if (vesselTakeRetries >= 3) {
                            Microbot.log("Mixology vessel did not confirm receipt of " + readyPotion.name()
                                    + ". Stopping to prevent repeated clicks.");
                            shutdown();
                        }
                        break;
                    case MIX_POTION_STAGE_2:

                        // Sort using a custom comparator
                        List<PotionOrder> nonFulfilledPotions = potionOrders
                                .stream()
                                .filter(x -> !x.fulfilled())
                                .sorted(Comparator.comparingInt(customOrder::indexOf))
                                .collect(Collectors.toList());

                        if (nonFulfilledPotions.isEmpty()) {
                            mixologyState = MixologyState.CONVEYER_BELT;
                            return;
                        }

                        PotionOrder nonFulfilledPotion = nonFulfilledPotions.get(0);

                        if (Rs2Player.isAnimating()) {
                            if (agitatorQuickActionTicks > 0 && config.useQuickActionOnAgitator()) {
                                int clicks =  Rs2AntibanSettings.naturalMouse ? Rs2Random.between(4, 6) : Rs2Random.between(6, 10);
                                for (int i = 0; i < clicks; i++) {
                                    quickActionProcessPotion(nonFulfilledPotion);
                                }
                                agitatorQuickActionTicks = 0;
                            } else if (alembicQuickActionTicks > 0  && config.useQuickActionOnAlembic()) {
                                quickActionProcessPotion(nonFulfilledPotion);
                                alembicQuickActionTicks = 0;
                            }
                            if (nonFulfilledPotion.potionModifier().alchemyObject() == AlchemyObject.RETORT && config.useQuickActionOnRetort()&&Microbot.getVarbitValue(11327)<15&&Microbot.getVarbitValue(11327)!=0) {
                                quickActionProcessPotion(nonFulfilledPotion);
                                sleep(350, 400);
                            }
                            return;
                        }

                        if (nonFulfilledPotion == null || !Rs2Inventory.hasItem(nonFulfilledPotion.potionType().itemId())) {
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                            return;
                        }

                        processPotion(nonFulfilledPotion);
                        sleepUntil(Rs2Player::isAnimating);
                        break;
                    case CONVEYER_BELT:
                        if (potionOrders.stream().noneMatch(x -> Rs2Inventory.hasItem(x.potionType().getFulfilledItemId()))) {
                            mixologyState = MixologyState.MIX_POTION_STAGE_1;
                            return;
                        }
                        if (Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.CONVEYOR_BELT.objectId()).interact()) {
                            Rs2Inventory.waitForInventoryChanges(5000);
                            currentAgaPoints = getAgaPoints();
                            currentLyePoints = getLyePoints();
                            currentMoxPoints = getMoxPoints();
                        }
                        break;
                }


                long endTime = System.currentTimeMillis();
                long totalTime = endTime - startTime;
                System.out.println("Total time for loop " + totalTime);

            } catch (Exception ex) {
                System.out.println(ex.getMessage());
            }
        }, 0, 100, TimeUnit.MILLISECONDS);
        return true;
    }

    private void updatePasteAmounts(Widget mixologyWidget) {
        storedMoxPasteAmount = getStoredPasteAmount(mixologyWidget, MOX_PASTE_WIDGET_INDEX);
        storedAgaPasteAmount = getStoredPasteAmount(mixologyWidget, AGA_PASTE_WIDGET_INDEX);
        storedLyePasteAmount = getStoredPasteAmount(mixologyWidget, LYE_PASTE_WIDGET_INDEX);
        moxPasteAmount = storedMoxPasteAmount + Rs2Inventory.itemQuantity(ItemID.MM_MOX_PASTE);
        agaPasteAmount = storedAgaPasteAmount + Rs2Inventory.itemQuantity(ItemID.MM_AGA_PASTE);
        lyePasteAmount = storedLyePasteAmount + Rs2Inventory.itemQuantity(ItemID.MM_LYE_PASTE);
    }

    private int getStoredPasteAmount(Widget mixologyWidget, int childIndex) {
        Widget[] children = mixologyWidget.getDynamicChildren();
        if (children == null || childIndex >= children.length || children[childIndex] == null) {
            return 0;
        }

        String amountText = children[childIndex].getText();
        if (amountText == null) {
            return 0;
        }

        String digits = amountText.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) {
            return 0;
        }

        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private boolean shouldCheckPasteBeforeMixing() {
        return mixologyState == MixologyState.IDLE
                || mixologyState == MixologyState.REFINER
                || mixologyState == MixologyState.BANK
                || mixologyState == MixologyState.DEPOSIT_HOPPER
                || mixologyState == MixologyState.MIX_POTION_STAGE_1;
    }

    private boolean canContinueMinigame() {
        return getReadyVesselPotion() != null
                || !hasMissingUnfinishedPotions()
                || findPotionToMake() != null;
    }

    private boolean hasMissingUnfinishedPotions() {
        Map<Integer, Integer> requiredPotions = new HashMap<>();
        for (PotionOrder order : potionOrders) {
            if (!order.fulfilled()) {
                requiredPotions.merge(order.potionType().itemId(), 1, Integer::sum);
            }
        }

        for (Map.Entry<Integer, Integer> entry : requiredPotions.entrySet()) {
            if (Rs2Inventory.itemQuantity(entry.getKey()) < entry.getValue()) {
                return true;
            }
        }
        return false;
    }

    private PotionOrder findPotionToMake() {
        Map<Integer, Integer> assignedInventoryPotions = new HashMap<>();
        for (PotionOrder order : potionOrders) {
            if (order.fulfilled()) {
                continue;
            }

            int itemId = order.potionType().itemId();
            int assignedAmount = assignedInventoryPotions.merge(itemId, 1, Integer::sum);
            if (Rs2Inventory.itemQuantity(itemId) >= assignedAmount) {
                continue;
            }

            if (hasEnoughPasteForPotion(order)) {
                return order;
            }
        }
        return null;
    }

    private boolean hasEnoughPasteForPotion(PotionOrder order) {
        int requiredMox = 0;
        int requiredAga = 0;
        int requiredLye = 0;
        for (PotionComponent component : order.potionType().components()) {
            switch (component) {
                case MOX:
                    requiredMox += PASTE_PER_COMPONENT;
                    break;
                case AGA:
                    requiredAga += PASTE_PER_COMPONENT;
                    break;
                case LYE:
                    requiredLye += PASTE_PER_COMPONENT;
                    break;
            }
        }

        return moxPasteAmount >= requiredMox
                && agaPasteAmount >= requiredAga
                && lyePasteAmount >= requiredLye;
    }

    private PotionType getReadyVesselPotion() {
        return PotionType.fromIdx(Microbot.getVarbitValue(VarbitID.MM_LAB_VESSEL_READY) - 1);
    }

    private boolean hasInventoryPotion(boolean fulfilled) {
        return potionOrders.stream().anyMatch(order -> Rs2Inventory.hasItem(fulfilled
                ? order.potionType().getFulfilledItemId()
                : order.potionType().itemId()));
    }

    private boolean hasAllFulFilledItems() {
        if (potionOrders.isEmpty()) {
            return false;
        }

        Map<Integer, Integer> itemsToCheck = new HashMap<>();
        boolean hasAllFulFilledItems = true;

        for (PotionOrder _potionOrder : potionOrders) {
            int key = _potionOrder.potionType().getFulfilledItemId();
            int value = itemsToCheck.getOrDefault(key, 0);
            itemsToCheck.put(key, value + 1);
        }

        for (int itemId : itemsToCheck.keySet()) {
            PotionOrder _potionOrder = potionOrders
                    .stream()
                    .filter(x -> x.potionType().getFulfilledItemId() == itemId)
                    .findFirst()
                    .orElse(null);

            if (_potionOrder == null) continue;

            int itemAmount = itemsToCheck.getOrDefault(itemId, 1);

            if (!Rs2Inventory.hasItemAmount(itemId, itemAmount)) {
                hasAllFulFilledItems = false;
            }
        }
        return hasAllFulFilledItems;
    }

    private static void processPotion(PotionOrder nonFulfilledPotion) {
        switch (nonFulfilledPotion.potionModifier()) {
            case HOMOGENOUS:
                if (isAlchemyObjectAnimating(AlchemyObject.AGITATOR, 11633, 11632)) {
                    Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.AGITATOR.objectId()).interact();
                } else {
                    Rs2Inventory.useItemOnObject(nonFulfilledPotion.potionType().itemId(), AlchemyObject.AGITATOR.objectId());
                }
                break;
            case CONCENTRATED:
                if (isAlchemyObjectAnimating(AlchemyObject.RETORT, 11643, 11642)) {
                    Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.RETORT.objectId()).interact();
                } else {
                    Rs2Inventory.useItemOnObject(nonFulfilledPotion.potionType().itemId(), AlchemyObject.RETORT.objectId());
                }
                break;
            case CRYSTALISED:
                if (isAlchemyObjectAnimating(AlchemyObject.ALEMBIC, 11638, 11637)) {
                    Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.ALEMBIC.objectId()).interact();
                } else {
                    Rs2Inventory.useItemOnObject(nonFulfilledPotion.potionType().itemId(), AlchemyObject.ALEMBIC.objectId());
                }
                break;
        }
    }

    private static boolean isAlchemyObjectAnimating(AlchemyObject alchemyObject, int... animationIds) {
        Rs2TileObjectModel model = Microbot.getRs2TileObjectCache().query().withId(alchemyObject.objectId()).nearest();
        if (model == null) return false;
        try {
            net.runelite.api.Scene scene = Microbot.getClient().getTopLevelWorldView().getScene();
            int plane = model.getWorldLocation().getPlane();
            int sceneX = model.getLocalLocation().getSceneX();
            int sceneY = model.getLocalLocation().getSceneY();
            net.runelite.api.Tile tile = scene.getTiles()[plane][sceneX][sceneY];
            if (tile == null || tile.getGameObjects() == null) return false;
            for (net.runelite.api.GameObject go : tile.getGameObjects()) {
                if (go != null && go.getId() == alchemyObject.objectId() && go.getRenderable() instanceof DynamicObject) {
                    int animId = ((DynamicObject) go.getRenderable()).getAnimation().getId();
                    for (int id : animationIds) {
                        if (animId == id) return true;
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private static void quickActionProcessPotion(PotionOrder nonFulfilledPotion) {
        switch (nonFulfilledPotion.potionModifier()) {
            case HOMOGENOUS:
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.AGITATOR.objectId()).interact();
                break;
            case CONCENTRATED:
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.RETORT.objectId()).interact();
                break;
            case CRYSTALISED:
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.ALEMBIC.objectId()).interact();
                break;
        }
    }

    private void createPotion(PotionOrder potionOrder, MixologyConfig config) {
        for (PotionComponent component : potionOrder.potionType().components()) {
            if (canCreatePotion(potionOrder)) break;
            if (component.character() == 'A') {
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.AGA_LEVER.objectId()).interact();
            } else if (component.character() == 'L') {
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.LYE_LEVER.objectId()).interact();
            } else if (component.character() == 'M') {
                Microbot.getRs2TileObjectCache().query().withId(AlchemyObject.MOX_LEVER.objectId()).interact();
            }
            if (config.useQuickActionLever()) {
                Rs2Player.waitForAnimation();
            } else {
                sleepUntil(Rs2Player::isAnimating);
                final int sleep = Rs2Random.between(300, 600);
                sleepGaussian(sleep, sleep / 4);
            }
            leverRetries++;
        }
    }

    private boolean canCreatePotion(PotionOrder potionOrder) {
        Rs2TileObjectModel[] mixerModels = {
                Microbot.getRs2TileObjectCache().query().withId(ObjectID.MM_LAB_MIXER_03).nearest(),
                Microbot.getRs2TileObjectCache().query().withId(ObjectID.MM_LAB_MIXER_02).nearest(),
                Microbot.getRs2TileObjectCache().query().withId(ObjectID.MM_LAB_MIXER_01).nearest()
        };

        if (Arrays.stream(mixerModels).anyMatch(Objects::isNull)) {
            return false;
        }

        int[] currentAnimations = new int[3];
        for (int i = 0; i < mixerModels.length; i++) {
            Rs2TileObjectModel m = mixerModels[i];
            int animId = -1;
            try {
                net.runelite.api.Scene scene = Microbot.getClient().getTopLevelWorldView().getScene();
                net.runelite.api.Tile tile = scene.getTiles()[m.getWorldLocation().getPlane()][m.getLocalLocation().getSceneX()][m.getLocalLocation().getSceneY()];
                if (tile != null && tile.getGameObjects() != null) {
                    for (net.runelite.api.GameObject go : tile.getGameObjects()) {
                        if (go != null && go.getId() == mixerModels[i].getId() && go.getRenderable() instanceof DynamicObject) {
                            animId = ((DynamicObject) go.getRenderable()).getAnimation().getId();
                            break;
                        }
                    }
                }
            } catch (Exception ignored) {}
            currentAnimations[i] = animId;
        }

        // Map components to their valid animations
        Map<Character, int[]> componentAnimations = Map.of(
                'A', new int[]{11615, 11609, 11612}, // AGA animations
                'M', new int[]{11617, 11614, 11607}, // MOX animations
                'L', new int[]{11608, 11611, 11618}  // LYE animations
        );

        // Check each position
        for (int i = 0; i < potionOrder.potionType().components().length; i++) {
            char expectedComponent = potionOrder.potionType().components()[i].character();
            int currentAnimation = currentAnimations[i];

            boolean isValid = Arrays.stream(componentAnimations.get(expectedComponent))
                    .anyMatch(validAnim -> validAnim == currentAnimation);

            if (!isValid) {
                return false;
            }
        }

        return true;
    }

    private int getMoxPoints() {
        return Integer.parseInt(Rs2Widget.getWidget(882, 2).getDynamicChildren()[16].getText());
    }

    private int getAgaPoints() {
        return Integer.parseInt(Rs2Widget.getWidget(882, 2).getDynamicChildren()[17].getText());
    }

    private int getLyePoints() {
        return Integer.parseInt(Rs2Widget.getWidget(882, 2).getDynamicChildren()[18].getText());
    }

    @Override
    public void shutdown() {
        super.shutdown();
    }
}
