package net.runelite.client.plugins.microbot.leaguetasks;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.VarClientID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.microbot.nearreality.NearRealityDbTableReader;

@Slf4j
@Singleton
public final class LeagueTaskService
{
	private static final Path EXPORT_PATH = Paths.get(
		System.getProperty("user.home"), ".near-reality", "diagnostics", "league-tasks.tsv");
	private static final List<Integer> KNOWN_LEAGUE_TASK_ROWS = knownLeagueTaskRows();
	private static final int LEAGUE_TRACKING_BASE =
		DBTableID.Action.Row.LEAGUE_TASK_ALL_MEDIUM_COMBAT_ACHIEVEMENTS;
	private static final int FILTER_TIER = (InterfaceID.LEAGUE_TASKS << 16) | 28;
	private static final int FILTER_TYPE = (InterfaceID.LEAGUE_TASKS << 16) | 29;
	private static final int FILTER_AREA = (InterfaceID.LEAGUE_TASKS << 16) | 30;
	private static final int FILTER_COMPLETED = (InterfaceID.LEAGUE_TASKS << 16) | 32;
	private static final int FILTER_PACTS = (InterfaceID.LEAGUE_TASKS << 16) | 33;
	private static final int FILTER_VALUE_CHILD = 4;
	private static final int TASK_HEADER_COMPONENT = (InterfaceID.LEAGUE_TASKS << 16) | 2;
	private static final int TASK_HEADER_TEXT_CHILD = 1;
	private static final int TASK_LIST_COMPONENT = (InterfaceID.LEAGUE_TASKS << 16) | 18;
	private static final int TASK_ROW_ON_OP_SCRIPT = 9420;
	private static final int MAX_LIVE_MENU_SETTLE_POLLS = 10;

	/*
	 * Jagex stores league completion as a bitset spread over these historical
	 * varplayers. The DB tracking ID selects the word and bit.
	 */
	private static final int[] COMPLETION_VARPS = {
		VarPlayerID.LEAGUE_TASK_COMPLETED_0,
		VarPlayerID.LEAGUE_TASK_COMPLETED_1,
		VarPlayerID.LEAGUE_TASK_COMPLETED_2,
		VarPlayerID.LEAGUE_TASK_COMPLETED_3,
		VarPlayerID.LEAGUE_TASK_COMPLETED_4,
		VarPlayerID.LEAGUE_TASK_COMPLETED_5,
		VarPlayerID.LEAGUE_TASK_COMPLETED_6,
		VarPlayerID.LEAGUE_TASK_COMPLETED_7,
		VarPlayerID.LEAGUE_TASK_COMPLETED_8,
		VarPlayerID.LEAGUE_TASK_COMPLETED_9,
		VarPlayerID.LEAGUE_TASK_COMPLETED_10,
		VarPlayerID.LEAGUE_TASK_COMPLETED_11,
		VarPlayerID.LEAGUE_TASK_COMPLETED_12,
		VarPlayerID.LEAGUE_TASK_COMPLETED_13,
		VarPlayerID.LEAGUE_TASK_COMPLETED_14,
		VarPlayerID.LEAGUE_TASK_COMPLETED_15,
		VarPlayerID.LEAGUE_TASK_COMPLETED_16,
		VarPlayerID.LEAGUE_TASK_COMPLETED_17,
		VarPlayerID.LEAGUE_TASK_COMPLETED_18,
		VarPlayerID.LEAGUE_TASK_COMPLETED_19,
		VarPlayerID.LEAGUE_TASK_COMPLETED_20,
		VarPlayerID.LEAGUE_TASK_COMPLETED_21,
		VarPlayerID.LEAGUE_TASK_COMPLETED_22,
		VarPlayerID.LEAGUE_TASK_COMPLETED_23,
		VarPlayerID.LEAGUE_TASK_COMPLETED_24,
		VarPlayerID.LEAGUE_TASK_COMPLETED_25,
		VarPlayerID.LEAGUE_TASK_COMPLETED_26,
		VarPlayerID.LEAGUE_TASK_COMPLETED_27,
		VarPlayerID.LEAGUE_TASK_COMPLETED_28,
		VarPlayerID.LEAGUE_TASK_COMPLETED_29,
		VarPlayerID.LEAGUE_TASK_COMPLETED_30,
		VarPlayerID.LEAGUE_TASK_COMPLETED_31,
		VarPlayerID.LEAGUE_TASK_COMPLETED_32,
		VarPlayerID.LEAGUE_TASK_COMPLETED_33,
		VarPlayerID.LEAGUE_TASK_COMPLETED_34,
		VarPlayerID.LEAGUE_TASK_COMPLETED_35,
		VarPlayerID.LEAGUE_TASK_COMPLETED_36,
		VarPlayerID.LEAGUE_TASK_COMPLETED_37,
		VarPlayerID.LEAGUE_TASK_COMPLETED_38,
		VarPlayerID.LEAGUE_TASK_COMPLETED_39,
		VarPlayerID.LEAGUE_TASK_COMPLETED_40,
		VarPlayerID.LEAGUE_TASK_COMPLETED_41,
		VarPlayerID.LEAGUE_TASK_COMPLETED_42,
		VarPlayerID.LEAGUE_TASK_COMPLETED_43,
		VarPlayerID.LEAGUE_TASK_COMPLETED_44,
		VarPlayerID.LEAGUE_TASK_COMPLETED_45,
		VarPlayerID.LEAGUE_TASK_COMPLETED_46,
		VarPlayerID.LEAGUE_TASK_COMPLETED_47,
		VarPlayerID.LEAGUE_TASK_COMPLETED_48,
		VarPlayerID.LEAGUE_TASK_COMPLETED_49,
		VarPlayerID.LEAGUE_TASK_COMPLETED_50,
		VarPlayerID.LEAGUE_TASK_COMPLETED_51,
		VarPlayerID.LEAGUE_TASK_COMPLETED_52,
		VarPlayerID.LEAGUE_TASK_COMPLETED_53,
		VarPlayerID.LEAGUE_TASK_COMPLETED_54,
		VarPlayerID.LEAGUE_TASK_COMPLETED_55,
		VarPlayerID.LEAGUE_TASK_COMPLETED_56,
		VarPlayerID.LEAGUE_TASK_COMPLETED_57,
		VarPlayerID.LEAGUE_TASK_COMPLETED_58,
		VarPlayerID.LEAGUE_TASK_COMPLETED_59,
		VarPlayerID.LEAGUE_TASK_COMPLETED_60,
		VarPlayerID.LEAGUE_TASK_COMPLETED_61,
		/*
		 * League VI extends the historical 62-word task bitset with three
		 * additional words, covering tracking IDs through 2079.
		 */
		VarPlayerID.LEAGUE_6_TASKS_VARP1,
		VarPlayerID.LEAGUE_6_TASKS_VARP2,
		VarPlayerID.LEAGUE_6_TASKS_VARP3
	};

	private final Client client;
	private final AtomicReference<List<LeagueTaskSnapshot>> tasks =
		new AtomicReference<>(Collections.emptyList());
	private final AtomicReference<Set<Integer>> liveIncompleteRows =
		new AtomicReference<>(Collections.emptySet());
	private final Set<Integer> pendingLiveEntryIds = new LinkedHashSet<>();
	private final Set<Integer> pendingSelectedTasks = new LinkedHashSet<>();
	private final Set<Integer> pendingSelectedTaskIds = new LinkedHashSet<>();
	private volatile boolean catalogLoaded;
	private volatile boolean catalogSelectionVerified;
	private volatile boolean completionMappingVerified;
	private volatile String catalogSource = "unavailable";
	private volatile int trackingOffset;
	private volatile int storedCompletedCount;
	private volatile int expectedCompletedCount;
	private volatile int points;
	private volatile boolean liveMenuVerified;
	private boolean liveMenuCaptureActive;
	private int liveMenuSettlePolls;

	@Inject
	LeagueTaskService(Client client)
	{
		this.client = client;
	}

	public void scanCatalog(boolean export)
	{
		List<Integer> indexedRows;
		try
		{
			indexedRows = client.getDBTableRows(DBTableID.Action.ID);
		}
		catch (RuntimeException ex)
		{
			log.debug("Near-Reality Action DB master index is unavailable", ex);
			indexedRows = Collections.emptyList();
		}

		CatalogDiscovery indexed = discover(indexedRows);
		CatalogDiscovery constants = indexed.current.isEmpty()
			? discover(KNOWN_LEAGUE_TASK_ROWS)
			: CatalogDiscovery.empty();

		List<LeagueTaskSnapshot> discovered;
		if (!indexed.current.isEmpty())
		{
			discovered = indexed.current;
			catalogSelectionVerified = true;
			catalogSource = "action-index/current-flag";
		}
		else if (!constants.current.isEmpty())
		{
			discovered = constants.current;
			catalogSelectionVerified = true;
			catalogSource = "gameval-rows/current-flag";
		}
		else if (!constants.decodable.isEmpty())
		{
			/*
			 * Some private-server caches retain the task rows but leave Jagex's
			 * current-league flag unset. Export those rows for diagnosis, but keep
			 * automation locked until a live NR selector has been verified.
			 */
			discovered = constants.decodable;
			catalogSelectionVerified = false;
			catalogSource = "gameval-rows/unfiltered";
		}
		else
		{
			discovered = indexed.decodable;
			catalogSelectionVerified = false;
			catalogSource = "action-index/unfiltered";
		}

		discovered = new ArrayList<>(discovered);
		discovered.sort(Comparator
			.comparingInt(LeagueTaskSnapshot::getDifficulty)
			.thenComparing(LeagueTaskSnapshot::getName, String.CASE_INSENSITIVE_ORDER));
		tasks.set(Collections.unmodifiableList(discovered));
		catalogLoaded = !discovered.isEmpty();
		refreshCompletion();
		if (export)
		{
			exportSnapshot();
		}
		log.info("Loaded {} league tasks from {}; indexedRows={} indexedTasks={} indexedCurrent={} "
				+ "knownRows={} knownTasks={} knownCurrent={}; completion map verified={} "
				+ "offset={} activeCompleted={} storedBits={} expected={} points={}",
			discovered.size(),
			catalogSource,
			indexedRows == null ? 0 : indexedRows.size(),
			indexed.decodable.size(),
			indexed.current.size(),
			KNOWN_LEAGUE_TASK_ROWS.size(),
			constants.decodable.size(),
			constants.current.size(),
			completionMappingVerified,
			trackingOffset,
			getCompletedCount(),
			storedCompletedCount,
			expectedCompletedCount,
			points);
	}

	/**
	 * Resets the session-scoped live task authority. The scheduler remains
	 * fail-closed until the League Tasks interface has built an unfiltered
	 * Incomplete view for the current login.
	 */
	public synchronized void resetLiveMenuCapture()
	{
		pendingLiveEntryIds.clear();
		pendingSelectedTasks.clear();
		pendingSelectedTaskIds.clear();
		liveIncompleteRows.set(Collections.emptySet());
		liveMenuVerified = false;
		liveMenuCaptureActive = false;
		liveMenuSettlePolls = 0;
	}

	public synchronized void onLeagueMenuVarcChanged(int index)
	{
		if (index == VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE)
		{
			int active = client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE);
			if (active != 0)
			{
				pendingLiveEntryIds.clear();
				pendingSelectedTasks.clear();
				pendingSelectedTaskIds.clear();
				liveMenuCaptureActive = true;
				liveMenuSettlePolls = 0;
			}
			/*
			 * The final varc event can arrive before the dynamic task-row
			 * widgets have settled. pollLiveMenuCapture() validates them on
			 * the following game tick.
			 */
			return;
		}

		if (!liveMenuCaptureActive
			&& client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE) != 0)
		{
			pendingLiveEntryIds.clear();
			pendingSelectedTasks.clear();
			pendingSelectedTaskIds.clear();
			liveMenuCaptureActive = true;
			liveMenuSettlePolls = 0;
		}
		if (!liveMenuCaptureActive)
		{
			return;
		}

		if (index == VarClientID.LEAGUE_TASK_MENU_ENTRY_ID)
		{
			pendingLiveEntryIds.add(
				client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_ENTRY_ID));
		}
		else if (index == VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK)
		{
			pendingSelectedTasks.add(
				client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK));
		}
		else if (index == VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK_ID)
		{
			pendingSelectedTaskIds.add(
				client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_SELECTED_TASK_ID));
		}
	}

	/**
	 * Covers clients which do not emit the final BUILD_IS_ACTIVE varc event.
	 */
	public synchronized void pollLiveMenuCapture()
	{
		if (liveMenuCaptureActive
			&& client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_BUILD_IS_ACTIVE) == 0)
		{
			finishLiveMenuCapture();
		}
	}

	private void finishLiveMenuCapture()
	{
		if (!liveMenuCaptureActive)
		{
			return;
		}
		liveMenuSettlePolls++;

		String tier = selectedFilter(FILTER_TIER);
		String type = selectedFilter(FILTER_TYPE);
		String area = selectedFilter(FILTER_AREA);
		String completed = selectedFilter(FILTER_COMPLETED);
		String pacts = selectedFilter(FILTER_PACTS);
		String search = client.getVarcStrValue(VarClientID.LEAGUE_TASKS_SEARCH_STRING);
		int total = client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_TOTAL_COUNT);
		int headerTotal = taskHeaderTotal();
		boolean broadIncomplete = equalsFilter(tier, "all")
			&& equalsFilter(type, "all")
			&& equalsFilter(area, "all")
			&& equalsFilter(completed, "incomplete")
			&& equalsFilter(pacts, "all")
			&& (search == null || search.trim().isEmpty());

		Map<Integer, LeagueTaskSnapshot> byRow = new LinkedHashMap<>();
		Map<Integer, LeagueTaskSnapshot> byTracking = new LinkedHashMap<>();
		for (LeagueTaskSnapshot task : tasks.get())
		{
			byRow.put(task.getRowId(), task);
			byTracking.put(task.getTrackingId(), task);
		}

		LiveResolution entryResolution =
			resolveLiveIds("entry", pendingLiveEntryIds, byRow, byTracking);
		LiveResolution selectedResolution =
			resolveLiveIds("selected", pendingSelectedTasks, byRow, byTracking);
		LiveResolution selectedIdResolution =
			resolveLiveIds("selected-id", pendingSelectedTaskIds, byRow, byTracking);
		LiveResolution widgetResolution = resolveTaskRowWidgets(byRow);

		boolean completeCapture = broadIncomplete
			&& total > 0
			&& headerTotal == total
			&& widgetResolution.rawCount == total
			&& widgetResolution.resolvedRows.size() == total
			&& widgetResolution.unresolved.isEmpty();
		boolean settling = broadIncomplete
			&& !completeCapture
			&& liveMenuSettlePolls < MAX_LIVE_MENU_SETTLE_POLLS;
		liveMenuCaptureActive = settling;
		boolean preserved = !completeCapture && liveMenuVerified;
		if (completeCapture)
		{
			liveIncompleteRows.set(Collections.unmodifiableSet(
				new HashSet<>(widgetResolution.resolvedRows)));
			liveMenuVerified = true;
		}
		else if (!preserved)
		{
			liveIncompleteRows.set(Collections.emptySet());
			liveMenuVerified = false;
		}

		if (settling)
		{
			log.debug("League live-menu settling: poll={}/{} rawEntries={} resolved={} "
					+ "menuTotal={} headerTotal={}",
				liveMenuSettlePolls,
				MAX_LIVE_MENU_SETTLE_POLLS,
				widgetResolution.rawCount,
				widgetResolution.resolvedRows.size(),
				total,
				headerTotal);
			return;
		}

		log.info("League live-menu capture: verified={} accepted={} preserved={} settlePolls={} source={} "
				+ "rawEntries={} resolved={} unresolved={} menuTotal={} headerTotal={} "
				+ "candidates=widget:{}/{},entry:{}/{},selected:{}/{},selectedId:{}/{} "
				+ "filters=tier:{},type:{},area:{},completed:{},pacts:{} search='{}'",
			liveMenuVerified,
			completeCapture,
			preserved,
			liveMenuSettlePolls,
			widgetResolution.source,
			widgetResolution.rawCount,
			widgetResolution.resolvedRows.size(),
			widgetResolution.unresolved.size(),
			total,
			headerTotal,
			widgetResolution.rawCount,
			widgetResolution.resolvedRows.size(),
			entryResolution.rawCount,
			entryResolution.resolvedRows.size(),
			selectedResolution.rawCount,
			selectedResolution.resolvedRows.size(),
			selectedIdResolution.rawCount,
			selectedIdResolution.resolvedRows.size(),
			tier,
			type,
			area,
			completed,
			pacts,
			search == null ? "" : search);
		if (!widgetResolution.unresolved.isEmpty())
		{
			log.info("League live-menu unresolved entry sample={}",
				new ArrayList<>(widgetResolution.unresolved).subList(
					0, Math.min(10, widgetResolution.unresolved.size())));
		}
		pendingLiveEntryIds.clear();
		pendingSelectedTasks.clear();
		pendingSelectedTaskIds.clear();
	}

	private static LiveResolution resolveLiveIds(
		String source,
		Set<Integer> values,
		Map<Integer, LeagueTaskSnapshot> byRow,
		Map<Integer, LeagueTaskSnapshot> byTracking)
	{
		Set<Integer> resolvedRows = new LinkedHashSet<>();
		Set<Integer> unresolved = new LinkedHashSet<>();
		for (int value : values)
		{
			LeagueTaskSnapshot task = byRow.get(value);
			if (task == null)
			{
				task = byTracking.get(value);
			}
			if (task == null)
			{
				unresolved.add(value);
			}
			else
			{
				resolvedRows.add(task.getRowId());
			}
		}
		return new LiveResolution(source, values.size(), resolvedRows, unresolved);
	}

	private LiveResolution resolveTaskRowWidgets(
		Map<Integer, LeagueTaskSnapshot> byRow)
	{
		Set<Integer> resolvedRows = new LinkedHashSet<>();
		Set<Integer> unresolved = new LinkedHashSet<>();
		int rawCount = 0;
		Widget list = client.getWidget(TASK_LIST_COMPONENT);
		Widget[] rows = list == null ? null : list.getDynamicChildren();
		if (rows == null)
		{
			return new LiveResolution(
				"widget-onop", rawCount, resolvedRows, unresolved);
		}

		for (Widget row : rows)
		{
			if (row == null || !hasAction(row, "Expand"))
			{
				continue;
			}
			rawCount++;

			Object[] onOp = row.getOnOpListener();
			if (onOp == null
				|| onOp.length < 4
				|| !(onOp[0] instanceof Number)
				|| ((Number) onOp[0]).intValue() != TASK_ROW_ON_OP_SCRIPT
				|| !(onOp[3] instanceof Number))
			{
				unresolved.add(Integer.MIN_VALUE + rawCount);
				continue;
			}

			int rowId = ((Number) onOp[3]).intValue();
			LeagueTaskSnapshot task = byRow.get(rowId);
			if (task == null
				|| !normalizeTaskName(row.getName()).equals(
					normalizeTaskName(task.getName())))
			{
				unresolved.add(rowId);
				continue;
			}
			resolvedRows.add(rowId);
		}
		return new LiveResolution(
			"widget-onop", rawCount, resolvedRows, unresolved);
	}

	private static boolean hasAction(Widget widget, String expected)
	{
		String[] actions = widget.getActions();
		if (actions == null)
		{
			return false;
		}
		for (String action : actions)
		{
			if (action != null && action.equalsIgnoreCase(expected))
			{
				return true;
			}
		}
		return false;
	}

	private static String normalizeTaskName(String value)
	{
		return value == null
			? ""
			: value.replaceAll("<[^>]*>", " ")
				.replaceAll("\\s+", " ")
				.trim()
				.toLowerCase(Locale.ROOT);
	}

	private String selectedFilter(int componentId)
	{
		Widget root = client.getWidget(componentId);
		Widget value = root == null ? null : root.getChild(FILTER_VALUE_CHILD);
		return value == null || value.getText() == null ? "" : value.getText().trim();
	}

	private int taskHeaderTotal()
	{
		Widget root = client.getWidget(TASK_HEADER_COMPONENT);
		Widget value = root == null ? null : root.getChild(TASK_HEADER_TEXT_CHILD);
		String text = value == null ? null : value.getText();
		if (text == null)
		{
			return -1;
		}

		String clean = text.replaceAll("<[^>]*>", "");
		int slash = clean.lastIndexOf('/');
		if (slash < 0)
		{
			return -1;
		}
		String digits = clean.substring(slash + 1).replaceAll("[^0-9]", "");
		if (digits.isEmpty())
		{
			return -1;
		}
		try
		{
			return Integer.parseInt(digits);
		}
		catch (NumberFormatException ignored)
		{
			return -1;
		}
	}

	private static boolean equalsFilter(String actual, String expected)
	{
		return actual != null && actual.trim().equalsIgnoreCase(expected);
	}

	private CatalogDiscovery discover(List<Integer> rows)
	{
		if (rows == null || rows.isEmpty())
		{
			return CatalogDiscovery.empty();
		}

		Map<Integer, LeagueTaskSnapshot> decodable = new LinkedHashMap<>();
		List<LeagueTaskSnapshot> current = new ArrayList<>();
		for (Integer row : rows)
		{
			if (row == null || decodable.containsKey(row))
			{
				continue;
			}

			String name = asString(field(row, DBTableID.Action.COL_ACTION_NAME));
			int trackingId = asInt(field(row, DBTableID.Action.COL_LEAGUE_TRACKING_ID), -1);
			if (trackingId < 0)
			{
				trackingId = derivedTrackingId(row);
			}
			if (name.isEmpty() || trackingId < 0)
			{
				continue;
			}

			LeagueTaskSnapshot task = new LeagueTaskSnapshot(
				row,
				name,
				asString(field(row, DBTableID.Action.COL_ACTION_DESC)),
				asInt(field(row, DBTableID.Action.COL_ACTION_DIFFICULTY), -1),
				trackingId,
				asInt(field(row, DBTableID.Action.COL_CATEGORY), -1),
				asInt(field(row, DBTableID.Action.COL_TASK_AREA), -1),
				asInt(field(row, DBTableID.Action.COL_EQUIP_ITEM), -1),
				false);
			decodable.put(row, task);
			if (asBoolean(field(row, DBTableID.Action.COL_IN_CURRENT_LEAGUE)))
			{
				current.add(task);
			}
		}
		return new CatalogDiscovery(new ArrayList<>(decodable.values()), current);
	}

	public void refreshCompletion()
	{
		List<LeagueTaskSnapshot> current = tasks.get();
		if (current.isEmpty())
		{
			return;
		}

		int[] words = new int[COMPLETION_VARPS.length];
		for (int index = 0; index < COMPLETION_VARPS.length; index++)
		{
			words[index] = client.getVarpValue(COMPLETION_VARPS[index]);
		}

		int expected = expectedCompleted();
		int countAtZero = countCompleted(current, words, 0);
		int countAtOne = countCompleted(current, words, 1);
		int storedCount = countSetBits(words);
		int chosenOffset = chooseOffset(expected, countAtZero, countAtOne);
		try
		{
			points = client.getVarpValue(VarPlayerID.LEAGUE_6_POINTS);
		}
		catch (RuntimeException ignored)
		{
			points = 0;
		}
		/*
		 * LEAGUE_TOTAL_TASKS_COMPLETED represents the entire persistent task
		 * bitset. It can include tasks no longer selected by the cache's
		 * COL_IN_CURRENT_LEAGUE flag, so comparing it only with active rows
		 * incorrectly rejects an otherwise exact mapping.
		 */
		boolean hydrated = expected > 0 || storedCount > 0 || points > 0;
		boolean verified = catalogSelectionVerified
			&& hydrated
			&& expected >= 0
			&& (storedCount == expected
				|| (chosenOffset == 0 ? countAtZero : countAtOne) == expected);

		List<LeagueTaskSnapshot> refreshed = new ArrayList<>(current.size());
		for (LeagueTaskSnapshot task : current)
		{
			refreshed.add(task.withCompleted(isCompleted(words, task.getTrackingId(), chosenOffset)));
		}
		tasks.set(Collections.unmodifiableList(refreshed));
		trackingOffset = chosenOffset;
		completionMappingVerified = verified;
		storedCompletedCount = storedCount;
		expectedCompletedCount = expected;
	}

	public List<LeagueTaskSnapshot> getTasks()
	{
		return tasks.get();
	}

	public List<LeagueTaskSnapshot> getIncompleteTasks()
	{
		if (!liveMenuVerified)
		{
			return Collections.emptyList();
		}
		Set<Integer> authoritativeRows = liveIncompleteRows.get();
		List<LeagueTaskSnapshot> result = new ArrayList<>();
		for (LeagueTaskSnapshot task : tasks.get())
		{
			if (authoritativeRows.contains(task.getRowId()))
			{
				result.add(task);
			}
		}
		return result;
	}

	public boolean isCatalogLoaded()
	{
		return catalogLoaded;
	}

	public boolean isCatalogSelectionVerified()
	{
		return catalogSelectionVerified;
	}

	public String getCatalogSource()
	{
		return catalogSource;
	}

	public boolean isCompletionMappingVerified()
	{
		return completionMappingVerified;
	}

	public boolean isLiveMenuVerified()
	{
		return liveMenuVerified;
	}

	public int getLiveIncompleteCount()
	{
		return liveIncompleteRows.get().size();
	}

	public int getExpectedCompletedCount()
	{
		return expectedCompletedCount;
	}

	public int getStoredCompletedCount()
	{
		return storedCompletedCount;
	}

	public int getCompletedCount()
	{
		int count = 0;
		for (LeagueTaskSnapshot task : tasks.get())
		{
			if (task.isCompleted())
			{
				count++;
			}
		}
		return count;
	}

	public int getPoints()
	{
		return points;
	}

	public Path getExportPath()
	{
		return EXPORT_PATH;
	}

	public void exportSnapshot()
	{
		List<String> lines = new ArrayList<>();
		lines.add("row_id\ttracking_id\tcompleted\tdifficulty\tcategory\tarea\tequip_item_id\tname\tdescription");
		for (LeagueTaskSnapshot task : tasks.get())
		{
			lines.add(task.getRowId()
				+ "\t" + task.getTrackingId()
				+ "\t" + task.isCompleted()
				+ "\t" + task.getDifficulty()
				+ "\t" + task.getCategory()
				+ "\t" + task.getArea()
				+ "\t" + task.getEquipItemId()
				+ "\t" + clean(task.getName())
				+ "\t" + clean(task.getDescription()));
		}
		try
		{
			Files.createDirectories(EXPORT_PATH.getParent());
			Files.write(
				EXPORT_PATH,
				lines,
				StandardCharsets.UTF_8,
				StandardOpenOption.CREATE,
				StandardOpenOption.TRUNCATE_EXISTING);
		}
		catch (IOException ex)
		{
			log.warn("Unable to export league task snapshot to {}", EXPORT_PATH, ex);
		}
	}

	static boolean completedBit(int[] words, int trackingId, int offset)
	{
		return isCompleted(words, trackingId, offset);
	}

	static int chooseTrackingOffset(int expected, int countAtZero, int countAtOne)
	{
		return chooseOffset(expected, countAtZero, countAtOne);
	}

	static int derivedTrackingId(int row)
	{
		int trackingId = row - LEAGUE_TRACKING_BASE;
		return trackingId >= 0 && trackingId < COMPLETION_VARPS.length * Integer.SIZE
			? trackingId
			: -1;
	}

	static int countSetBits(int[] words)
	{
		int count = 0;
		for (int word : words)
		{
			count += Integer.bitCount(word);
		}
		return count;
	}

	private int expectedCompleted()
	{
		int menuCount = -1;
		try
		{
			menuCount = client.getVarcIntValue(VarClientID.LEAGUE_TASK_MENU_COMPLETED_COUNT);
		}
		catch (RuntimeException ignored)
		{
			// The menu varc is not initialized until the task interface has opened.
		}
		if (menuCount > 0)
		{
			return menuCount;
		}
		try
		{
			return client.getVarbitValue(VarbitID.LEAGUE_TOTAL_TASKS_COMPLETED);
		}
		catch (RuntimeException ignored)
		{
			return menuCount;
		}
	}

	private static int chooseOffset(int expected, int countAtZero, int countAtOne)
	{
		if (expected >= 0)
		{
			if (countAtZero == expected && countAtOne != expected)
			{
				return 0;
			}
			if (countAtOne == expected && countAtZero != expected)
			{
				return 1;
			}
			if (Math.abs(countAtOne - expected) < Math.abs(countAtZero - expected))
			{
				return 1;
			}
		}
		return 0;
	}

	private static int countCompleted(List<LeagueTaskSnapshot> taskList, int[] words, int offset)
	{
		int count = 0;
		for (LeagueTaskSnapshot task : taskList)
		{
			if (isCompleted(words, task.getTrackingId(), offset))
			{
				count++;
			}
		}
		return count;
	}

	private static boolean isCompleted(int[] words, int trackingId, int offset)
	{
		int bitIndex = trackingId - offset;
		if (bitIndex < 0)
		{
			return false;
		}
		int wordIndex = bitIndex >>> 5;
		if (wordIndex >= words.length)
		{
			return false;
		}
		return ((words[wordIndex] >>> (bitIndex & 31)) & 1) != 0;
	}

	private Object field(int row, int column)
	{
		Object[] values = NearRealityDbTableReader.getField(client, row, column, 0);
		return values == null || values.length == 0 ? null : values[0];
	}

	private static boolean asBoolean(Object value)
	{
		return Boolean.TRUE.equals(value)
			|| value instanceof Number && ((Number) value).intValue() != 0;
	}

	private static int asInt(Object value, int fallback)
	{
		return value instanceof Number ? ((Number) value).intValue() : fallback;
	}

	private static String asString(Object value)
	{
		return value instanceof String ? ((String) value).trim() : "";
	}

	private static String clean(String value)
	{
		return value == null ? "" : value
			.replace('\t', ' ')
			.replace('\r', ' ')
			.replace('\n', ' ')
			.replaceAll("\\s+", " ")
			.trim();
	}

	private static List<Integer> knownLeagueTaskRows()
	{
		List<Integer> rows = new ArrayList<>();
		for (Field field : DBTableID.Action.Row.class.getFields())
		{
			if (!field.getName().startsWith("LEAGUE_TASK_")
				|| field.getType() != int.class
				|| !Modifier.isStatic(field.getModifiers()))
			{
				continue;
			}
			try
			{
				rows.add(field.getInt(null));
			}
			catch (IllegalAccessException ex)
			{
				log.debug("Unable to read gameval league task row {}", field.getName(), ex);
			}
		}
		rows.sort(Integer::compareTo);
		return Collections.unmodifiableList(rows);
	}

	private static final class CatalogDiscovery
	{
		private final List<LeagueTaskSnapshot> decodable;
		private final List<LeagueTaskSnapshot> current;

		private CatalogDiscovery(
			List<LeagueTaskSnapshot> decodable,
			List<LeagueTaskSnapshot> current)
		{
			this.decodable = decodable;
			this.current = current;
		}

		private static CatalogDiscovery empty()
		{
			return new CatalogDiscovery(Collections.emptyList(), Collections.emptyList());
		}
	}

	private static final class LiveResolution
	{
		private final String source;
		private final int rawCount;
		private final Set<Integer> resolvedRows;
		private final Set<Integer> unresolved;

		private LiveResolution(
			String source,
			int rawCount,
			Set<Integer> resolvedRows,
			Set<Integer> unresolved)
		{
			this.source = source;
			this.rawCount = rawCount;
			this.resolvedRows = resolvedRows;
			this.unresolved = unresolved;
		}
	}
}
