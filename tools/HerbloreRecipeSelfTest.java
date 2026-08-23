package net.runelite.client.plugins.microbot.herblorebank;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.ItemID;

/**
 * Lightweight recipe-selection checks that can run directly against the
 * plugin JAR without loading a RuneLite client.
 */
public final class HerbloreRecipeSelfTest
{
	private HerbloreRecipeSelfTest()
	{
	}

	public static void main(String[] args)
	{
		Map<Integer, Integer> bank = new HashMap<>();
		bank.put(ItemID.GRIMY_GUAM_LEAF, 100);
		bank.put(ItemID.GRIMY_RANARR_WEED, 40);

		HerbloreRecipe cleaning = HerbloreRecipe.select(
			HerbloreBankMode.CLEAN_GRIMY_HERBS,
			bank,
			25,
			true);
		require(cleaning != null && "Ranarr weed".equals(cleaning.name()),
			"highest-level cleanable herb was not selected");
		require(cleaning.batchSize(bank, 28) == 28,
			"cleaning did not use a 28-item batch");
		require(!cleaning.requiresSecondary(),
			"cleaning recipe unexpectedly requires a secondary");

		bank.clear();
		bank.put(ItemID.VIAL_OF_WATER, 100);
		bank.put(ItemID.GUAM_LEAF, 40);
		bank.put(ItemID.RANARR_WEED, 12);

		HerbloreRecipe unfinished = HerbloreRecipe.select(
			HerbloreBankMode.MAKE_UNFINISHED,
			bank,
			99,
			true);
		require(unfinished != null && "Ranarr potion (unf)".equals(unfinished.name()),
			"highest-level unfinished recipe was not selected");
		require(unfinished.batchSize(bank, 14) == 12,
			"unfinished batch size did not honor the smaller ingredient stack");

		HerbloreRecipe levelLimited = HerbloreRecipe.select(
			HerbloreBankMode.MAKE_UNFINISHED,
			bank,
			20,
			true);
		require(levelLimited != null && "Guam potion (unf)".equals(levelLimited.name()),
			"level-gated unfinished selection failed");

		bank.clear();
		bank.put(ItemID.RANARR_POTION_UNF, 30);
		bank.put(ItemID.WHITE_BERRIES, 30);
		bank.put(ItemID.SNAPE_GRASS, 30);

		HerbloreRecipe finished = HerbloreRecipe.select(
			HerbloreBankMode.FINISH_POTIONS,
			bank,
			99,
			true);
		require(finished != null && "Prayer potion".equals(finished.name()),
			"highest-level finished recipe was not selected");

		HerbloreRecipe lowest = HerbloreRecipe.select(
			HerbloreBankMode.FINISH_POTIONS,
			bank,
			99,
			false);
		require(lowest != null && "Defence potion".equals(lowest.name()),
			"lowest-level recipe preference failed");

		bank.remove(ItemID.SNAPE_GRASS);
		bank.remove(ItemID.WHITE_BERRIES);
		require(HerbloreRecipe.select(
			HerbloreBankMode.FINISH_POTIONS,
			bank,
			99,
			true) == null,
			"a recipe was selected without a secondary ingredient");

		bank.clear();
		bank.put(ItemID.TORSTOL_POTION_UNF, 20);
		bank.put(ItemID.SUPER_ATTACK4, 12);
		bank.put(ItemID.SUPER_STRENGTH4, 10);
		bank.put(ItemID.SUPER_DEFENCE4, 9);

		HerbloreRecipe superCombat = HerbloreRecipe.select(
			HerbloreBankMode.MAKE_SUPER_COMBAT,
			bank,
			90,
			true);
		require(superCombat != null
				&& "Super combat potion".equals(superCombat.name()),
			"super combat recipe was not selected");
		require(superCombat.ingredientIds().size() == 4,
			"super combat recipe did not require four ingredients");
		require(superCombat.batchSize(bank, 14) == 7,
			"super combat inventory was not capped at seven sets");

		bank.remove(ItemID.SUPER_DEFENCE4);
		require(HerbloreRecipe.select(
			HerbloreBankMode.MAKE_SUPER_COMBAT,
			bank,
			99,
			true) == null,
			"super combat recipe was selected with a missing potion");

		bank.clear();
		bank.put(ItemID.TORSTOL, 6);
		bank.put(ItemID.SUPER_ATTACK4, 6);
		bank.put(ItemID.SUPER_STRENGTH4, 6);
		bank.put(ItemID.SUPER_DEFENCE4, 6);
		HerbloreRecipe rawTorstolSuperCombat =
			HerbloreRecipe.select(
				HerbloreBankMode.MAKE_SUPER_COMBAT,
				bank,
				99,
				true);
		require(rawTorstolSuperCombat != null
				&& rawTorstolSuperCombat.primaryId()
					== ItemID.TORSTOL,
			"clean torstol fallback was not selected");
		require(rawTorstolSuperCombat.batchSize(bank, 14) == 6,
			"short super combat batch did not honor bank stock");

		System.out.println("HerbloreRecipeSelfTest passed");
	}

	private static void require(boolean condition, String message)
	{
		if (!condition)
		{
			throw new AssertionError(message);
		}
	}
}
