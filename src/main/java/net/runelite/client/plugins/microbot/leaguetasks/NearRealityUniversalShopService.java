package net.runelite.client.plugins.microbot.leaguetasks;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.MenuAction;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.menu.NewMenuEntry;
import net.runelite.client.plugins.microbot.util.npc.Rs2Npc;
import net.runelite.client.plugins.microbot.util.npc.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.walker.Rs2Walker;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

/**
 * Adapter for Near-Reality's custom Universal Shop interface.
 *
 * The item/category association is rebuilt from the live item and price streams.
 * Purchases fail closed unless the requested item ID is an explicitly allowed
 * tool and its category is known and navigable.
 */
@Slf4j
final class NearRealityUniversalShopService
{
	private static final String SHOPKEEPER = "Universal Shopkeeper";
	private static final WorldPoint SHOPKEEPER_TILE = new WorldPoint(3089, 3510, 0);
	private static final int SHOP_GROUP = 1629;
	private static final int SHOP_ROOT = SHOP_GROUP << 16;
	private static final int HEADER_COMPONENT = SHOP_ROOT | 2;
	private static final int CATEGORY_COMPONENT = SHOP_ROOT | 7;
	private static final int ITEM_COMPONENT = SHOP_ROOT | 12;
	private static final int PRICE_COMPONENT = SHOP_ROOT | 13;
	private static final int CLOSE_CHILD = 11;
	private static final Set<String> UNAVAILABLE_ITEMS = ConcurrentHashMap.newKeySet();

	private NearRealityUniversalShopService()
	{
	}

	static boolean isOpen()
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() ->
		{
			Widget root = Microbot.getClient().getWidget(SHOP_ROOT);
			return root != null && !root.isHidden();
		}).orElse(false);
	}

	static boolean isNearShop()
	{
		WorldPoint current = Rs2Player.getWorldLocation();
		return current != null
			&& current.getPlane() == SHOPKEEPER_TILE.getPlane()
			&& current.distanceTo2D(SHOPKEEPER_TILE) <= 12;
	}

	static boolean open()
	{
		if (isOpen())
		{
			return true;
		}

		Rs2NpcModel shopkeeper = findShopkeeper();
		if (shopkeeper == null)
		{
			boolean walked = Rs2Walker.walkTo(SHOPKEEPER_TILE, 4);
			sleepUntil(() -> findShopkeeper() != null, 4_000);
			shopkeeper = findShopkeeper();
			if (shopkeeper == null)
			{
				log.warn("Universal Shopkeeper did not load after walking: walked={} target={} player={}",
					walked, SHOPKEEPER_TILE, Rs2Player.getWorldLocation());
				return false;
			}
		}
		if (!Rs2Npc.interact(shopkeeper, "Trade"))
		{
			return false;
		}
		return sleepUntil(NearRealityUniversalShopService::isOpen, 6_000);
	}

	private static Rs2NpcModel findShopkeeper()
	{
		Rs2NpcModel shopkeeper = Rs2Npc.getNpc(SHOPKEEPER, true);
		return shopkeeper != null ? shopkeeper : Rs2Npc.getNpc(SHOPKEEPER);
	}

	static void close()
	{
		if (!isOpen())
		{
			return;
		}
		Rs2Widget.clickChildWidget(HEADER_COMPONENT, CLOSE_CHILD);
		sleepUntil(() -> !isOpen(), 3_000);
	}

	static boolean buyOne(String itemName, int itemId)
	{
		return buyUpTo(itemName, itemId, 1);
	}

	/**
	 * Buys the largest native quantity that does not exceed {@code quantity}.
	 * This keeps one shop session open while avoiding repeated Buy-1 packets
	 * when a task needs multiple copies of a tool, such as bird snares.
	 */
	static boolean buyUpTo(String itemName, int itemId, int quantity)
	{
		if (!isOpen() || itemName == null || itemName.trim().isEmpty()
			|| quantity <= 0)
		{
			return false;
		}
		if (!UniversalShopPolicy.mayProcureItem(itemId))
		{
			UNAVAILABLE_ITEMS.add(normalize(itemName));
			log.warn("Universal Shop denied non-tool purchase of '{}' id={}",
				itemName, itemId);
			return false;
		}

		Map<String, CatalogEntry> currentCatalog = catalog();
		CatalogEntry entry = currentCatalog.get(normalize(itemName));
		if (entry == null)
		{
			if (!currentCatalog.isEmpty())
			{
				UNAVAILABLE_ITEMS.add(normalize(itemName));
			}
			log.warn("Universal Shop does not contain '{}'", itemName);
			return false;
		}
		if (entry.itemId != itemId)
		{
			UNAVAILABLE_ITEMS.add(normalize(itemName));
			log.warn("Universal Shop item mismatch for '{}': expected id={} actual id={}",
				itemName, itemId, entry.itemId);
			return false;
		}
		if (!UniversalShopPolicy.mayProcureFrom(entry.category))
		{
			UNAVAILABLE_ITEMS.add(normalize(itemName));
			log.warn("Universal Shop denied purchase of '{}' from category '{}'",
				entry.name, entry.category);
			return false;
		}
		if (!selectCategory(entry.category))
		{
			return false;
		}

		Widget itemWidget = itemWidget(entry.widgetIndex);
		if (itemWidget == null || itemWidget.getItemId() != entry.itemId)
		{
			log.warn("Universal Shop item widget changed for '{}' index={} expected={} actual={}",
				entry.name,
				entry.widgetIndex,
				entry.itemId,
				itemWidget == null ? -1 : itemWidget.getItemId());
			return false;
		}

		int buyAmount;
		int identifier;
		String option;
		if (quantity >= 50)
		{
			buyAmount = 50;
			identifier = 5;
			option = "Buy-50";
		}
		else if (quantity >= 10)
		{
			buyAmount = 10;
			identifier = 4;
			option = "Buy-10";
		}
		else if (quantity >= 5)
		{
			buyAmount = 5;
			identifier = 3;
			option = "Buy-5";
		}
		else
		{
			buyAmount = 1;
			identifier = 2;
			option = "Buy-1";
		}

		int before = Rs2Inventory.itemQuantity(entry.itemId);
		Rectangle bounds = itemWidget.getBounds();
		Microbot.doInvoke(new NewMenuEntry()
				.param0(entry.widgetIndex)
				.param1(ITEM_COMPONENT)
				.opcode(MenuAction.CC_OP.getId())
				.identifier(identifier)
				.itemId(entry.itemId)
				.option(option)
				.target(itemWidget.getName())
				.worldViewId(-1)
				.widget(itemWidget),
			bounds == null ? new Rectangle(1, 1) : bounds);

		boolean received = sleepUntil(
			() -> Rs2Inventory.itemQuantity(entry.itemId) > before,
			4_000);
		if (!received)
		{
			UNAVAILABLE_ITEMS.add(normalize(itemName));
			log.warn("Universal Shop purchase produced no inventory delta for '{}'; "
					+ "marking it unavailable for this login session",
				entry.name);
			return false;
		}
		UNAVAILABLE_ITEMS.remove(normalize(itemName));
		log.info("Universal Shop purchased '{}' id={} requested={} option={} "
				+ "received={} category={} widgetIndex={}",
			entry.name,
			entry.itemId,
			buyAmount,
			option,
			Rs2Inventory.itemQuantity(entry.itemId) - before,
			entry.category,
			entry.widgetIndex);
		return true;
	}

	static boolean isKnownUnavailable(String itemName)
	{
		return itemName != null && UNAVAILABLE_ITEMS.contains(normalize(itemName));
	}

	static void resetAvailability()
	{
		UNAVAILABLE_ITEMS.clear();
	}

	static Map<String, CatalogEntry> catalog()
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() ->
		{
			Widget itemRoot = Microbot.getClient().getWidget(ITEM_COMPONENT);
			Widget priceRoot = Microbot.getClient().getWidget(PRICE_COMPONENT);
			if (itemRoot == null || priceRoot == null)
			{
				return Collections.<String, CatalogEntry>emptyMap();
			}

			List<Widget> itemWidgets = new ArrayList<>();
			Widget[] itemChildren = itemRoot.getDynamicChildren();
			if (itemChildren != null)
			{
				for (Widget widget : itemChildren)
				{
					if (widget != null && widget.getItemId() >= 0 && hasAction(widget, "Buy-1"))
					{
						itemWidgets.add(widget);
					}
				}
			}

			Map<String, CatalogEntry> entries = new LinkedHashMap<>();
			Widget[] priceChildren = priceRoot.getDynamicChildren();
			String category = "";
			int itemCursor = 0;
			if (priceChildren != null)
			{
				for (Widget priceWidget : priceChildren)
				{
					if (priceWidget == null)
					{
						continue;
					}
					String text = UniversalShopPolicy.normalize(priceWidget.getText());
					UniversalShopPolicy.Access access = UniversalShopPolicy.classify(text);
					if (access != UniversalShopPolicy.Access.UNKNOWN)
					{
						category = UniversalShopPolicy.category(text);
						continue;
					}
					if (text.isEmpty() || itemCursor >= itemWidgets.size())
					{
						continue;
					}

					Widget itemWidget = itemWidgets.get(itemCursor++);
					String name = cleanItemName(itemWidget.getName());
					if (!name.isEmpty())
					{
						/*
						 * Keep the first occurrence. A few basic tools occur in both
						 * Skilling and General, and both categories are allowed.
						 */
						entries.putIfAbsent(normalize(name), new CatalogEntry(
							name,
							itemWidget.getItemId(),
							itemWidget.getIndex(),
							category));
					}
				}
			}
			return Collections.unmodifiableMap(entries);
		}).orElse(Collections.emptyMap());
	}

	private static boolean selectCategory(String category)
	{
		if (!UniversalShopPolicy.mayProcureFrom(category))
		{
			return false;
		}

		Widget categoryWidget = Microbot.getClientThread().runOnClientThreadOptional(() ->
		{
			Widget root = Microbot.getClient().getWidget(CATEGORY_COMPONENT);
			if (root == null || root.getDynamicChildren() == null)
			{
				return null;
			}
			for (Widget child : root.getDynamicChildren())
			{
				if (child == null || child.getActions() == null)
				{
					continue;
				}
				for (String action : child.getActions())
				{
					if (UniversalShopPolicy.category(action).equals(category))
					{
						return child;
					}
				}
			}
			return null;
		}).orElse(null);
		if (categoryWidget == null)
		{
			log.warn("Unable to find Universal Shop category widget '{}'", category);
			return false;
		}

		/*
		 * Use the real widget bounds for the category. This both preserves the
		 * server's native category action and lets the packet probe verify it.
		 */
		if (!Rs2Widget.clickWidget(categoryWidget))
		{
			return false;
		}
		sleep(450);
		return isOpen();
	}

	private static Widget itemWidget(int index)
	{
		return Microbot.getClientThread().runOnClientThreadOptional(() ->
		{
			Widget root = Microbot.getClient().getWidget(ITEM_COMPONENT);
			if (root == null || root.getDynamicChildren() == null)
			{
				return null;
			}
			return Arrays.stream(root.getDynamicChildren())
				.filter(widget -> widget != null && widget.getIndex() == index)
				.findFirst()
				.orElse(null);
		}).orElse(null);
	}

	private static boolean hasAction(Widget widget, String expected)
	{
		if (widget.getActions() == null)
		{
			return false;
		}
		return Arrays.stream(widget.getActions())
			.anyMatch(action -> expected.equalsIgnoreCase(action));
	}

	private static String cleanItemName(String value)
	{
		if (value == null)
		{
			return "";
		}
		return value
			.replaceAll("<[^>]*>", " ")
			.replaceAll("\\s+", " ")
			.trim();
	}

	private static String normalize(String value)
	{
		return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
	}

	static final class CatalogEntry
	{
		private final String name;
		private final int itemId;
		private final int widgetIndex;
		private final String category;

		private CatalogEntry(String name, int itemId, int widgetIndex, String category)
		{
			this.name = name;
			this.itemId = itemId;
			this.widgetIndex = widgetIndex;
			this.category = category;
		}

		String getName()
		{
			return name;
		}

		int getItemId()
		{
			return itemId;
		}

		int getWidgetIndex()
		{
			return widgetIndex;
		}

		String getCategory()
		{
			return category;
		}
	}
}
