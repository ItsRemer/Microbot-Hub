package net.runelite.client.plugins.microbot.leaguetasks;

import com.google.inject.Provides;
import java.awt.AWTException;
import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.VarClientIntChanged;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.PluginConstants;
import net.runelite.client.plugins.microbot.nearreality.teleport.NearRealityTeleportService;
import net.runelite.client.plugins.microbot.util.mouse.BotEventGuard;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "<html>[<font color=#00ff00>A</font>] NR League Tasks",
	description = "Near-Reality league task scanner, safe task engine, and reusable teleport recorder",
	tags = {"league", "tasks", "automation", "near-reality", "teleport"},
	authors = {"ItsRemer", "OpenAI"},
	version = LeagueTasksPlugin.version,
	minClientVersion = "2.6.14",
	enabledByDefault = PluginConstants.DEFAULT_ENABLED,
	isExternal = PluginConstants.IS_EXTERNAL)
public final class LeagueTasksPlugin extends Plugin
{
	static final String version = "0.1.58-nr";
	private static final Path WIDGET_PATH = Paths.get(
		System.getProperty("user.home"), ".near-reality", "diagnostics", "nr-interface-widgets.txt");
	private static final long SHOP_PROBE_WINDOW_MS = 90_000;
	private static final Set<Integer> KNOWN_SHOP_GROUPS = Set.of(
		InterfaceID.SHOPMAIN,
		InterfaceID.SHOPSIDE,
		InterfaceID.OMNISHOP_MAIN,
		InterfaceID.OMNISHOP_SIDE);

	@Inject
	private Client client;
	@Inject
	private ClientThread clientThread;
	@Inject
	private LeagueTasksConfig config;
	@Inject
	private LeagueTaskService taskService;
	@Inject
	private LeagueTaskScript taskScript;
	@Inject
	private LeagueTasksOverlay overlay;
	@Inject
	private OverlayManager overlayManager;
	@Inject
	private MouseManager mouseManager;
	private int refreshTicks;
	private volatile PendingManualClick pendingManualClick;
	private final Set<Integer> pendingShopGroupDumps = new HashSet<>();
	private final Map<Integer, Integer> shopContainerSignatures = new HashMap<>();
	private long shopProbeUntil;
	private String activeShopCategory = "";
	private boolean pendingLeagueWidgetDump;
	private boolean loginSessionInitialized;
	private final MouseAdapter movementProbe = new MouseAdapter()
	{
		@Override
		public MouseEvent mousePressed(MouseEvent event)
		{
			if (event.getButton() == MouseEvent.BUTTON1 && !BotEventGuard.isSynthetic())
			{
				pendingManualClick = new PendingManualClick(
					event.getX(),
					event.getY(),
					System.currentTimeMillis());
			}
			return event;
		}
	};

	public LeagueTasksPlugin()
	{
	}

	@Provides
	LeagueTasksConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(LeagueTasksConfig.class);
	}

	@Override
	protected void startUp() throws AWTException
	{
		NearRealityTeleportService.registerBuiltInRoutes();
		mouseManager.registerMouseListener(movementProbe);
		overlayManager.add(overlay);
		taskScript.start();
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				initializeLoginSession();
			}
		});
		log.info("Started NR League Tasks {} with {} known teleport route(s)",
			version, NearRealityTeleportService.getKnownDestinationNames().size());
	}

	@Override
	protected void shutDown()
	{
		taskScript.shutdown();
		NearRealityTeleportService.cancelRecording();
		mouseManager.unregisterMouseListener(movementProbe);
		pendingManualClick = null;
		pendingShopGroupDumps.clear();
		shopContainerSignatures.clear();
		shopProbeUntil = 0;
		activeShopCategory = "";
		pendingLeagueWidgetDump = false;
		loginSessionInitialized = false;
		overlayManager.remove(overlay);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (state == GameState.LOGIN_SCREEN
			|| state == GameState.LOGIN_SCREEN_AUTHENTICATOR)
		{
			loginSessionInitialized = false;
		}
		else if (state == GameState.LOGGED_IN && !loginSessionInitialized)
		{
			initializeLoginSession();
		}
	}

	private void initializeLoginSession()
	{
		loginSessionInitialized = true;
		NearRealityUniversalShopService.resetAvailability();
		taskScript.resetBankSnapshot();
		taskService.resetLiveMenuCapture();
		taskService.scanCatalog(config.exportTaskSnapshot());
	}

	@Subscribe
	public void onVarClientIntChanged(VarClientIntChanged event)
	{
		int index = event.getIndex();
		if (index == VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE
			|| index == VarClientID.LEAGUE_TASK_MENU_ENTRY_ID
			|| index == VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK
			|| index == VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK_ID)
		{
			taskService.onLeagueMenuVarcChanged(index);
			if (index == VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE
				&& client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE) == 0)
			{
				pendingLeagueWidgetDump = !taskService.isLiveMenuVerified();
			}
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (KNOWN_SHOP_GROUPS.contains(event.getGroupId()) || isShopProbeActive())
		{
			pendingShopGroupDumps.add(event.getGroupId());
		}
		if (event.getGroupId() == InterfaceID.LEAGUE_TASKS)
		{
			taskService.scanCatalog(config.exportTaskSnapshot());
			dumpWidgetGroup(event.getGroupId(), "league-task-interface");
		}
		else if (config.recordTeleports() && NearRealityTeleportService.isRecording())
		{
			dumpWidgetGroup(event.getGroupId(), "teleport-route");
		}
	}

	@Subscribe(priority = 1000)
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		boolean synthetic = BotEventGuard.isSynthetic() || Microbot.targetMenu != null;
		logShopMenuAction(event, synthetic);
		logProductionMenuAction(event, synthetic);
		logLeagueMenuAction(event, synthetic);
		logObjectMenuAction(event, synthetic);
		if (config.recordTeleports())
		{
			NearRealityTeleportService.observeMenuAction(event, synthetic);
		}
	}

	private void logProductionMenuAction(MenuOptionClicked event, boolean synthetic)
	{
		if (event == null || event.getMenuEntry() == null)
		{
			return;
		}
		MenuEntry entry = event.getMenuEntry();
		if (entry.getParam1() >>> 16 != InterfaceID.SKILLMULTI)
		{
			return;
		}
		MenuAction type = entry.getType();
		log.info("NR production menu click: source={} packet={} opcode={} "
				+ "param0={} param1={} identifier={} itemId={} worldViewId={} "
				+ "option={} target={}",
			synthetic ? "synthetic" : "manual",
			type,
			type.getId(),
			entry.getParam0(),
			entry.getParam1(),
			entry.getIdentifier(),
			entry.getItemId(),
			entry.getWorldViewId(),
			entry.getOption(),
			entry.getTarget());
	}

	private void logLeagueMenuAction(MenuOptionClicked event, boolean synthetic)
	{
		if (event == null || event.getMenuEntry() == null)
		{
			return;
		}
		MenuEntry entry = event.getMenuEntry();
		if (entry.getParam1() >>> 16 != InterfaceID.LEAGUE_TASKS)
		{
			return;
		}
		pendingLeagueWidgetDump = !taskService.isLiveMenuVerified();
		MenuAction type = entry.getType();
		log.info("NR league menu click: source={} packet={} opcode={} "
				+ "param0={} param1={} identifier={} itemId={} worldViewId={} "
				+ "option={} target={}",
			synthetic ? "synthetic" : "manual",
			type,
			type.getId(),
			entry.getParam0(),
			entry.getParam1(),
			entry.getIdentifier(),
			entry.getItemId(),
			entry.getWorldViewId(),
			entry.getOption(),
			entry.getTarget());
	}

	private void logShopMenuAction(MenuOptionClicked event, boolean synthetic)
	{
		if (event == null || event.getMenuEntry() == null)
		{
			return;
		}

		MenuEntry entry = event.getMenuEntry();
		if (isUniversalShopOpeningAction(entry))
		{
			armShopProbe();
		}

		String optionCategory = UniversalShopPolicy.category(entry.getOption());
		String targetCategory = UniversalShopPolicy.category(entry.getTarget());
		String selectedCategory = !optionCategory.isEmpty() ? optionCategory : targetCategory;
		UniversalShopPolicy.Access access = selectedCategory.isEmpty()
			? UniversalShopPolicy.Access.UNKNOWN
			: UniversalShopPolicy.classify(selectedCategory);

		if (isShopProbeActive() && access == UniversalShopPolicy.Access.BLOCKED && synthetic)
		{
			event.consume();
			log.warn("NR shop blocked synthetic category action: category={} option={} target={}",
				selectedCategory, entry.getOption(), entry.getTarget());
			return;
		}
		if (isShopProbeActive() && access == UniversalShopPolicy.Access.ALLOWED)
		{
			activeShopCategory = selectedCategory;
		}

		int widgetGroup = entry.getParam1() >>> 16;
		boolean knownShopWidget = KNOWN_SHOP_GROUPS.contains(widgetGroup);
		if (!isShopProbeActive() && !knownShopWidget)
		{
			return;
		}

		MenuAction type = entry.getType();
		log.info("NR shop menu click: source={} packet={} opcode={} "
				+ "payloadOrder=param0,param1,identifier,itemId,worldViewId "
				+ "param0={} param1={} identifier={} itemId={} worldViewId={} "
				+ "option={} target={} category={} access={} forceLeft={} deprioritized={} player={}",
			synthetic ? "synthetic" : "manual",
			type,
			type.getId(),
			entry.getParam0(),
			entry.getParam1(),
			entry.getIdentifier(),
			entry.getItemId(),
			entry.getWorldViewId(),
			entry.getOption(),
			entry.getTarget(),
			selectedCategory,
			access,
			entry.isForceLeftClick(),
			entry.isDeprioritized(),
			worldLocation());
	}

	private void armShopProbe()
	{
		shopProbeUntil = System.currentTimeMillis() + SHOP_PROBE_WINDOW_MS;
		activeShopCategory = "";
		pendingShopGroupDumps.clear();
		shopContainerSignatures.clear();
		log.info("NR Universal Shop probe armed for {} seconds; allowed={} blocked={}",
			SHOP_PROBE_WINDOW_MS / 1_000,
			UniversalShopPolicy.allowedCategories(),
			UniversalShopPolicy.blockedCategories());
	}

	private boolean isShopProbeActive()
	{
		return System.currentTimeMillis() <= shopProbeUntil;
	}

	private static boolean isUniversalShopOpeningAction(MenuEntry entry)
	{
		if (entry == null || !isNpcAction(entry.getType()))
		{
			return false;
		}
		String option = UniversalShopPolicy.normalize(entry.getOption());
		String target = UniversalShopPolicy.normalize(entry.getTarget());
		return option.equals("trade")
			|| option.equals("shop")
			|| option.equals("open") && (target.contains("universal")
				|| target.contains("shop")
				|| target.contains("keeper"));
	}

	private static boolean isNpcAction(MenuAction type)
	{
		return type == MenuAction.NPC_FIRST_OPTION
			|| type == MenuAction.NPC_SECOND_OPTION
			|| type == MenuAction.NPC_THIRD_OPTION
			|| type == MenuAction.NPC_FOURTH_OPTION
			|| type == MenuAction.NPC_FIFTH_OPTION;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (!isShopProbeActive() || event == null || event.getItemContainer() == null)
		{
			return;
		}

		Item[] items = event.getItemContainer().getItems();
		if (items == null)
		{
			return;
		}
		int signature = containerSignature(items);
		Integer previousSignature = shopContainerSignatures.put(event.getContainerId(), signature);
		if (previousSignature != null && previousSignature == signature)
		{
			return;
		}

		StringBuilder sample = new StringBuilder();
		int populated = 0;
		for (int slot = 0; slot < items.length && populated < 50; slot++)
		{
			Item item = items[slot];
			if (item == null || item.getId() < 0)
			{
				continue;
			}
			if (sample.length() > 0)
			{
				sample.append(", ");
			}
			ItemComposition composition = client.getItemDefinition(item.getId());
			sample.append(slot)
				.append(':')
				.append(item.getId())
				.append('x')
				.append(item.getQuantity())
				.append('(')
				.append(composition == null ? "?" : clean(composition.getName()))
				.append(')');
			populated++;
		}
		log.info("NR shop container change: containerId={} slots={} populated={} "
				+ "activeCategory={} items=[{}]",
			event.getContainerId(),
			items.length,
			populated,
			activeShopCategory,
			sample);
	}

	private static int containerSignature(Item[] items)
	{
		int result = 1;
		for (Item item : items)
		{
			result = 31 * result + (item == null ? 0 : item.getId());
			result = 31 * result + (item == null ? 0 : item.getQuantity());
		}
		return result;
	}

	private void logObjectMenuAction(MenuOptionClicked event, boolean synthetic)
	{
		if (event == null || event.getMenuEntry() == null)
		{
			return;
		}

		MenuEntry entry = event.getMenuEntry();
		MenuAction type = entry.getType();
		if (type != MenuAction.WIDGET_TARGET_ON_GAME_OBJECT
			&& type != MenuAction.GAME_OBJECT_FIRST_OPTION
			&& type != MenuAction.GAME_OBJECT_SECOND_OPTION
			&& type != MenuAction.GAME_OBJECT_THIRD_OPTION
			&& type != MenuAction.GAME_OBJECT_FOURTH_OPTION
			&& type != MenuAction.GAME_OBJECT_FIFTH_OPTION)
		{
			return;
		}

		log.info("NR object menu click: source={} packet={} opcode={} option={} target={} "
				+ "identifier={} param0={} param1={} itemId={} worldViewId={} "
				+ "forceLeft={} deprioritized={} player={}",
			synthetic ? "synthetic" : "manual",
			type,
			type.getId(),
			entry.getOption(),
			entry.getTarget(),
			entry.getIdentifier(),
			entry.getParam0(),
			entry.getParam1(),
			entry.getItemId(),
			entry.getWorldViewId(),
			entry.isForceLeftClick(),
			entry.isDeprioritized(),
			worldLocation());
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		logManualMovementProbe();
		dumpPendingShopGroups();
		taskService.pollLiveMenuCapture();
		if (pendingLeagueWidgetDump && !taskService.isLiveMenuVerified())
		{
			pendingLeagueWidgetDump = false;
			dumpWidgetGroup(InterfaceID.LEAGUE_TASKS, "league-task-live-build");
		}
		if (config.recordTeleports())
		{
			NearRealityTeleportService.onGameTick();
		}
		if (++refreshTicks >= 5)
		{
			refreshTicks = 0;
			taskService.refreshCompletion();
		}
	}

	private void dumpPendingShopGroups()
	{
		if (pendingShopGroupDumps.isEmpty())
		{
			return;
		}
		Set<Integer> groups = new HashSet<>(pendingShopGroupDumps);
		pendingShopGroupDumps.clear();
		for (int groupId : groups)
		{
			dumpWidgetGroup(groupId, "universal-shop-probe");
			log.info("NR shop interface snapshot: group={} path={}", groupId, WIDGET_PATH);
		}
	}

	private void logManualMovementProbe()
	{
		PendingManualClick click = pendingManualClick;
		if (click == null)
		{
			return;
		}
		if (System.currentTimeMillis() - click.timestamp > 3_000)
		{
			pendingManualClick = null;
			return;
		}

		WorldPoint destination;
		try
		{
			destination = destinationLocation();
		}
		catch (RuntimeException ex)
		{
			log.debug("Unable to decode the manual movement destination", ex);
			pendingManualClick = null;
			return;
		}
		if (destination == null)
		{
			return;
		}

		WorldPoint origin = worldLocation();
		Dimension real = client.getRealDimensions();
		Dimension stretched = client.getStretchedDimensions();
		log.info("NR manual movement click: canvas=({}, {}) origin={} destination={} "
				+ "zoom={} yaw={} resized={} stretched={} real={} stretchedSize={}",
			click.x,
			click.y,
			origin,
			destination,
			client.getMinimapZoom(),
			client.getCameraYawTarget(),
			client.isResized(),
			client.isStretchedEnabled(),
			real,
			stretched);
		pendingManualClick = null;
	}

	private WorldPoint worldLocation()
	{
		return client.getLocalPlayer() == null ? null : client.getLocalPlayer().getWorldLocation();
	}

	private WorldPoint destinationLocation()
	{
		LocalPoint destination = client.getLocalDestinationLocation();
		return destination == null ? null : WorldPoint.fromLocal(client, destination);
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if ((event.getType() == ChatMessageType.GAMEMESSAGE
			|| event.getType() == ChatMessageType.SPAM)
			&& event.getMessage() != null
			&& event.getMessage().toLowerCase().contains("league task complete"))
		{
			taskService.refreshCompletion();
			if (config.exportTaskSnapshot())
			{
				taskService.exportSnapshot();
			}
		}
	}

	private void dumpWidgetGroup(int groupId, String reason)
	{
		try
		{
			Files.createDirectories(WIDGET_PATH.getParent());
			StringBuilder output = new StringBuilder();
			output.append("SNAPSHOT ")
				.append(Instant.now())
				.append(" reason=").append(reason)
				.append(" group=").append(groupId)
				.append(System.lineSeparator());
			Set<Widget> visited = Collections.newSetFromMap(new IdentityHashMap<>());
			Widget[] roots = client.getWidgetRoots();
			if (roots != null)
			{
				for (Widget root : roots)
				{
					if (root != null && root.getId() >>> 16 == groupId)
					{
						appendWidget(output, root, 0, visited);
					}
				}
			}
			/*
			 * Near-Reality does not consistently expose modal interface components
			 * through getWidgetRoots(), so probe the loaded group directly too.
			 */
			for (int childId = 0; childId < 256; childId++)
			{
				try
				{
					appendWidget(output, client.getWidget(groupId, childId), 0, visited);
				}
				catch (RuntimeException ignored)
				{
					// A missing child is expected in the sparse component group.
				}
			}
			Files.write(
				WIDGET_PATH,
				output.toString().getBytes(StandardCharsets.UTF_8),
				StandardOpenOption.CREATE,
				StandardOpenOption.APPEND);
		}
		catch (IOException | RuntimeException ex)
		{
			log.warn("Unable to dump interface group {}", groupId, ex);
		}
	}

	private void appendWidget(StringBuilder output, Widget widget, int depth, Set<Widget> visited)
	{
		if (widget == null || depth > 12 || !visited.add(widget))
		{
			return;
		}
		output.append("  ".repeat(depth))
			.append("id=").append(widget.getId())
			.append(" index=").append(widget.getIndex())
			.append(" hidden=").append(widget.isHidden())
			.append(" type=").append(widget.getType())
			.append(" contentType=").append(widget.getContentType())
			.append(" text=").append(clean(widget.getText()))
			.append(" name=").append(clean(widget.getName()))
			.append(" item=").append(widget.getItemId())
			.append(" actions=").append(java.util.Arrays.toString(widget.getActions()));
		if (widget.getId() >>> 16 == InterfaceID.LEAGUE_TASKS)
		{
			output.append(" onOp=").append(listener(widget.getOnOpListener()))
				.append(" onLoad=").append(listener(widget.getOnLoadListener()));
		}
		output
			.append(System.lineSeparator());

		appendChildren(output, widget.getChildren(), depth, visited);
		appendChildren(output, widget.getDynamicChildren(), depth, visited);
		appendChildren(output, widget.getStaticChildren(), depth, visited);
		appendChildren(output, widget.getNestedChildren(), depth, visited);
	}

	private void appendChildren(StringBuilder output, Widget[] children, int depth, Set<Widget> visited)
	{
		if (children == null)
		{
			return;
		}
		for (Widget child : children)
		{
			appendWidget(output, child, depth + 1, visited);
		}
	}

	private static String clean(String value)
	{
		return value == null ? "" : value
			.replace('\r', ' ')
			.replace('\n', ' ')
			.replaceAll("\\s+", " ")
			.trim();
	}

	private static String listener(Object[] values)
	{
		if (values == null)
		{
			return "null";
		}
		String value = java.util.Arrays.deepToString(values);
		return value.length() <= 300 ? value : value.substring(0, 300) + "...";
	}

	private static final class PendingManualClick
	{
		private final int x;
		private final int y;
		private final long timestamp;

		private PendingManualClick(
			int x,
			int y,
			long timestamp)
		{
			this.x = x;
			this.y = y;
			this.timestamp = timestamp;
		}
	}
}
