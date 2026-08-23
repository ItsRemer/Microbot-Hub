/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved.
 */
package net.runelite.client.plugins.microbot.herblorebank;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

@Slf4j
final class HerbloreProductionInterface
{
	private HerbloreProductionInterface()
	{
	}

	static boolean selectMakeAll(HerbloreRecipe recipe)
	{
		if (!sleepUntil(Rs2Widget::isProductionWidgetOpen, 3_000))
		{
			// Some worlds begin mixing immediately and never open SKILLMULTI.
			return true;
		}

		boolean selectedAll = Rs2Widget.enableQuantityOption("All");
		sleep(150, 250);

		boolean clickedProduct = Microbot.getClientThread().runOnClientThreadOptional(() -> {
			Widget root = Microbot.getClient().getWidget(InterfaceID.SKILLMULTI, 0);
			if (root == null || root.isHidden())
			{
				return false;
			}

			Set<Widget> visited = Collections.newSetFromMap(new IdentityHashMap<>());
			Widget product = findByItemId(root, recipe.outputId(), visited);
			if (product == null)
			{
				visited.clear();
				product = findByMakeAction(root, visited);
			}
			if (product == null)
			{
				visited.clear();
				product = findFirstItemWidget(root, visited);
			}
			if (product == null || product.getBounds() == null || product.getBounds().isEmpty())
			{
				return false;
			}

			return Rs2Widget.clickWidget(product);
		}).orElse(false);

		log.info(
			"Herblore production interface: recipe={} allSelected={} productClicked={}",
			recipe.name(),
			selectedAll,
			clickedProduct);
		return clickedProduct;
	}

	private static Widget findByItemId(Widget widget, int itemId, Set<Widget> visited)
	{
		if (!isUsable(widget, visited))
		{
			return null;
		}
		if (widget.getItemId() == itemId)
		{
			return widget;
		}
		return findInChildren(widget, itemId, visited, SearchKind.ITEM_ID);
	}

	private static Widget findByMakeAction(Widget widget, Set<Widget> visited)
	{
		if (!isUsable(widget, visited))
		{
			return null;
		}
		String[] actions = widget.getActions();
		if (actions != null)
		{
			for (String action : actions)
			{
				if (action != null && action.toLowerCase().startsWith("make"))
				{
					return widget;
				}
			}
		}
		return findInChildren(widget, -1, visited, SearchKind.MAKE_ACTION);
	}

	private static Widget findFirstItemWidget(Widget widget, Set<Widget> visited)
	{
		if (!isUsable(widget, visited))
		{
			return null;
		}
		if (widget.getItemId() > 0)
		{
			return widget;
		}
		return findInChildren(widget, -1, visited, SearchKind.ANY_ITEM);
	}

	private static Widget findInChildren(
		Widget widget,
		int itemId,
		Set<Widget> visited,
		SearchKind searchKind)
	{
		Widget[][] childGroups = {
			widget.getChildren(),
			widget.getNestedChildren(),
			widget.getDynamicChildren(),
			widget.getStaticChildren()
		};
		for (Widget[] children : childGroups)
		{
			if (children == null)
			{
				continue;
			}
			for (Widget child : children)
			{
				Widget found;
				if (searchKind == SearchKind.ITEM_ID)
				{
					found = findByItemId(child, itemId, visited);
				}
				else if (searchKind == SearchKind.MAKE_ACTION)
				{
					found = findByMakeAction(child, visited);
				}
				else
				{
					found = findFirstItemWidget(child, visited);
				}
				if (found != null)
				{
					return found;
				}
			}
		}
		return null;
	}

	private static boolean isUsable(Widget widget, Set<Widget> visited)
	{
		return widget != null && visited.add(widget) && !widget.isHidden();
	}

	private enum SearchKind
	{
		ITEM_ID,
		MAKE_ACTION,
		ANY_ITEM
	}
}
