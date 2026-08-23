/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved.
 */
package net.runelite.client.plugins.microbot.herblorebank;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.runelite.api.ItemID;

final class HerbloreRecipe
{
	private static final List<HerbloreRecipe> CLEANING = Collections.unmodifiableList(Arrays.asList(
		cleaning("Guam leaf", ItemID.GRIMY_GUAM_LEAF, ItemID.GUAM_LEAF, 3),
		cleaning("Marrentill", ItemID.GRIMY_MARRENTILL, ItemID.MARRENTILL, 5),
		cleaning("Tarromin", ItemID.GRIMY_TARROMIN, ItemID.TARROMIN, 11),
		cleaning("Harralander", ItemID.GRIMY_HARRALANDER, ItemID.HARRALANDER, 20),
		cleaning("Ranarr weed", ItemID.GRIMY_RANARR_WEED, ItemID.RANARR_WEED, 25),
		cleaning("Toadflax", ItemID.GRIMY_TOADFLAX, ItemID.TOADFLAX, 30),
		cleaning("Irit leaf", ItemID.GRIMY_IRIT_LEAF, ItemID.IRIT_LEAF, 40),
		cleaning("Avantoe", ItemID.GRIMY_AVANTOE, ItemID.AVANTOE, 48),
		cleaning("Kwuarm", ItemID.GRIMY_KWUARM, ItemID.KWUARM, 54),
		cleaning("Huasca", ItemID.GRIMY_HUASCA, ItemID.HUASCA, 58),
		cleaning("Snapdragon", ItemID.GRIMY_SNAPDRAGON, ItemID.SNAPDRAGON, 59),
		cleaning("Cadantine", ItemID.GRIMY_CADANTINE, ItemID.CADANTINE, 65),
		cleaning("Lantadyme", ItemID.GRIMY_LANTADYME, ItemID.LANTADYME, 67),
		cleaning("Dwarf weed", ItemID.GRIMY_DWARF_WEED, ItemID.DWARF_WEED, 70),
		cleaning("Torstol", ItemID.GRIMY_TORSTOL, ItemID.TORSTOL, 75)
	));

	private static final List<HerbloreRecipe> UNFINISHED = Collections.unmodifiableList(Arrays.asList(
		unfinished("Guam potion (unf)", ItemID.GUAM_LEAF, ItemID.GUAM_POTION_UNF, 3),
		unfinished("Marrentill potion (unf)", ItemID.MARRENTILL, ItemID.MARRENTILL_POTION_UNF, 5),
		unfinished("Tarromin potion (unf)", ItemID.TARROMIN, ItemID.TARROMIN_POTION_UNF, 12),
		unfinished("Harralander potion (unf)", ItemID.HARRALANDER, ItemID.HARRALANDER_POTION_UNF, 22),
		unfinished("Ranarr potion (unf)", ItemID.RANARR_WEED, ItemID.RANARR_POTION_UNF, 30),
		unfinished("Toadflax potion (unf)", ItemID.TOADFLAX, ItemID.TOADFLAX_POTION_UNF, 34),
		unfinished("Irit potion (unf)", ItemID.IRIT_LEAF, ItemID.IRIT_POTION_UNF, 45),
		unfinished("Avantoe potion (unf)", ItemID.AVANTOE, ItemID.AVANTOE_POTION_UNF, 50),
		unfinished("Kwuarm potion (unf)", ItemID.KWUARM, ItemID.KWUARM_POTION_UNF, 55),
		unfinished("Snapdragon potion (unf)", ItemID.SNAPDRAGON, ItemID.SNAPDRAGON_POTION_UNF, 63),
		unfinished("Cadantine potion (unf)", ItemID.CADANTINE, ItemID.CADANTINE_POTION_UNF, 66),
		unfinished("Lantadyme potion (unf)", ItemID.LANTADYME, ItemID.LANTADYME_POTION_UNF, 69),
		unfinished("Dwarf weed potion (unf)", ItemID.DWARF_WEED, ItemID.DWARF_WEED_POTION_UNF, 72),
		unfinished("Torstol potion (unf)", ItemID.TORSTOL, ItemID.TORSTOL_POTION_UNF, 78)
	));

	private static final List<HerbloreRecipe> FINISHED = Collections.unmodifiableList(Arrays.asList(
		finished("Attack potion", ItemID.GUAM_POTION_UNF, ItemID.EYE_OF_NEWT, ItemID.ATTACK_POTION3, 3),
		finished("Antipoison", ItemID.MARRENTILL_POTION_UNF, ItemID.UNICORN_HORN_DUST, ItemID.ANTIPOISON3, 5),
		finished("Strength potion", ItemID.TARROMIN_POTION_UNF, ItemID.LIMPWURT_ROOT, ItemID.STRENGTH_POTION3, 12),
		finished("Serum 207", ItemID.TARROMIN_POTION_UNF, ItemID.ASHES, ItemID.SERUM_207_3, 15),
		finished("Restore potion", ItemID.HARRALANDER_POTION_UNF, ItemID.RED_SPIDERS_EGGS, ItemID.RESTORE_POTION3, 22),
		finished("Compost potion", ItemID.HARRALANDER_POTION_UNF, ItemID.VOLCANIC_ASH, ItemID.COMPOST_POTION3, 22),
		finished("Energy potion", ItemID.HARRALANDER_POTION_UNF, ItemID.CHOCOLATE_DUST, ItemID.ENERGY_POTION3, 26),
		finished("Defence potion", ItemID.RANARR_POTION_UNF, ItemID.WHITE_BERRIES, ItemID.DEFENCE_POTION3, 30),
		finished("Agility potion", ItemID.TOADFLAX_POTION_UNF, ItemID.TOADS_LEGS, ItemID.AGILITY_POTION3, 34),
		finished("Combat potion", ItemID.HARRALANDER_POTION_UNF, ItemID.GOAT_HORN_DUST, ItemID.COMBAT_POTION3, 36),
		finished("Prayer potion", ItemID.RANARR_POTION_UNF, ItemID.SNAPE_GRASS, ItemID.PRAYER_POTION3, 38),
		finished("Super attack", ItemID.IRIT_POTION_UNF, ItemID.EYE_OF_NEWT, ItemID.SUPER_ATTACK3, 45),
		finished("Superantipoison", ItemID.IRIT_POTION_UNF, ItemID.UNICORN_HORN_DUST, ItemID.SUPERANTIPOISON3, 48),
		finished("Fishing potion", ItemID.AVANTOE_POTION_UNF, ItemID.SNAPE_GRASS, ItemID.FISHING_POTION3, 50),
		finished("Super energy", ItemID.AVANTOE_POTION_UNF, ItemID.MORT_MYRE_FUNGUS, ItemID.SUPER_ENERGY3, 52),
		finished("Hunter potion", ItemID.AVANTOE_POTION_UNF, ItemID.KEBBIT_TEETH_DUST, ItemID.HUNTER_POTION3, 53),
		finished("Super strength", ItemID.KWUARM_POTION_UNF, ItemID.LIMPWURT_ROOT, ItemID.SUPER_STRENGTH3, 55),
		finished("Weapon poison", ItemID.KWUARM_POTION_UNF, ItemID.DRAGON_SCALE_DUST, ItemID.WEAPON_POISON, 60),
		finished("Super restore", ItemID.SNAPDRAGON_POTION_UNF, ItemID.RED_SPIDERS_EGGS, ItemID.SUPER_RESTORE3, 63),
		finished("Super defence", ItemID.CADANTINE_POTION_UNF, ItemID.WHITE_BERRIES, ItemID.SUPER_DEFENCE3, 66),
		finished("Antifire potion", ItemID.LANTADYME_POTION_UNF, ItemID.DRAGON_SCALE_DUST, ItemID.ANTIFIRE_POTION3, 69),
		finished("Ranging potion", ItemID.DWARF_WEED_POTION_UNF, ItemID.WINE_OF_ZAMORAK, ItemID.RANGING_POTION3, 72),
		finished("Magic potion", ItemID.LANTADYME_POTION_UNF, ItemID.POTATO_CACTUS, ItemID.MAGIC_POTION3, 76),
		finished("Zamorak brew", ItemID.TORSTOL_POTION_UNF, ItemID.JANGERBERRIES, ItemID.ZAMORAK_BREW3, 78),
		finished("Saradomin brew", ItemID.TOADFLAX_POTION_UNF, ItemID.CRUSHED_NEST, ItemID.SARADOMIN_BREW3, 81)
	));

	private static final List<HerbloreRecipe> SUPER_COMBAT = Collections.unmodifiableList(Arrays.asList(
		multiIngredientFinished(
			"Super combat potion",
			ItemID.SUPER_COMBAT_POTION4,
			90,
			ItemID.TORSTOL_POTION_UNF,
			ItemID.SUPER_ATTACK4,
			ItemID.SUPER_STRENGTH4,
			ItemID.SUPER_DEFENCE4),
		multiIngredientFinished(
			"Super combat potion",
			ItemID.SUPER_COMBAT_POTION4,
			90,
			ItemID.TORSTOL,
			ItemID.SUPER_ATTACK4,
			ItemID.SUPER_STRENGTH4,
			ItemID.SUPER_DEFENCE4)
	));

	private final HerbloreBankMode mode;
	private final String name;
	private final int primaryId;
	private final int secondaryId;
	private final int outputId;
	private final int level;
	private final List<Integer> ingredientIds;

	private HerbloreRecipe(
		HerbloreBankMode mode,
		String name,
		int primaryId,
		int secondaryId,
		int outputId,
		int level)
	{
		this(
			mode,
			name,
			primaryId,
			secondaryId,
			outputId,
			level,
			secondaryId > 0
				? Arrays.asList(primaryId, secondaryId)
				: Collections.singletonList(primaryId));
	}

	private HerbloreRecipe(
		HerbloreBankMode mode,
		String name,
		int primaryId,
		int secondaryId,
		int outputId,
		int level,
		List<Integer> ingredientIds)
	{
		this.mode = mode;
		this.name = name;
		this.primaryId = primaryId;
		this.secondaryId = secondaryId;
		this.outputId = outputId;
		this.level = level;
		this.ingredientIds = Collections.unmodifiableList(
			new ArrayList<>(ingredientIds));
	}

	static List<HerbloreRecipe> recipes(HerbloreBankMode mode)
	{
		if (mode == HerbloreBankMode.CLEAN_GRIMY_HERBS)
		{
			return CLEANING;
		}
		if (mode == HerbloreBankMode.FINISH_POTIONS)
		{
			return FINISHED;
		}
		if (mode == HerbloreBankMode.MAKE_SUPER_COMBAT)
		{
			return SUPER_COMBAT;
		}
		return UNFINISHED;
	}

	static HerbloreRecipe select(
		HerbloreBankMode mode,
		Map<Integer, Integer> quantities,
		int herbloreLevel,
		boolean highestLevelFirst)
	{
		List<HerbloreRecipe> candidates = new ArrayList<>();
		for (HerbloreRecipe recipe : recipes(mode))
		{
			if (recipe.level <= herbloreLevel
				&& recipe.ingredientIds.stream().allMatch(
					itemId -> quantities.getOrDefault(itemId, 0) > 0))
			{
				candidates.add(recipe);
			}
		}

		Comparator<HerbloreRecipe> order = Comparator.comparingInt(HerbloreRecipe::level);
		if (highestLevelFirst)
		{
			order = order.reversed();
		}
		candidates.sort(order);
		return candidates.isEmpty() ? null : candidates.get(0);
	}

	int batchSize(Map<Integer, Integer> quantities, int requestedBatchSize)
	{
		int inventoryCapacity = 28 / ingredientIds.size();
		int batchSize = Math.min(requestedBatchSize, inventoryCapacity);
		for (int ingredientId : ingredientIds)
		{
			batchSize = Math.min(
				batchSize,
				quantities.getOrDefault(ingredientId, 0));
		}
		return Math.max(0, batchSize);
	}

	private static HerbloreRecipe cleaning(String name, int grimyId, int cleanId, int level)
	{
		return new HerbloreRecipe(
			HerbloreBankMode.CLEAN_GRIMY_HERBS,
			name,
			grimyId,
			-1,
			cleanId,
			level);
	}

	private static HerbloreRecipe unfinished(String name, int herbId, int outputId, int level)
	{
		return new HerbloreRecipe(
			HerbloreBankMode.MAKE_UNFINISHED,
			name,
			herbId,
			ItemID.VIAL_OF_WATER,
			outputId,
			level);
	}

	private static HerbloreRecipe finished(
		String name,
		int unfinishedPotionId,
		int secondaryId,
		int outputId,
		int level)
	{
		return new HerbloreRecipe(
			HerbloreBankMode.FINISH_POTIONS,
			name,
			unfinishedPotionId,
			secondaryId,
			outputId,
			level);
	}

	private static HerbloreRecipe multiIngredientFinished(
		String name,
		int outputId,
		int level,
		Integer... ingredientIds)
	{
		if (ingredientIds.length < 2)
		{
			throw new IllegalArgumentException(
				"A multi-ingredient recipe needs at least two ingredients.");
		}
		return new HerbloreRecipe(
			HerbloreBankMode.MAKE_SUPER_COMBAT,
			name,
			ingredientIds[0],
			ingredientIds[1],
			outputId,
			level,
			Arrays.asList(ingredientIds));
	}

	HerbloreBankMode mode()
	{
		return mode;
	}

	String name()
	{
		return name;
	}

	int primaryId()
	{
		return primaryId;
	}

	int secondaryId()
	{
		return secondaryId;
	}

	int outputId()
	{
		return outputId;
	}

	int level()
	{
		return level;
	}

	List<Integer> ingredientIds()
	{
		return ingredientIds;
	}

	boolean requiresSecondary()
	{
		return ingredientIds.size() > 1;
	}

	boolean isCleaning()
	{
		return mode == HerbloreBankMode.CLEAN_GRIMY_HERBS;
	}
}
