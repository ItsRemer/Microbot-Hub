package net.runelite.client.plugins.microbot.bankorganizer;

import java.awt.Rectangle;
import java.util.List;

public final class BankOrganizerInferenceSelfTest
{
	private BankOrganizerInferenceSelfTest()
	{
	}

	public static void main(String[] args)
	{
		verifyBankTabBoundaries();
		verifySeedAnchoredFarmingInference();
		verifyManualLayoutsWin();
		verifyNameClassification();
		verifyCanvasClipping();
		verifyBankViewportScrolling();
		verifyJunkCatchAll();
		System.out.println("Bank Organizer inference self-test passed.");
	}

	private static void verifyBankTabBoundaries()
	{
		int[] counts = {2, 3, 0, 0, 0, 0, 0, 0, 0};
		require(BankSnapshotReader.tabForIndex(0, 10, counts) == 1, "tab 1 start");
		require(BankSnapshotReader.tabForIndex(1, 10, counts) == 1, "tab 1 end");
		require(BankSnapshotReader.tabForIndex(2, 10, counts) == 2, "tab 2 start");
		require(BankSnapshotReader.tabForIndex(4, 10, counts) == 2, "tab 2 end");
		require(BankSnapshotReader.tabForIndex(5, 10, counts) == 0, "main tab start");
		require(BankSnapshotReader.tabForIndex(9, 10, counts) == 0, "main tab end");
	}

	private static void verifySeedAnchoredFarmingInference()
	{
		BankSnapshot snapshot = snapshot(
			stack(1, "Ranarr seed", 2, 0),
			stack(2, "Grimy ranarr weed", 0, 1),
			stack(3, "Dragon scimitar", 2, 2),
			stack(4, "Ultracompost", 0, 3));

		BankCategoryLayoutInferer.Result result =
			new BankCategoryLayoutInferer().infer(snapshot, List.of());
		require(result.farmingTabIndex() == 2, "seed should anchor real tab 2");
		require(result.candidateTabCount() == 1, "one seed-bearing tab expected");

		BankTagLayoutTab farming = findTab(result.tabs(), 2);
		require(farming.containsItemId(1), "seed should stay in farming tab");
		require(farming.containsItemId(2), "grimy herb should join farming tab");
		require(farming.containsItemId(4), "compost should join farming tab");
		require(!farming.containsItemId(3), "weapon must not join farming tab");
	}

	private static void verifyManualLayoutsWin()
	{
		BankSnapshot snapshot = snapshot(
			stack(1, "Ranarr seed", 2, 0),
			stack(2, "Grimy ranarr weed", 0, 1));
		BankTagLayoutTab manual =
			new BankTagLayoutTab(1, "Manual herbs", 2, List.of(2));

		BankCategoryLayoutInferer.Result result =
			new BankCategoryLayoutInferer().infer(snapshot, List.of(manual));
		require(findTab(result.tabs(), 1).containsItemId(2), "manual herb mapping should remain");
		require(!findTab(result.tabs(), 2).containsItemId(2), "automatic mapping must not override manual mapping");
	}

	private static void verifyNameClassification()
	{
		require(BankCategoryLayoutInferer.isSeedAnchor("Potato seed"), "seed anchor");
		require(BankCategoryLayoutInferer.isSeedAnchor("Seaweed spore"), "spore anchor");
		require(BankCategoryLayoutInferer.isSeedAnchor("Acorn"), "acorn anchor");
		require(BankCategoryLayoutInferer.isFarmingItem("Grimy torstol"), "grimy herb");
		require(BankCategoryLayoutInferer.isFarmingItem("Magic sapling"), "sapling");
		require(BankCategoryLayoutInferer.isFarmingItem("Watering can(8)"), "watering can");
		require(!BankCategoryLayoutInferer.isFarmingItem("Ranarr potion (unf)"), "unfinished potion");
		require(!BankCategoryLayoutInferer.isFarmingItem("Dragon scimitar"), "weapon");
	}

	private static void verifyCanvasClipping()
	{
		Rectangle rightEdge = BankActuator.clipToCanvas(new Rectangle(760, 100, 20, 20), 765, 503);
		require(rightEdge != null, "partially visible right-edge widget");
		require(rightEdge.x >= 0 && rightEdge.y >= 0, "right-edge coordinates");
		require(rightEdge.x + rightEdge.width <= 765, "right-edge width");

		Rectangle topEdge = BankActuator.clipToCanvas(new Rectangle(-5, -5, 20, 20), 765, 503);
		require(topEdge != null, "partially visible top-edge widget");
		require(topEdge.x >= 0 && topEdge.y >= 0, "top-edge coordinates");

		require(
			BankActuator.clipToCanvas(new Rectangle(900, 700, 20, 20), 765, 503) == null,
			"fully hidden widget");
	}

	private static void verifyBankViewportScrolling()
	{
		Rectangle viewport = new Rectangle(40, 90, 420, 500);
		Rectangle itemBelowViewport = new Rectangle(358, 1159, 36, 32);
		int downward = BankActuator.scrollTargetFor(
			itemBelowViewport,
			viewport,
			0);
		require(downward > 0, "off-screen item should scroll downward");

		Rectangle itemAboveViewport = new Rectangle(358, 30, 36, 32);
		int upward = BankActuator.scrollTargetFor(
			itemAboveViewport,
			viewport,
			500);
		require(upward < 500, "off-screen item should scroll upward");

		Rectangle visibleItem = new Rectangle(358, 120, 36, 32);
		require(
			BankActuator.clipToViewport(visibleItem, viewport) != null,
			"item inside bank viewport should be draggable");
		require(
			BankActuator.clipToViewport(itemBelowViewport, viewport) == null,
			"item below bank viewport must not be dragged");
	}

	private static void verifyJunkCatchAll()
	{
		BankSnapshot snapshot = snapshot(
			stack(1, "Dragon scimitar", 3, 0),
			stack(2, "New server item", 1, 1));
		List<BankTagLayoutTab> tabs = List.of(
			new BankTagLayoutTab(3, "Gear", 1, List.of(1)),
			new BankTagLayoutTab(7, "Junk", 99, List.of(99)));

		BankTagLayoutPlan plan = new BankTagLayoutPlanner().plan(snapshot, tabs, false, ignored -> "");
		require(plan.actions().size() == 1, "only the unlisted item should move");
		require(plan.actions().get(0).itemId() == 2, "new server item should be selected");
		require(plan.actions().get(0).targetTab() == 7, "unlisted item should go directly to Junk");
	}

	private static BankSnapshot snapshot(BankSnapshot.BankStack... stacks)
	{
		return new BankSnapshot(List.of(stacks), new int[9], 0);
	}

	private static BankSnapshot.BankStack stack(int id, String name, int tab, int index)
	{
		return new BankSnapshot.BankStack(
			id,
			name,
			1,
			index,
			index,
			tab,
			false,
			true,
			true,
			false);
	}

	private static BankTagLayoutTab findTab(List<BankTagLayoutTab> tabs, int tabIndex)
	{
		for (BankTagLayoutTab tab : tabs)
		{
			if (tab.tabIndex() == tabIndex)
			{
				return tab;
			}
		}
		throw new AssertionError("Missing tab " + tabIndex);
	}

	private static void require(boolean condition, String description)
	{
		if (!condition)
		{
			throw new AssertionError(description);
		}
	}
}
