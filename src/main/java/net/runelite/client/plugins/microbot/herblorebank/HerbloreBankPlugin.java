/*
 * Copyright (c) 2026, bgatfa
 * All rights reserved.
 */
package net.runelite.client.plugins.microbot.herblorebank;

import com.google.inject.Provides;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.PluginConstants;
import net.runelite.client.plugins.microbot.util.bank.Rs2Bank;
import net.runelite.client.plugins.microbot.util.inventory.Rs2Inventory;
import net.runelite.client.plugins.microbot.util.inventory.Rs2ItemModel;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.widget.Rs2Widget;

import static net.runelite.client.plugins.microbot.util.Global.sleep;
import static net.runelite.client.plugins.microbot.util.Global.sleepUntil;

@PluginDescriptor(
	name = PluginConstants.BGA + "Herblore Bank",
	description = "Cleans herbs and makes unfinished, finished, and super combat potions from banked ingredients.",
	tags = {"herblore", "potion", "bank", "unfinished"},
	authors = {"bgatfa"},
	version = HerbloreBankPlugin.version,
	minClientVersion = "2.6.14",
	iconUrl = "",
	cardUrl = "",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL
)
@Slf4j
public class HerbloreBankPlugin extends Plugin
{
	public static final String version = "1.2.2";

	private static final int MAX_CONSECUTIVE_FAILURES = 3;
	private static final int CLEANING_PASSES = 3;
	private static final int SUPER_COMBAT_X_AMOUNT = 7;

	@Inject
	private HerbloreBankConfig config;

	@Inject
	private ChatMessageManager chatMessageManager;

	private ExecutorService executor;
	private Future<?> task;
	private volatile boolean stopRequested;
	private String lastAnnouncedRecipe = "";

	@Provides
	HerbloreBankConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(HerbloreBankConfig.class);
	}

	@Override
	protected void startUp()
	{
		stopRequested = false;
		executor = Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "HerbloreBank-1");
			thread.setDaemon(true);
			return thread;
		});
		task = executor.submit(this::run);
		log.info("Herblore Bank started in mode {}.", config.mode());
	}

	@Override
	protected void shutDown()
	{
		stopRequested = true;
		if (executor != null)
		{
			executor.shutdownNow();
			executor = null;
		}
		task = null;
		Microbot.status = "Herblore Bank stopped";
		log.info("Herblore Bank stopped.");
	}

	private void run()
	{
		int consecutiveFailures = 0;
		try
		{
			if (!Microbot.isLoggedIn())
			{
				log.warn("Herblore Bank requires a logged-in player.");
				return;
			}

			while (!stopRequested && !Thread.currentThread().isInterrupted())
			{
				if (!prepareBank())
				{
					if (++consecutiveFailures >= MAX_CONSECUTIVE_FAILURES)
					{
						stopAfterFailures("Could not open and prepare a bank.");
						return;
					}
					sleep(1_000);
					continue;
				}

				Map<Integer, Integer> bankQuantities = bankQuantities();
				int herbloreLevel = Rs2Player.getRealSkillLevel(Skill.HERBLORE);
				HerbloreRecipe recipe = HerbloreRecipe.select(
					config.mode(),
					bankQuantities,
					herbloreLevel,
					config.highestLevelFirst());
				if (recipe == null)
				{
					String message = "No more " + config.mode().toString().toLowerCase()
						+ " recipes are available for Herblore level " + herbloreLevel + ".";
					Microbot.status = message;
					log.info(message);
					announce(message);
					return;
				}

				int requestedBatchSize = recipe.isCleaning()
					? 28
					: Math.max(1, Math.min(14, config.batchSize()));
				int batchSize = recipe.batchSize(bankQuantities, requestedBatchSize);
				if (batchSize <= 0)
				{
					stopAfterFailures("Recipe selection returned an empty batch for " + recipe.name() + ".");
					return;
				}

				announceRecipe(recipe);
				Microbot.status = "Banking for " + recipe.name();
				if (!withdrawBatch(recipe, batchSize))
				{
					if (++consecutiveFailures >= MAX_CONSECUTIVE_FAILURES)
					{
						stopAfterFailures("Could not withdraw ingredients for " + recipe.name() + ".");
						return;
					}
					sleep(800);
					continue;
				}

				Rs2Bank.closeBank();
				sleepUntil(() -> !Rs2Bank.isOpen(), 2_500);
				Microbot.status = recipe.isCleaning()
					? "Cleaning " + recipe.name()
					: "Making " + recipe.name();
				int made = recipe.isCleaning()
					? cleanBatch(recipe)
					: mixBatch(recipe);
				if (made <= 0)
				{
					if (++consecutiveFailures >= MAX_CONSECUTIVE_FAILURES)
					{
						stopAfterFailures("Mixing did not consume ingredients for " + recipe.name() + ".");
						return;
					}
				}
				else
				{
					consecutiveFailures = 0;
					log.info("Herblore Bank made {} x {}.", made, recipe.name());
				}
			}
		}
		catch (Throwable t)
		{
			if (stopRequested || Thread.currentThread().isInterrupted())
			{
				Thread.currentThread().interrupt();
				return;
			}
			log.warn("Herblore Bank failed: {}", t.getMessage(), t);
			announce("Stopped after an unexpected error; check the client log.");
		}
	}

	private boolean prepareBank()
	{
		if (!Rs2Bank.isOpen())
		{
			// Prefer a bank already loaded in the scene (especially the
			// Near-Reality home bank) before asking the web walker to travel.
			boolean opened = Rs2Bank.openBank();
			if (!opened && config.walkToBank())
			{
				opened = Rs2Bank.walkToBankAndUseBank();
			}
			if (!opened || !sleepUntil(Rs2Bank::isOpen, 5_000))
			{
				return false;
			}
		}

		if (!Rs2Bank.setWithdrawAsItem())
		{
			return false;
		}

		if (Rs2Inventory.count() > 0)
		{
			Rs2Bank.depositAll();
			if (!sleepUntil(() -> Rs2Inventory.count() == 0, 5_000))
			{
				return false;
			}
			sleep(200, 350);
		}
		return true;
	}

	private Map<Integer, Integer> bankQuantities()
	{
		Map<Integer, Integer> quantities = new HashMap<>();
		for (Rs2ItemModel item : Rs2Bank.bankItems())
		{
			if (item != null && item.getId() > 0 && item.getQuantity() > 0)
			{
				quantities.merge(item.getId(), item.getQuantity(), Integer::sum);
			}
		}
		return quantities;
	}

	private boolean withdrawBatch(HerbloreRecipe recipe, int batchSize)
	{
		if (recipe.mode() == HerbloreBankMode.MAKE_SUPER_COMBAT
			&& Microbot.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY)
				!= SUPER_COMBAT_X_AMOUNT)
		{
			Microbot.status = "Set bank Withdraw-X to 7";
			log.warn(
				"Super combat potions require the bank's configured Withdraw-X to be 7; configuredX={}.",
				Microbot.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY));
			return false;
		}

		for (int ingredientId : recipe.ingredientIds())
		{
			int withdrawAmount = recipe.mode() == HerbloreBankMode.MAKE_SUPER_COMBAT
				? SUPER_COMBAT_X_AMOUNT
				: batchSize;
			if (!withdrawEfficiently(ingredientId, withdrawAmount)
				|| Rs2Inventory.itemQuantity(ingredientId) < batchSize)
			{
				return false;
			}
		}
		return true;
	}

	/**
	 * Uses a single Withdraw-X action when the requested amount matches the
	 * player's existing bank-X preset. A short final stack uses Withdraw-All.
	 * Repeated Withdraw-1 actions remain the no-dialog fallback when the
	 * requested amount differs from the preset. Super combat recipes always
	 * request seven so a partial final batch still uses the saved X action for
	 * ingredients that have at least seven remaining.
	 */
	private boolean withdrawEfficiently(int itemId, int amount)
	{
		int bankQuantity = Rs2Bank.count(itemId);
		if (bankQuantity <= 0)
		{
			return false;
		}
		int target = Rs2Inventory.itemQuantity(itemId)
			+ Math.min(amount, bankQuantity);

		if (bankQuantity <= amount)
		{
			log.debug("Withdrawing all {} of item {}.", bankQuantity, itemId);
			return Rs2Bank.withdrawAll(itemId)
				&& sleepUntil(() -> Rs2Inventory.itemQuantity(itemId) >= target, 2_500);
		}

		int presetX = Microbot.getVarbitValue(VarbitID.BANK_REQUESTEDQUANTITY);
		if (presetX == amount)
		{
			log.debug("Using preset Withdraw-X={} for item {}.", presetX, itemId);
			return Rs2Bank.withdrawX(itemId, amount)
				&& sleepUntil(() -> Rs2Inventory.itemQuantity(itemId) >= target, 2_500);
		}

		log.debug(
			"Preset Withdraw-X={} does not match batch {}; using Withdraw-1 fallback for item {}.",
			presetX,
			amount,
			itemId);
		while (!stopRequested && Rs2Inventory.itemQuantity(itemId) < target)
		{
			int before = Rs2Inventory.itemQuantity(itemId);
			if (!Rs2Bank.withdrawOne(itemId))
			{
				return false;
			}
			if (!sleepUntil(() -> Rs2Inventory.itemQuantity(itemId) > before, 1_800))
			{
				return false;
			}
			sleep(35, 80);
		}
		return Rs2Inventory.itemQuantity(itemId) >= target;
	}

	private int cleanBatch(HerbloreRecipe recipe)
	{
		int grimyBefore = Rs2Inventory.itemQuantity(recipe.primaryId());
		for (int pass = 0;
			pass < CLEANING_PASSES
				&& !stopRequested
				&& Rs2Inventory.itemQuantity(recipe.primaryId()) > 0;
			pass++)
		{
			List<Rs2ItemModel> grimyHerbs = Rs2Inventory.getList(
				item -> item.getId() == recipe.primaryId());
			grimyHerbs.sort(Comparator.comparingInt(Rs2ItemModel::getSlot));
			if (grimyHerbs.isEmpty())
			{
				break;
			}

			int dirtyBeforePass = Rs2Inventory.itemQuantity(recipe.primaryId());
			for (Rs2ItemModel grimyHerb : grimyHerbs)
			{
				if (stopRequested || Thread.currentThread().isInterrupted())
				{
					return grimyBefore - Rs2Inventory.itemQuantity(recipe.primaryId());
				}
				Rs2Inventory.interact(grimyHerb, "Clean");
				// The first pass is intentionally fast. A slower retry pass
				// catches any packets the private server declined.
				if (pass == 0)
				{
					sleep(25, 45);
				}
				else
				{
					sleep(55, 85);
				}
			}

			sleepUntil(
				() -> Rs2Inventory.itemQuantity(recipe.primaryId()) < dirtyBeforePass,
				1_500);
			sleepUntil(
				() -> Rs2Inventory.itemQuantity(recipe.primaryId()) == 0,
				1_000);
		}
		return grimyBefore - Rs2Inventory.itemQuantity(recipe.primaryId());
	}

	private int mixBatch(HerbloreRecipe recipe)
	{
		Map<Integer, Integer> ingredientsBefore =
			inventoryIngredientQuantities(recipe);
		if (!hasCompleteIngredientSet(ingredientsBefore))
		{
			return 0;
		}
		int outputBefore =
			Rs2Inventory.itemQuantity(recipe.outputId());

		if (!Rs2Inventory.combine(recipe.primaryId(), recipe.secondaryId()))
		{
			return 0;
		}

		if (!HerbloreProductionInterface.selectMakeAll(recipe))
		{
			log.warn("Could not select the product for {} on the production interface.", recipe.name());
			return 0;
		}

		if (!sleepUntil(
			() -> ingredientProgressed(
				recipe, ingredientsBefore, outputBefore),
			8_000))
		{
			return 0;
		}

		Map<Integer, Integer> lastIngredients =
			inventoryIngredientQuantities(recipe);
		int lastOutput =
			Rs2Inventory.itemQuantity(recipe.outputId());
		long lastProgressAt = System.currentTimeMillis();
		long deadline = lastProgressAt + 75_000;
		long lastInterfaceRetryAt = 0;

		while (!stopRequested
			&& System.currentTimeMillis() < deadline
			&& hasCompleteIngredientSet(lastIngredients))
		{
			long now = System.currentTimeMillis();
			if (Rs2Widget.isProductionWidgetOpen()
				&& now - lastProgressAt > 2_000
				&& now - lastInterfaceRetryAt > 2_000)
			{
				HerbloreProductionInterface.selectMakeAll(recipe);
				lastInterfaceRetryAt = now;
			}

			Map<Integer, Integer> currentIngredients =
				inventoryIngredientQuantities(recipe);
			int currentOutput =
				Rs2Inventory.itemQuantity(recipe.outputId());
			if (!currentIngredients.equals(lastIngredients)
				|| currentOutput != lastOutput)
			{
				lastIngredients = currentIngredients;
				lastOutput = currentOutput;
				lastProgressAt = System.currentTimeMillis();
			}
			else if (now - lastProgressAt > 8_000)
			{
				break;
			}
			sleep(200, 300);
		}

		int outputMade = Math.max(
			0,
			Rs2Inventory.itemQuantity(recipe.outputId())
				- outputBefore);
		if (outputMade > 0)
		{
			return outputMade;
		}

		int consumedSets = Integer.MAX_VALUE;
		for (int ingredientId : recipe.ingredientIds())
		{
			int consumed = ingredientsBefore.getOrDefault(
				ingredientId, 0)
				- Rs2Inventory.itemQuantity(ingredientId);
			consumedSets = Math.min(consumedSets, consumed);
		}
		return Math.max(
			0,
			consumedSets == Integer.MAX_VALUE ? 0 : consumedSets);
	}

	private boolean ingredientProgressed(
		HerbloreRecipe recipe,
		Map<Integer, Integer> ingredientsBefore,
		int outputBefore)
	{
		if (Rs2Inventory.itemQuantity(recipe.outputId()) > outputBefore)
		{
			return true;
		}
		for (int ingredientId : recipe.ingredientIds())
		{
			if (Rs2Inventory.itemQuantity(ingredientId)
				< ingredientsBefore.getOrDefault(ingredientId, 0))
			{
				return true;
			}
		}
		return false;
	}

	private Map<Integer, Integer> inventoryIngredientQuantities(
		HerbloreRecipe recipe)
	{
		Map<Integer, Integer> quantities = new HashMap<>();
		for (int ingredientId : recipe.ingredientIds())
		{
			quantities.put(
				ingredientId,
				Rs2Inventory.itemQuantity(ingredientId));
		}
		return quantities;
	}

	private boolean hasCompleteIngredientSet(
		Map<Integer, Integer> quantities)
	{
		return quantities.values().stream()
			.allMatch(quantity -> quantity > 0);
	}

	private void announceRecipe(HerbloreRecipe recipe)
	{
		if (recipe.name().equals(lastAnnouncedRecipe))
		{
			return;
		}
		lastAnnouncedRecipe = recipe.name();
		announce((recipe.isCleaning() ? "Cleaning: " : "Making: ") + recipe.name());
	}

	private void stopAfterFailures(String reason)
	{
		Microbot.status = "Herblore Bank blocked";
		log.warn("Herblore Bank blocked: {}", reason);
		announce("Stopped: " + reason);
	}

	private void announce(String message)
	{
		chatMessageManager.queue(QueuedMessage.builder()
			.type(ChatMessageType.GAMEMESSAGE)
			.runeLiteFormattedMessage(
				"<col=43d9ff>[Herblore Bank]</col> " + message)
			.build());
	}
}
