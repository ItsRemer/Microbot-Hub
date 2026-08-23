/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved. Redistribution and use in source and binary forms, with
 * or without modification, are permitted provided the copyright notice is kept.
 */
package net.runelite.client.plugins.microbot.bankorganizer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Learns practical category destinations from items the player places in real bank tabs.
 *
 * <p>A seed, spore, or acorn in a real tab acts as the farming anchor. Manual CSV
 * assignments always win, while unassigned farming items are appended to the inferred tab.</p>
 */
final class BankCategoryLayoutInferer
{
	private static final Set<String> HERBS = Set.of(
		"guam leaf",
		"marrentill",
		"tarromin",
		"harralander",
		"ranarr weed",
		"toadflax",
		"irit leaf",
		"avantoe",
		"kwuarm",
		"snapdragon",
		"cadantine",
		"lantadyme",
		"dwarf weed",
		"torstol",
		"huasca");

	private static final Set<String> FARMING_SUPPLIES = Set.of(
		"plant cure",
		"rake",
		"seed dibber",
		"spade",
		"gardening trowel",
		"secateurs",
		"magic secateurs",
		"plant pot",
		"empty plant pot",
		"bottomless compost bucket",
		"bucket",
		"volcanic ash",
		"herb sack",
		"open herb sack",
		"seed box",
		"gricoller's can");

	Result infer(BankSnapshot snapshot, List<BankTagLayoutTab> configuredTabs)
	{
		List<BankTagLayoutTab> configured = configuredTabs == null
			? Collections.emptyList()
			: configuredTabs;
		Anchor anchor = findFarmingAnchor(snapshot);
		if (anchor == null)
		{
			return new Result(configured, 0, 0, 0);
		}

		Map<Integer, Integer> manualTabByItemId = new HashMap<>();
		BankTagLayoutTab target = null;
		for (BankTagLayoutTab tab : configured)
		{
			if (tab.tabIndex() == anchor.tabIndex)
			{
				target = tab;
			}
			for (int itemId : tab.orderedItemIds())
			{
				manualTabByItemId.putIfAbsent(itemId, tab.tabIndex());
			}
		}

		List<BankSnapshot.BankStack> farmingStacks = new ArrayList<>();
		for (BankSnapshot.BankStack stack : snapshot.items())
		{
			if (!isFarmingItem(stack.name()))
			{
				continue;
			}

			Integer manualTab = manualTabByItemId.get(stack.itemId());
			if (manualTab != null && manualTab != anchor.tabIndex)
			{
				continue;
			}
			farmingStacks.add(stack);
		}
		farmingStacks.sort(
			Comparator.comparingInt((BankSnapshot.BankStack stack) -> farmingRank(stack.name()))
				.thenComparing(stack -> normalize(stack.name()))
				.thenComparingInt(BankSnapshot.BankStack::itemId));

		LinkedHashSet<Integer> mergedItemIds = new LinkedHashSet<>();
		if (target != null)
		{
			mergedItemIds.addAll(target.orderedItemIds());
		}
		int before = mergedItemIds.size();
		for (BankSnapshot.BankStack stack : farmingStacks)
		{
			mergedItemIds.add(stack.itemId());
		}
		int inferredItems = mergedItemIds.size() - before;
		if (mergedItemIds.isEmpty())
		{
			return new Result(configured, 0, 0, anchor.candidateTabs);
		}

		BankTagLayoutTab inferredTab = target == null
			? new BankTagLayoutTab(
				anchor.tabIndex,
				"Farming (auto)",
				anchor.itemId,
				new ArrayList<>(mergedItemIds))
			: new BankTagLayoutTab(
				target.tabIndex(),
				target.name(),
				target.iconItemId() > 0 ? target.iconItemId() : anchor.itemId,
				new ArrayList<>(mergedItemIds));

		List<BankTagLayoutTab> mergedTabs = new ArrayList<>();
		for (BankTagLayoutTab tab : configured)
		{
			if (tab.tabIndex() != anchor.tabIndex)
			{
				mergedTabs.add(tab);
			}
		}
		mergedTabs.add(inferredTab);
		mergedTabs.sort(Comparator.comparingInt(BankTagLayoutTab::tabIndex));
		return new Result(mergedTabs, anchor.tabIndex, inferredItems, anchor.candidateTabs);
	}

	private static Anchor findFarmingAnchor(BankSnapshot snapshot)
	{
		Map<Integer, Integer> anchorsPerTab = new HashMap<>();
		Map<Integer, Integer> firstAnchorItemByTab = new HashMap<>();
		for (BankSnapshot.BankStack stack : snapshot.items())
		{
			if (stack.tab() < 1 || stack.tab() > 9 || !isSeedAnchor(stack.name()))
			{
				continue;
			}

			anchorsPerTab.merge(stack.tab(), 1, Integer::sum);
			firstAnchorItemByTab.putIfAbsent(stack.tab(), stack.itemId());
		}
		if (anchorsPerTab.isEmpty())
		{
			return null;
		}

		int bestTab = 0;
		int bestCount = -1;
		for (Map.Entry<Integer, Integer> entry : anchorsPerTab.entrySet())
		{
			if (entry.getValue() > bestCount
				|| (entry.getValue() == bestCount && entry.getKey() < bestTab))
			{
				bestTab = entry.getKey();
				bestCount = entry.getValue();
			}
		}
		return new Anchor(
			bestTab,
			firstAnchorItemByTab.get(bestTab),
			anchorsPerTab.size());
	}

	static boolean isSeedAnchor(String itemName)
	{
		String name = normalize(itemName);
		return name.endsWith(" seed")
			|| name.endsWith(" seeds")
			|| name.endsWith(" spore")
			|| name.endsWith(" spores")
			|| "acorn".equals(name)
			|| name.endsWith(" acorn")
			|| "seed pack".equals(name);
	}

	static boolean isFarmingItem(String itemName)
	{
		String name = normalize(itemName);
		if (name.isEmpty() || isSeedAnchor(name))
		{
			return !name.isEmpty();
		}

		String cleanName = name.startsWith("grimy ") ? name.substring("grimy ".length()) : name;
		return HERBS.contains(cleanName)
			|| name.endsWith(" sapling")
			|| name.endsWith(" seedling")
			|| name.contains("compost")
			|| name.startsWith("watering can")
			|| FARMING_SUPPLIES.contains(name);
	}

	private static int farmingRank(String itemName)
	{
		String name = normalize(itemName);
		if (isSeedAnchor(name))
		{
			return 0;
		}
		String cleanName = name.startsWith("grimy ") ? name.substring("grimy ".length()) : name;
		if (HERBS.contains(cleanName))
		{
			return 1;
		}
		if (name.endsWith(" sapling") || name.endsWith(" seedling"))
		{
			return 2;
		}
		if (name.contains("compost"))
		{
			return 3;
		}
		return 4;
	}

	private static String normalize(String itemName)
	{
		return itemName == null ? "" : itemName.trim().toLowerCase(Locale.ROOT);
	}

	static final class Result
	{
		private final List<BankTagLayoutTab> tabs;
		private final int farmingTabIndex;
		private final int inferredItemCount;
		private final int candidateTabCount;

		private Result(
			List<BankTagLayoutTab> tabs,
			int farmingTabIndex,
			int inferredItemCount,
			int candidateTabCount)
		{
			this.tabs = Collections.unmodifiableList(new ArrayList<>(tabs));
			this.farmingTabIndex = farmingTabIndex;
			this.inferredItemCount = inferredItemCount;
			this.candidateTabCount = candidateTabCount;
		}

		List<BankTagLayoutTab> tabs()
		{
			return tabs;
		}

		int farmingTabIndex()
		{
			return farmingTabIndex;
		}

		int inferredItemCount()
		{
			return inferredItemCount;
		}

		int candidateTabCount()
		{
			return candidateTabCount;
		}
	}

	private static final class Anchor
	{
		private final int tabIndex;
		private final int itemId;
		private final int candidateTabs;

		private Anchor(int tabIndex, int itemId, int candidateTabs)
		{
			this.tabIndex = tabIndex;
			this.itemId = itemId;
			this.candidateTabs = candidateTabs;
		}
	}
}
