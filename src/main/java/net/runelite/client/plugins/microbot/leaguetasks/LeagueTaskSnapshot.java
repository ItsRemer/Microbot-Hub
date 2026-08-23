package net.runelite.client.plugins.microbot.leaguetasks;

public final class LeagueTaskSnapshot
{
	private final int rowId;
	private final String name;
	private final String description;
	private final int difficulty;
	private final int trackingId;
	private final int category;
	private final int area;
	private final int equipItemId;
	private final boolean completed;

	LeagueTaskSnapshot(
		int rowId,
		String name,
		String description,
		int difficulty,
		int trackingId,
		int category,
		int area,
		int equipItemId,
		boolean completed)
	{
		this.rowId = rowId;
		this.name = name;
		this.description = description;
		this.difficulty = difficulty;
		this.trackingId = trackingId;
		this.category = category;
		this.area = area;
		this.equipItemId = equipItemId;
		this.completed = completed;
	}

	public int getRowId()
	{
		return rowId;
	}

	public String getName()
	{
		return name;
	}

	public String getDescription()
	{
		return description;
	}

	public int getDifficulty()
	{
		return difficulty;
	}

	public int getTrackingId()
	{
		return trackingId;
	}

	public int getCategory()
	{
		return category;
	}

	public int getArea()
	{
		return area;
	}

	public int getEquipItemId()
	{
		return equipItemId;
	}

	public boolean isCompleted()
	{
		return completed;
	}

	LeagueTaskSnapshot withCompleted(boolean value)
	{
		return new LeagueTaskSnapshot(
			rowId,
			name,
			description,
			difficulty,
			trackingId,
			category,
			area,
			equipItemId,
			value);
	}
}
