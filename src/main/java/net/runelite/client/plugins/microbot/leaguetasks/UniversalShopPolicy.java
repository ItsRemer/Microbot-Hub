package net.runelite.client.plugins.microbot.leaguetasks;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import net.runelite.api.gameval.ItemID;

/**
 * Hard safety boundary for the Near-Reality Universal Shop.
 *
 * The task engine may only procure explicit tool item IDs. Categories remain
 * navigation metadata, and unknown categories are denied by default.
 */
final class UniversalShopPolicy
{
	enum Access
	{
		ALLOWED,
		BLOCKED,
		UNKNOWN
	}

	private static final Set<String> ALLOWED = unmodifiableSet(
		"melee",
		"ranged",
		"magic",
		"supplies",
		"skilling",
		"jewelry",
		"jewellery",
		"jewerly",
		"general");
	private static final Set<String> BLOCKED = unmodifiableSet(
		"bounty hunter",
		"slayer",
		"capes",
		"blood money",
		"vote");
	private static final Set<Integer> SHOP_TOOLS = Collections.unmodifiableSet(
		new LinkedHashSet<>(Arrays.asList(
			ItemID.KNIFE,
			ItemID.TINDERBOX,
			ItemID.NET,
			ItemID.BIG_NET,
			ItemID.FLY_FISHING_ROD,
			ItemID.LOBSTER_POT,
			ItemID.HARPOON,
			ItemID.RAKE,
			ItemID.DIBBER,
			ItemID.PESTLE_AND_MORTAR,
			ItemID.IRON_PICKAXE,
			ItemID.STEEL_PICKAXE,
			ItemID.RUNE_PICKAXE,
			ItemID.STEEL_AXE,
			ItemID.NEEDLE,
			ItemID.CHISEL,
			ItemID.HUNTING_OJIBWAY_BIRD_SNARE)));

	private UniversalShopPolicy()
	{
	}

	static Access classify(String value)
	{
		String category = category(value);
		if (category.isEmpty())
		{
			return Access.UNKNOWN;
		}
		if (BLOCKED.contains(category))
		{
			return Access.BLOCKED;
		}
		if (ALLOWED.contains(category))
		{
			return Access.ALLOWED;
		}
		return Access.UNKNOWN;
	}

	static String category(String value)
	{
		String normalized = normalize(value);
		if (normalized.endsWith(" tab"))
		{
			normalized = normalized.substring(0, normalized.length() - 4).trim();
		}
		if (ALLOWED.contains(normalized) || BLOCKED.contains(normalized))
		{
			return normalized;
		}
		return "";
	}

	static boolean mayProcureFrom(String category)
	{
		return classify(category) == Access.ALLOWED;
	}

	static boolean mayProcureItem(int itemId)
	{
		return SHOP_TOOLS.contains(itemId);
	}

	static Set<Integer> shopTools()
	{
		return SHOP_TOOLS;
	}

	static Set<String> allowedCategories()
	{
		return ALLOWED;
	}

	static Set<String> blockedCategories()
	{
		return BLOCKED;
	}

	static String normalize(String value)
	{
		if (value == null)
		{
			return "";
		}
		return value
			.replaceAll("<[^>]*>", " ")
			.replace('\u00a0', ' ')
			.replaceAll("\\s+", " ")
			.trim()
			.toLowerCase(Locale.ROOT);
	}

	private static Set<String> unmodifiableSet(String... values)
	{
		return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(values)));
	}
}
