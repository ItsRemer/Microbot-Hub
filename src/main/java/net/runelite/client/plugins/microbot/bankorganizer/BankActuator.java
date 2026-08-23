/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved. Redistribution and use in source and binary forms, with
 * or without modification, are permitted provided the copyright notice is kept.
 */
package net.runelite.client.plugins.microbot.bankorganizer;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import net.runelite.api.ScriptID;
import net.runelite.api.VarClientInt;
import net.runelite.api.Varbits;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.Global;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

final class BankActuator
{
	private static final int BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX = 10;
	private static final int MAX_DRAG_ATTEMPTS = 3;
	private static final int MAX_SCROLL_ATTEMPTS = 6;
	private static final int BANK_ITEM_VIEWPORT_MARGIN = 8;
	private static final int[] TAB_COUNT_VARBITS = {
		Varbits.BANK_TAB_ONE_COUNT,
		Varbits.BANK_TAB_TWO_COUNT,
		Varbits.BANK_TAB_THREE_COUNT,
		Varbits.BANK_TAB_FOUR_COUNT,
		Varbits.BANK_TAB_FIVE_COUNT,
		Varbits.BANK_TAB_SIX_COUNT,
		Varbits.BANK_TAB_SEVEN_COUNT,
		Varbits.BANK_TAB_EIGHT_COUNT,
		Varbits.BANK_TAB_NINE_COUNT
	};

	private final Client client;
	private final ItemManager itemManager;
	private final BankSnapshotReader snapshotReader;
	private final Map<Integer, String> itemNameCache = new HashMap<>();
	private String lastScrollFailure = "";

	@Inject
	BankActuator(Client client, ItemManager itemManager, BankSnapshotReader snapshotReader)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.snapshotReader = snapshotReader;
	}

	boolean ensureBankOpen()
	{
		if (Rs2Bank.isOpen())
		{
			return true;
		}
		return Rs2Bank.openBank() && Global.sleepUntil(Rs2Bank::isOpen, 5000);
	}

	boolean isBankInsertMode()
	{
		return bankRearrangeMode() == 1;
	}

	ActuatorResult ensureBankInsertMode()
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}
		if (isBankInsertMode())
		{
			return ActuatorResult.ok("Bank rearrange mode is already Insert.");
		}

		if (!Rs2Widget.clickWidget(InterfaceID.Bankmain.SWAP_INSERT))
		{
			return ActuatorResult.fail("Could not click bank Insert mode.");
		}

		boolean verified = Global.sleepUntil(this::isBankInsertMode, 2500);
		return verified
			? ActuatorResult.ok("Bank rearrange mode set to Insert.")
			: ActuatorResult.fail("Bank rearrange mode did not switch to Insert.");
	}

	ActuatorResult openMainTab()
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}
		if (Rs2Bank.getCurrentTab() == 0)
		{
			return ActuatorResult.ok("Main tab already open.");
		}
		if (!Rs2Bank.openMainTab())
		{
			return ActuatorResult.fail("Could not invoke main tab.");
		}
		boolean verified = Global.sleepUntil(() -> Rs2Bank.getCurrentTab() == 0, 2500);
		return verified ? ActuatorResult.ok("Main tab opened.") : ActuatorResult.fail("Main tab did not become active.");
	}

	ActuatorResult openTab(int tabIndex)
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}
		if (tabIndex == 0)
		{
			return openMainTab();
		}
		if (tabIndex < 1 || tabIndex > 9 || tabCount(tabIndex) <= 0)
		{
			return ActuatorResult.fail("Tab " + tabIndex + " does not exist.");
		}
		if (Rs2Bank.getCurrentTab() == tabIndex)
		{
			return ActuatorResult.ok("Tab " + tabIndex + " already open.");
		}
		if (!Rs2Bank.openTab(tabIndex))
		{
			return ActuatorResult.fail("Could not invoke tab " + tabIndex + ".");
		}
		boolean verified = Global.sleepUntil(() -> Rs2Bank.getCurrentTab() == tabIndex, 2500);
		return verified ? ActuatorResult.ok("Tab " + tabIndex + " opened.") : ActuatorResult.fail("Tab " + tabIndex + " did not become active.");
	}

	ActuatorResult dragItemFromTabToNewTab(int itemId, int sourceTab)
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}

		ActuatorResult sourceTabOpen = openTab(sourceTab);
		if (!sourceTabOpen.success())
		{
			return sourceTabOpen;
		}

		Rs2ItemModel item = findBankItem(itemId);
		if (item == null)
		{
			return ActuatorResult.fail("Item " + itemId + " is not in the bank.");
		}

		int beforeRealTabs = realTabCount();
		if (beforeRealTabs >= 9)
		{
			return ActuatorResult.fail("All nine real bank tabs already exist.");
		}
		int newTabIndex = beforeRealTabs + 1;
		int beforeCount = tabCount(newTabIndex);
		int beforeSourceCount = sourceTab > 0 ? tabCount(sourceTab) : 0;

		if (!scrollBankItemIntoView(item.getSlot()))
		{
			return ActuatorResult.fail("Could not scroll source item into view. " + lastScrollFailure);
		}

		Rectangle source = awaitVisibleItemBounds(item.getSlot());
		Rectangle target = visibleTabBounds(newTabTargetDynamicIndex());
		if (source == null || target == null)
		{
			return ActuatorResult.fail(boundsFailure(
				"Source or new-tab target had no visible canvas area.",
				Rs2Bank.getItemBounds(item.getSlot()),
				tabBounds(newTabTargetDynamicIndex())));
		}

		int originalQuantity = item.getQuantity();
		Microbot.drag(source, target);
		boolean verified = Global.sleepUntil(() ->
			tabCount(newTabIndex) > beforeCount
				&& (sourceTab <= 0 || tabCount(sourceTab) < beforeSourceCount)
				&& quantityFor(itemId) == originalQuantity, 5000);
		return verified
			? ActuatorResult.ok("Dragged item to new tab " + newTabIndex + ".")
			: ActuatorResult.fail("New-tab drag was not verified.");
	}

	ActuatorResult dragItemFromTabToMainTab(int itemId, int sourceTab)
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}
		if (sourceTab <= 0)
		{
			return ActuatorResult.ok("Item is already in main tab.");
		}
		String lastFailure = "Main-tab drag was not verified.";
		for (int attempt = 1; attempt <= MAX_DRAG_ATTEMPTS; attempt++)
		{
			BankSnapshot.BankStack current = stackByItemId(snapshotReader.read(), itemId);
			if (current == null)
			{
				return ActuatorResult.fail("Item " + itemId + " is not in the bank.");
			}
			if (current.tab() <= 0)
			{
				return ActuatorResult.ok("Item is already in main tab.");
			}

			final int currentSourceTab = current.tab();
			if (currentSourceTab > 9 || tabCount(currentSourceTab) <= 0)
			{
				return ActuatorResult.fail("Source tab " + currentSourceTab + " does not exist.");
			}
			ActuatorResult sourceTabOpen = openTab(currentSourceTab);
			if (!sourceTabOpen.success())
			{
				return sourceTabOpen;
			}

			Rs2ItemModel item = findBankItem(itemId);
			if (item == null)
			{
				return ActuatorResult.fail("Item " + itemId + " is not in the bank.");
			}

			final int beforeMainCount = snapshotReader.read().mainTabCount();
			final int beforeSourceCount = tabCount(currentSourceTab);
			final int originalQuantity = item.getQuantity();
			if (!scrollBankItemIntoView(item.getSlot()))
			{
				lastFailure = "Could not scroll source item into view. " + lastScrollFailure;
				continue;
			}

			Rectangle source = awaitVisibleItemBounds(item.getSlot());
			Rectangle target = visibleTabBounds(BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX);
			if (source == null || target == null)
			{
				lastFailure = boundsFailure(
					"Source or main-tab target had no visible canvas area.",
					Rs2Bank.getItemBounds(item.getSlot()),
					tabBounds(BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX));
				continue;
			}

			Microbot.drag(source, target);
			boolean verified = Global.sleepUntil(() -> {
				if (tabCount(currentSourceTab) >= beforeSourceCount || quantityFor(itemId) != originalQuantity)
				{
					return false;
				}
				try
				{
					return snapshotReader.read().mainTabCount() > beforeMainCount;
				}
				catch (Throwable ignored)
				{
					return false;
				}
			}, 5000);
			if (verified)
			{
				return ActuatorResult.ok("Dragged item to main tab on attempt " + attempt + ".");
			}
			lastFailure = "Main-tab drag was not verified.";
		}
		return ActuatorResult.fail(lastFailure + " Attempts=" + MAX_DRAG_ATTEMPTS + ".");
	}

	ActuatorResult dragItemFromTabToExistingTab(int itemId, int sourceTab, int tabIndex)
	{
		if (!ensureBankOpen())
		{
			return ActuatorResult.fail("Bank is not open.");
		}
		if (tabIndex < 1 || tabIndex > 9 || tabCount(tabIndex) <= 0)
		{
			return ActuatorResult.fail("Destination tab " + tabIndex + " does not exist.");
		}
		if (sourceTab == tabIndex)
		{
			return ActuatorResult.ok("Item is already in destination tab " + tabIndex + ".");
		}

		String lastFailure = "Existing-tab drag was not verified.";
		for (int attempt = 1; attempt <= MAX_DRAG_ATTEMPTS; attempt++)
		{
			BankSnapshot.BankStack current = stackByItemId(snapshotReader.read(), itemId);
			if (current == null)
			{
				return ActuatorResult.fail("Item " + itemId + " is not in the bank.");
			}
			if (current.tab() == tabIndex)
			{
				return ActuatorResult.ok("Item is already in destination tab " + tabIndex + ".");
			}

			final int currentSourceTab = current.tab();
			ActuatorResult sourceTabOpen = openTab(currentSourceTab);
			if (!sourceTabOpen.success())
			{
				return sourceTabOpen;
			}

			Rs2ItemModel item = findBankItem(itemId);
			if (item == null)
			{
				return ActuatorResult.fail("Item " + itemId + " is not in the bank.");
			}

			final int beforeCount = tabCount(tabIndex);
			final int beforeSourceCount = currentSourceTab > 0 ? tabCount(currentSourceTab) : 0;
			final int originalQuantity = item.getQuantity();
			if (!scrollBankItemIntoView(item.getSlot()))
			{
				lastFailure = "Could not scroll source item into view. " + lastScrollFailure;
				continue;
			}

			Rectangle source = awaitVisibleItemBounds(item.getSlot());
			Rectangle target = visibleTabBounds(BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX + tabIndex);
			if (source == null || target == null)
			{
				lastFailure = boundsFailure(
					"Source or destination-tab target had no visible canvas area.",
					Rs2Bank.getItemBounds(item.getSlot()),
					tabBounds(BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX + tabIndex));
				continue;
			}

			Microbot.drag(source, target);
			boolean verified = Global.sleepUntil(() -> {
				if (quantityFor(itemId) != originalQuantity)
				{
					return false;
				}
				try
				{
					BankSnapshot.BankStack moved = stackByItemId(snapshotReader.read(), itemId);
					return moved != null && moved.tab() == tabIndex && tabCount(tabIndex) > beforeCount
						&& (currentSourceTab <= 0
							|| tabCount(currentSourceTab) < beforeSourceCount);
				}
				catch (Throwable ignored)
				{
					return false;
				}
			}, 5000);
			if (verified)
			{
				return ActuatorResult.ok(
					"Dragged item to existing tab " + tabIndex + " on attempt " + attempt + ".");
			}
			BankSnapshot afterAttempt = safeSnapshot();
			BankSnapshot.BankStack afterStack =
				afterAttempt == null ? null : stackByItemId(afterAttempt, itemId);
			lastFailure = "Existing-tab drag was not verified"
				+ " item=" + itemId
				+ " name='" + current.name() + "'"
				+ " sourceTab=" + currentSourceTab
				+ " targetTab=" + tabIndex
				+ " actualTab=" + (afterStack == null ? "missing" : afterStack.tab())
				+ " sourceCount=" + beforeSourceCount + "->"
				+ (currentSourceTab > 0 ? tabCount(currentSourceTab) : 0)
				+ " targetCount=" + beforeCount + "->" + tabCount(tabIndex)
				+ " quantity=" + originalQuantity + "->" + quantityFor(itemId) + ".";
		}
		return ActuatorResult.fail(lastFailure + " Attempts=" + MAX_DRAG_ATTEMPTS + ".");
	}

	FullOrganizeResult runBankTagLayoutDelta(BankTagLayoutPlan plan, boolean forceInsertVariants)
	{
		if (!ensureBankOpen())
		{
			return FullOrganizeResult.fail("Bank is not open.", null, 0, 0);
		}
		if (plan == null)
		{
			return FullOrganizeResult.fail("No layout plan was provided.", safeSnapshot(), 0, 0);
		}
		ActuatorResult insertMode = ensureBankInsertMode();
		if (!insertMode.success())
		{
			return FullOrganizeResult.fail(insertMode.message(), safeSnapshot(), 0, 0);
		}

		BankSnapshot baseline = snapshotReader.read();
		int originalCount = baseline.stackCount();
		Map<Integer, Integer> originalQuantities = quantityMap(baseline);
		if (forceInsertVariants)
		{
			cacheLayoutItemNames(plan.tabs());
		}
		int createdTabs = 0;
		int moved = 0;
		int sorted = 0;
		List<String> steps = new ArrayList<>();

		Map<Integer, List<BankTagLayoutMoveAction>> actionsByTab = layoutActionsByTargetTab(plan.actions());
		List<BankTagLayoutMoveAction> mainActions = actionsByTab.get(0);
		if (mainActions != null && !mainActions.isEmpty())
		{
			for (BankTagLayoutMoveAction action : mainActions)
			{
				if (Thread.currentThread().isInterrupted())
				{
					return FullOrganizeResult.fail("Layout organize interrupted.", safeSnapshot(), createdTabs, moved);
				}

				BankSnapshot.BankStack currentStack = stackByItemId(snapshotReader.read(), action.itemId());
				if (currentStack == null)
				{
					return FullOrganizeResult.fail("Could not find " + action.name()
						+ " before moving it to main.", safeSnapshot(), createdTabs, moved);
				}

				ActuatorResult move = dragItemFromTabToMainTab(action.itemId(), currentStack.tab());
				steps.add("Main: " + move.message());
				if (!move.success())
				{
					return FullOrganizeResult.fail(joinSteps(steps), safeSnapshot(), createdTabs, moved);
				}
				moved++;

				BankSnapshot afterMove = snapshotReader.read();
				String verificationError = verifySnapshotUnchanged(originalCount, originalQuantities, afterMove);
				if (verificationError != null)
				{
					return FullOrganizeResult.fail("After moving " + action.name() + " to main: "
						+ verificationError, afterMove, createdTabs, moved);
				}
			}
		}

		for (BankTagLayoutTab tab : plan.tabs())
		{
			List<BankTagLayoutMoveAction> actions = actionsByTab.get(tab.tabIndex());
			if (actions == null || actions.isEmpty())
			{
				continue;
			}
			if (Thread.currentThread().isInterrupted())
			{
				return FullOrganizeResult.fail("Layout organize interrupted.", safeSnapshot(), createdTabs, moved);
			}

			int startIndex = 0;
			if (tabCount(tab.tabIndex()) <= 0)
			{
				int appendTab = realTabCount() + 1;
				if (tab.tabIndex() != appendTab)
				{
					return FullOrganizeResult.fail("Cannot create missing layout tab " + tab.tabIndex()
						+ " (" + tab.name() + ") because the next appendable tab is " + appendTab + ".",
						safeSnapshot(), createdTabs, moved);
				}

				BankTagLayoutMoveAction seed = actions.get(0);
				BankSnapshot.BankStack currentSeed = stackByItemId(snapshotReader.read(), seed.itemId());
				if (currentSeed == null)
				{
					return FullOrganizeResult.fail("Could not find " + seed.name()
						+ " before creating layout tab " + tab.name() + ".", safeSnapshot(), createdTabs, moved);
				}

				ActuatorResult createTab = dragItemFromTabToNewTab(seed.itemId(), currentSeed.tab());
				steps.add(tab.name() + ": " + createTab.message());
				if (!createTab.success())
				{
					return FullOrganizeResult.fail(joinSteps(steps), safeSnapshot(), createdTabs, moved);
				}
				createdTabs++;
				moved++;
				startIndex = 1;

				BankSnapshot afterSeed = snapshotReader.read();
				String verificationError = verifySnapshotUnchanged(originalCount, originalQuantities, afterSeed);
				if (verificationError != null)
				{
					return FullOrganizeResult.fail("After creating layout tab " + tab.name() + ": "
						+ verificationError, afterSeed, createdTabs, moved);
				}
				if (tabCount(tab.tabIndex()) != 1)
				{
					return FullOrganizeResult.fail("Expected layout tab " + tab.tabIndex()
						+ " count 1 after seed, got " + tabCount(tab.tabIndex()) + ".", afterSeed, createdTabs, moved);
				}
			}

			for (int i = startIndex; i < actions.size(); i++)
			{
				if (Thread.currentThread().isInterrupted())
				{
					return FullOrganizeResult.fail("Layout organize interrupted.", safeSnapshot(), createdTabs, moved);
				}

				BankTagLayoutMoveAction action = actions.get(i);
				BankSnapshot.BankStack currentStack = stackByItemId(snapshotReader.read(), action.itemId());
				if (currentStack == null)
				{
					return FullOrganizeResult.fail("Could not find " + action.name()
						+ " before moving it to " + tab.name() + ".", safeSnapshot(), createdTabs, moved);
				}
				if (currentStack.tab() == tab.tabIndex())
				{
					continue;
				}

				ActuatorResult move = dragItemFromTabToExistingTab(action.itemId(), currentStack.tab(), tab.tabIndex());
				steps.add(tab.name() + ": " + move.message());
				if (!move.success())
				{
					return FullOrganizeResult.fail(joinSteps(steps), safeSnapshot(), createdTabs, moved);
				}
				moved++;

				BankSnapshot afterMove = snapshotReader.read();
				String verificationError = verifySnapshotUnchanged(originalCount, originalQuantities, afterMove);
				if (verificationError != null)
				{
					return FullOrganizeResult.fail("After moving " + action.name() + ": "
						+ verificationError, afterMove, createdTabs, moved);
				}
			}
		}

		for (BankTagLayoutTab tab : plan.tabs())
		{
			if (Thread.currentThread().isInterrupted())
			{
				return FullOrganizeResult.fail("Layout sort interrupted.", safeSnapshot(), createdTabs, moved + sorted);
			}

			SortResult sort = sortTabByLayout(tab, forceInsertVariants, originalCount, originalQuantities);
			if (!sort.success())
			{
				return FullOrganizeResult.fail(sort.message(), safeSnapshot(), createdTabs, moved + sorted);
			}
			sorted += sort.moves();
		}

		BankSnapshot finalSnapshot = snapshotReader.read();
		String verificationError = verifySnapshotUnchanged(originalCount, originalQuantities, finalSnapshot);
		if (verificationError != null)
		{
			return FullOrganizeResult.fail(verificationError, finalSnapshot, createdTabs, moved);
		}

		return FullOrganizeResult.ok("Layout delta moved " + moved + " stacks, sorted " + sorted
			+ " positions, and created " + createdTabs
			+ " missing tabs. Bank count/quantities verified.", finalSnapshot, createdTabs, moved + sorted);
	}

	private SortResult sortTabByLayout(
		BankTagLayoutTab tab,
		boolean forceInsertVariants,
		int originalCount,
		Map<Integer, Integer> originalQuantities)
	{
		if (tabCount(tab.tabIndex()) <= 0)
		{
			return SortResult.ok("Tab " + tab.tabIndex() + " does not exist; no sort needed.", 0);
		}

		ActuatorResult open = openTab(tab.tabIndex());
		if (!open.success())
		{
			return SortResult.fail(open.message(), 0);
		}

		ActuatorResult insertMode = ensureBankInsertMode();
		if (!insertMode.success())
		{
			return SortResult.fail(insertMode.message(), 0);
		}

		int moves = 0;
		for (int targetPosition = 0; ; targetPosition++)
		{
			BankSnapshot snapshot = snapshotReader.read();
			List<BankSnapshot.BankStack> tabStacks = tabStacks(snapshot, tab.tabIndex());
			List<Integer> desiredPresent = desiredPresentItemIds(tab, tabStacks, forceInsertVariants);
			if (targetPosition >= desiredPresent.size())
			{
				return SortResult.ok("Sorted tab " + tab.tabIndex() + ".", moves);
			}

			int desiredItemId = desiredPresent.get(targetPosition);
			if (targetPosition >= tabStacks.size())
			{
				return SortResult.fail("Tab " + tab.tabIndex() + " has fewer stacks than expected while sorting.", moves);
			}
			if (tabStacks.get(targetPosition).itemId() == desiredItemId)
			{
				continue;
			}

			int sourcePosition = indexOfItemId(tabStacks, desiredItemId);
			if (sourcePosition < 0)
			{
				return SortResult.fail("Could not find item " + desiredItemId + " in tab " + tab.tabIndex()
					+ " while sorting.", moves);
			}
			if (sourcePosition < targetPosition)
			{
				return SortResult.fail("Sorting prefix drifted in tab " + tab.tabIndex() + ".", moves);
			}

			BankSnapshot.BankStack source = tabStacks.get(sourcePosition);
			BankSnapshot.BankStack target = tabStacks.get(targetPosition);
			ActuatorResult drag = dragItemWithinOpenTab(source, target);
			if (!drag.success())
			{
				return SortResult.fail("Tab " + tab.tabIndex() + ": " + drag.message(), moves);
			}
			moves++;

			int verifiedPrefixLength = targetPosition + 1;
			boolean sortedPrefix = Global.sleepUntil(() -> {
				BankSnapshot afterMove = snapshotReader.read();
				return verifySnapshotUnchanged(originalCount, originalQuantities, afterMove) == null
					&& isOrderedPrefix(afterMove, tab, forceInsertVariants, verifiedPrefixLength);
			}, 5000);
			if (!sortedPrefix)
			{
				BankSnapshot afterMove = snapshotReader.read();
				String unchangedError = verifySnapshotUnchanged(originalCount, originalQuantities, afterMove);
				if (unchangedError != null)
				{
					return SortResult.fail("After sorting tab " + tab.tabIndex() + ": " + unchangedError, moves);
				}
				return SortResult.fail("Tab " + tab.tabIndex() + " order was not verified after moving "
					+ source.name() + ".", moves);
			}
		}
	}

	private ActuatorResult dragItemWithinOpenTab(BankSnapshot.BankStack sourceStack, BankSnapshot.BankStack targetStack)
	{
		if (!scrollBankItemIntoView(sourceStack.slot()))
		{
			return ActuatorResult.fail("Could not scroll source item into view. " + lastScrollFailure);
		}

		Rectangle source = awaitVisibleItemBounds(sourceStack.slot());
		Rectangle target = visibleBankItemBounds(targetStack.slot());
		if (source == null || target == null)
		{
			return ActuatorResult.fail(boundsFailure(
				"Source or target slot had no visible canvas area.",
				Rs2Bank.getItemBounds(sourceStack.slot()),
				Rs2Bank.getItemBounds(targetStack.slot())));
		}

		Microbot.drag(source, target);
		return ActuatorResult.ok("Inserted " + sourceStack.name() + " before " + targetStack.name() + ".");
	}

	int realTabCount()
	{
		int count = 0;
		for (int i = 1; i <= 9; i++)
		{
			if (tabCount(i) > 0)
			{
				count = i;
			}
		}
		return count;
	}

	int tabCount(int tabIndex)
	{
		if (tabIndex < 1 || tabIndex > TAB_COUNT_VARBITS.length)
		{
			return 0;
		}
		return Microbot.getClientThread().runOnClientThreadOptional(() ->
			client.getVarbitValue(TAB_COUNT_VARBITS[tabIndex - 1])).orElse(0);
	}

	int bankRearrangeMode()
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() ->
			client.getVarbitValue(Varbits.BANK_REARRANGE_MODE)).orElse(-1);
	}

	int quantityFor(int itemId)
	{
		Rs2ItemModel item = findBankItem(itemId);
		return item == null ? 0 : item.getQuantity();
	}

	private static Rs2ItemModel findBankItem(int itemId)
	{
		return Rs2Bank.bankItems().stream()
			.filter(item -> item.getId() == itemId)
			.min(Comparator.comparingInt(Rs2ItemModel::getSlot))
			.orElse(null);
	}

	private int newTabTargetDynamicIndex()
	{
		return BANK_TAB_CONTAINER_DYNAMIC_MAIN_INDEX + realTabCount() + 1;
	}

	private static Widget tabWidget(int dynamicIndex)
	{
		List<Widget> tabs = Rs2Bank.getTabs();
		if (dynamicIndex < 0 || dynamicIndex >= tabs.size())
		{
			return null;
		}
		return tabs.get(dynamicIndex);
	}

	private static Rectangle tabBounds(int dynamicIndex)
	{
		Widget tab = tabWidget(dynamicIndex);
		return tab == null ? null : tab.getBounds();
	}

	private static Rectangle visibleTabBounds(int dynamicIndex)
	{
		return visibleCanvasBounds(tabBounds(dynamicIndex));
	}

	private Rectangle awaitVisibleItemBounds(int slot)
	{
		Global.sleepUntil(() -> visibleBankItemBounds(slot) != null, 2500);
		return visibleBankItemBounds(slot);
	}

	private boolean scrollBankItemIntoView(int slot)
	{
		lastScrollFailure = "";
		Rs2Bank.scrollBankToSlot(slot);
		for (int attempt = 0; attempt < MAX_SCROLL_ATTEMPTS; attempt++)
		{
			if (Thread.currentThread().isInterrupted())
			{
				lastScrollFailure = "Scroll interrupted.";
				return false;
			}

			BankItemView view = readBankItemView(slot);
			if (view == null)
			{
				lastScrollFailure = "No bank item widget was available for slot=" + slot
					+ " tab=" + Rs2Bank.getCurrentTab() + ".";
				Global.sleep(250);
				continue;
			}
			if (clipToViewport(view.itemBounds, view.viewportBounds) != null)
			{
				return true;
			}

			int requestedScroll = scrollTargetFor(
				view.itemBounds,
				view.viewportBounds,
				view.scrollY);

			int appliedScroll = applyBankScroll(requestedScroll);
			if (appliedScroll < 0)
			{
				lastScrollFailure = "Could not apply bank scroll for slot=" + slot + " "
					+ view.describe(Rs2Bank.getCurrentTab()) + ".";
				Global.sleep(250);
				continue;
			}
			boolean visible = Global.sleepUntil(() -> visibleBankItemBounds(slot) != null, 1500);
			if (visible)
			{
				return true;
			}

			lastScrollFailure = "Item remained outside the bank viewport after attempt="
				+ (attempt + 1) + "/" + MAX_SCROLL_ATTEMPTS
				+ " requestedScroll=" + requestedScroll
				+ " appliedScroll=" + appliedScroll
				+ " " + view.describe(Rs2Bank.getCurrentTab()) + ".";

			// Re-run the bundled helper as a layout refresh fallback. Tab switches can
			// update the selected varbit before the dynamic item children are reflowed.
			Rs2Bank.scrollBankToSlot(slot);
			Global.sleep(250);
		}
		return visibleBankItemBounds(slot) != null;
	}

	private BankItemView readBankItemView(int slot)
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() -> {
			Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS);
			if (container == null)
			{
				return null;
			}

			Widget[] items = container.getDynamicChildren();
			if (items == null || slot < 0 || slot >= items.length || items[slot] == null)
			{
				return null;
			}

			Rectangle viewport = container.getBounds().intersection(
				new Rectangle(0, 0, client.getCanvasWidth(), client.getCanvasHeight()));
			if (viewport.width < 4 || viewport.height < 4)
			{
				return null;
			}

			return new BankItemView(
				items[slot].getBounds(),
				viewport,
				container.getScrollY(),
				container.getScrollHeight(),
				container.getHeight());
		}).orElse(null);
	}

	private int applyBankScroll(int requestedScroll)
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() -> {
			Widget container = client.getWidget(InterfaceID.Bankmain.ITEMS);
			if (container == null)
			{
				return -1;
			}

			int scrollY = Math.max(0, requestedScroll);

			client.setVarcIntValue(VarClientInt.BANK_SCROLL, scrollY);
			container.setScrollY(scrollY);
			client.runScript(
				ScriptID.UPDATE_SCROLLBAR,
				InterfaceID.Bankmain.SCROLLBAR,
				InterfaceID.Bankmain.ITEMS,
				scrollY);
			return scrollY;
		}).orElse(-1);
	}

	private Rectangle visibleBankItemBounds(int slot)
	{
		BankItemView view = readBankItemView(slot);
		return view == null ? null : clipToViewport(view.itemBounds, view.viewportBounds);
	}

	static int scrollTargetFor(
		Rectangle itemBounds,
		Rectangle viewportBounds,
		int currentScroll)
	{
		if (itemBounds == null || viewportBounds == null)
		{
			return currentScroll;
		}

		int target = currentScroll;
		int viewportTop = viewportBounds.y + BANK_ITEM_VIEWPORT_MARGIN;
		int viewportBottom = viewportBounds.y + viewportBounds.height - BANK_ITEM_VIEWPORT_MARGIN;
		if (itemBounds.y < viewportTop)
		{
			target += itemBounds.y - viewportTop;
		}
		else if (itemBounds.y + itemBounds.height > viewportBottom)
		{
			target += itemBounds.y + itemBounds.height - viewportBottom;
		}

		target = Math.max(0, target);
		return target;
	}

	static Rectangle clipToViewport(Rectangle rectangle, Rectangle viewport)
	{
		if (rectangle == null || viewport == null)
		{
			return null;
		}

		Rectangle safeViewport = new Rectangle(
			viewport.x + BANK_ITEM_VIEWPORT_MARGIN,
			viewport.y + BANK_ITEM_VIEWPORT_MARGIN,
			Math.max(0, viewport.width - BANK_ITEM_VIEWPORT_MARGIN * 2),
			Math.max(0, viewport.height - BANK_ITEM_VIEWPORT_MARGIN * 2));
		Rectangle visible = rectangle.intersection(safeViewport);
		int minimumVisibleWidth = Math.min(12, rectangle.width);
		int minimumVisibleHeight = Math.min(12, rectangle.height);
		if (visible.width < minimumVisibleWidth || visible.height < minimumVisibleHeight)
		{
			return null;
		}

		int insetX = Math.min(2, Math.max(0, (visible.width - 1) / 2));
		int insetY = Math.min(2, Math.max(0, (visible.height - 1) / 2));
		return new Rectangle(
			visible.x + insetX,
			visible.y + insetY,
			visible.width - insetX * 2,
			visible.height - insetY * 2);
	}

	static Rectangle clipToCanvas(Rectangle rectangle, int canvasWidth, int canvasHeight)
	{
		if (rectangle == null || canvasWidth <= 0 || canvasHeight <= 0)
		{
			return null;
		}

		Rectangle visible = rectangle.intersection(new Rectangle(0, 0, canvasWidth, canvasHeight));
		if (visible.width < 4 || visible.height < 4)
		{
			return null;
		}

		int insetX = Math.min(2, Math.max(0, (visible.width - 1) / 2));
		int insetY = Math.min(2, Math.max(0, (visible.height - 1) / 2));
		return new Rectangle(
			visible.x + insetX,
			visible.y + insetY,
			visible.width - insetX * 2,
			visible.height - insetY * 2);
	}

	private static Rectangle visibleCanvasBounds(Rectangle rectangle)
	{
		return clipToCanvas(
			rectangle,
			Microbot.getClient().getCanvasWidth(),
			Microbot.getClient().getCanvasHeight());
	}

	private static String boundsFailure(String reason, Rectangle source, Rectangle target)
	{
		return reason
			+ " source=" + rectangleText(source)
			+ " target=" + rectangleText(target)
			+ " canvas=" + Microbot.getClient().getCanvasWidth()
			+ "x" + Microbot.getClient().getCanvasHeight();
	}

	private static String rectangleText(Rectangle rectangle)
	{
		if (rectangle == null)
		{
			return "null";
		}
		return rectangle.x + "," + rectangle.y + "," + rectangle.width + "," + rectangle.height;
	}

	private static final class BankItemView
	{
		private final Rectangle itemBounds;
		private final Rectangle viewportBounds;
		private final int scrollY;
		private final int scrollHeight;
		private final int viewportHeight;

		private BankItemView(
			Rectangle itemBounds,
			Rectangle viewportBounds,
			int scrollY,
			int scrollHeight,
			int viewportHeight)
		{
			this.itemBounds = itemBounds;
			this.viewportBounds = viewportBounds;
			this.scrollY = scrollY;
			this.scrollHeight = scrollHeight;
			this.viewportHeight = viewportHeight;
		}

		private String describe(int currentTab)
		{
			return "tab=" + currentTab
				+ " item=" + rectangleText(itemBounds)
				+ " viewport=" + rectangleText(viewportBounds)
				+ " scrollY=" + scrollY
				+ " scrollHeight=" + scrollHeight
				+ " viewportHeight=" + viewportHeight;
		}
	}

	private static String joinSteps(List<String> steps)
	{
		return String.join(" ", steps);
	}

	private BankSnapshot safeSnapshot()
	{
		try
		{
			return snapshotReader.read();
		}
		catch (Throwable ignored)
		{
			return null;
		}
	}

	private static Map<Integer, Integer> quantityMap(BankSnapshot snapshot)
	{
		Map<Integer, Integer> quantities = new HashMap<>();
		for (BankSnapshot.BankStack stack : snapshot.items())
		{
			quantities.merge(stack.itemId(), stack.quantity(), Integer::sum);
		}
		return quantities;
	}

	private static BankSnapshot.BankStack stackByItemId(BankSnapshot snapshot, int itemId)
	{
		for (BankSnapshot.BankStack stack : snapshot.items())
		{
			if (stack.itemId() == itemId)
			{
				return stack;
			}
		}
		return null;
	}

	private static Map<Integer, List<BankTagLayoutMoveAction>> layoutActionsByTargetTab(List<BankTagLayoutMoveAction> actions)
	{
		Map<Integer, List<BankTagLayoutMoveAction>> actionsByTab = new HashMap<>();
		for (BankTagLayoutMoveAction action : actions)
		{
			actionsByTab.computeIfAbsent(action.targetTab(), ignored -> new ArrayList<>()).add(action);
		}
		return actionsByTab;
	}

	private static List<BankSnapshot.BankStack> tabStacks(BankSnapshot snapshot, int tabIndex)
	{
		List<BankSnapshot.BankStack> stacks = new ArrayList<>();
		for (BankSnapshot.BankStack stack : snapshot.items())
		{
			if (stack.tab() == tabIndex)
			{
				stacks.add(stack);
			}
		}
		stacks.sort(Comparator.comparingInt(BankSnapshot.BankStack::allItemsIndex));
		return stacks;
	}

	private List<Integer> desiredPresentItemIds(
		BankTagLayoutTab tab,
		List<BankSnapshot.BankStack> tabStacks,
		boolean forceInsertVariants)
	{
		Map<Integer, BankSnapshot.BankStack> present = new HashMap<>();
		for (BankSnapshot.BankStack stack : tabStacks)
		{
			present.putIfAbsent(stack.itemId(), stack);
		}

		if (forceInsertVariants)
		{
			return desiredPresentItemIdsWithForcedVariants(tab, present);
		}

		List<Integer> desired = new ArrayList<>();
		Set<Integer> added = new HashSet<>();
		for (int itemId : tab.orderedItemIds())
		{
			if (present.containsKey(itemId) && added.add(itemId))
			{
				desired.add(itemId);
			}
		}
		return desired;
	}

	private List<Integer> desiredPresentItemIdsWithForcedVariants(
		BankTagLayoutTab tab,
		Map<Integer, BankSnapshot.BankStack> present)
	{
		Map<String, List<BankSnapshot.BankStack>> presentVariantsByBase = new HashMap<>();
		for (BankSnapshot.BankStack stack : present.values())
		{
			Variant variant = Variant.fromName(stack.name());
			if (variant != null)
			{
				presentVariantsByBase.computeIfAbsent(variant.baseName(), ignored -> new ArrayList<>()).add(stack);
			}
		}
		for (List<BankSnapshot.BankStack> variants : presentVariantsByBase.values())
		{
			variants.sort((left, right) -> {
				Variant leftVariant = Variant.fromName(left.name());
				Variant rightVariant = Variant.fromName(right.name());
				int leftCharge = leftVariant == null ? -1 : leftVariant.charge();
				int rightCharge = rightVariant == null ? -1 : rightVariant.charge();
				int chargeCompare = Integer.compare(rightCharge, leftCharge);
				return chargeCompare != 0 ? chargeCompare : Integer.compare(left.itemId(), right.itemId());
			});
		}

		List<Integer> desired = new ArrayList<>();
		Set<Integer> added = new HashSet<>();
		for (int itemId : tab.orderedItemIds())
		{
			if (added.contains(itemId))
			{
				continue;
			}

			Variant csvVariant = Variant.fromName(itemName(itemId));
			if (csvVariant != null)
			{
				List<BankSnapshot.BankStack> family = presentVariantsByBase.get(csvVariant.baseName());
				if (family != null && !family.isEmpty())
				{
					for (BankSnapshot.BankStack variantStack : family)
					{
						if (added.add(variantStack.itemId()))
						{
							desired.add(variantStack.itemId());
						}
					}
					continue;
				}
			}

			if (present.containsKey(itemId) && added.add(itemId))
			{
				desired.add(itemId);
			}
		}
		return desired;
	}

	private static int indexOfItemId(List<BankSnapshot.BankStack> stacks, int itemId)
	{
		for (int i = 0; i < stacks.size(); i++)
		{
			if (stacks.get(i).itemId() == itemId)
			{
				return i;
			}
		}
		return -1;
	}

	private String itemName(int itemId)
	{
		String cached = itemNameCache.get(itemId);
		if (cached != null)
		{
			return cached;
		}

		String name = Microbot.getClientThread().runOnClientThreadOptional(() -> itemNameOnClientThread(itemId)).orElse("");
		itemNameCache.put(itemId, name);
		return name;
	}

	private void cacheLayoutItemNames(List<BankTagLayoutTab> tabs)
	{
		Set<Integer> missing = new HashSet<>();
		for (BankTagLayoutTab tab : tabs)
		{
			for (int itemId : tab.orderedItemIds())
			{
				if (!itemNameCache.containsKey(itemId))
				{
					missing.add(itemId);
				}
			}
		}
		if (missing.isEmpty())
		{
			return;
		}

		Map<Integer, String> names = Microbot.getClientThread().runOnClientThreadOptional(() -> {
			Map<Integer, String> resolved = new HashMap<>();
			for (int itemId : missing)
			{
				resolved.put(itemId, itemNameOnClientThread(itemId));
			}
			return resolved;
		}).orElse(null);
		if (names != null)
		{
			itemNameCache.putAll(names);
		}
	}

	private String itemNameOnClientThread(int itemId)
	{
		try
		{
			ItemComposition composition = itemManager.getItemComposition(itemId);
			String name = composition.getName();
			return name == null ? "" : name;
		}
		catch (Throwable ignored)
		{
			return "";
		}
	}

	private boolean isOrderedPrefix(
		BankSnapshot snapshot,
		BankTagLayoutTab tab,
		boolean forceInsertVariants,
		int prefixLength)
	{
		List<BankSnapshot.BankStack> stacks = tabStacks(snapshot, tab.tabIndex());
		List<Integer> desired = desiredPresentItemIds(tab, stacks, forceInsertVariants);
		if (desired.size() < prefixLength || stacks.size() < prefixLength)
		{
			return false;
		}
		for (int i = 0; i < prefixLength; i++)
		{
			if (stacks.get(i).itemId() != desired.get(i))
			{
				return false;
			}
		}
		return true;
	}

	private static String verifySnapshotUnchanged(int expectedCount, Map<Integer, Integer> expectedQuantities, BankSnapshot snapshot)
	{
		if (snapshot.stackCount() != expectedCount)
		{
			return "bank stack count changed from " + expectedCount + " to " + snapshot.stackCount() + ".";
		}
		Map<Integer, Integer> actualQuantities = quantityMap(snapshot);
		if (!expectedQuantities.equals(actualQuantities))
		{
			return "item quantities changed.";
		}
		return null;
	}

	private static final class Variant
	{
		private final String baseName;
		private final int charge;

		private Variant(String baseName, int charge)
		{
			this.baseName = baseName;
			this.charge = charge;
		}

		static Variant fromName(String name)
		{
			if (name == null)
			{
				return null;
			}

			String trimmed = name.trim();
			if (!trimmed.endsWith(")"))
			{
				return null;
			}

			int open = trimmed.lastIndexOf('(');
			if (open <= 0 || open + 1 >= trimmed.length() - 1)
			{
				return null;
			}

			String chargeText = trimmed.substring(open + 1, trimmed.length() - 1);
			for (int i = 0; i < chargeText.length(); i++)
			{
				if (!Character.isDigit(chargeText.charAt(i)))
				{
					return null;
				}
			}

			int charge;
			try
			{
				charge = Integer.parseInt(chargeText);
			}
			catch (NumberFormatException ex)
			{
				return null;
			}
			if (charge <= 0)
			{
				return null;
			}

			String baseName = trimmed.substring(0, open).trim().toLowerCase();
			return baseName.isEmpty() ? null : new Variant(baseName, charge);
		}

		String baseName()
		{
			return baseName;
		}

		int charge()
		{
			return charge;
		}
	}

	static final class ActuatorResult
	{
		private final boolean success;
		private final String message;

		private ActuatorResult(boolean success, String message)
		{
			this.success = success;
			this.message = message;
		}

		static ActuatorResult ok(String message)
		{
			return new ActuatorResult(true, message);
		}

		static ActuatorResult fail(String message)
		{
			return new ActuatorResult(false, message);
		}

		boolean success()
		{
			return success;
		}

		String message()
		{
			return message;
		}
	}

	private static final class SortResult
	{
		private final boolean success;
		private final String message;
		private final int moves;

		private SortResult(boolean success, String message, int moves)
		{
			this.success = success;
			this.message = message;
			this.moves = moves;
		}

		static SortResult ok(String message, int moves)
		{
			return new SortResult(true, message, moves);
		}

		static SortResult fail(String message, int moves)
		{
			return new SortResult(false, message, moves);
		}

		boolean success()
		{
			return success;
		}

		String message()
		{
			return message;
		}

		int moves()
		{
			return moves;
		}
	}

	static final class FullOrganizeResult
	{
		private final boolean success;
		private final String message;
		private final BankSnapshot finalSnapshot;
		private final int createdTabs;
		private final int movedStacks;

		private FullOrganizeResult(boolean success, String message, BankSnapshot finalSnapshot, int createdTabs, int movedStacks)
		{
			this.success = success;
			this.message = message;
			this.finalSnapshot = finalSnapshot;
			this.createdTabs = createdTabs;
			this.movedStacks = movedStacks;
		}

		static FullOrganizeResult ok(String message, BankSnapshot finalSnapshot, int createdTabs, int movedStacks)
		{
			return new FullOrganizeResult(true, message, finalSnapshot, createdTabs, movedStacks);
		}

		static FullOrganizeResult fail(String message, BankSnapshot finalSnapshot, int createdTabs, int movedStacks)
		{
			return new FullOrganizeResult(false, message, finalSnapshot, createdTabs, movedStacks);
		}

		boolean success()
		{
			return success;
		}

		String message()
		{
			return message;
		}

		BankSnapshot finalSnapshot()
		{
			return finalSnapshot;
		}

		int createdTabs()
		{
			return createdTabs;
		}

		int movedStacks()
		{
			return movedStacks;
		}
	}
}
