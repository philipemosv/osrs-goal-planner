package com.osrsgoalplanner.domain;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import lombok.Data;

/**
 * Pure view of the game data the planner cares about. Filled by the game integration layer;
 * the bank, kill counts and waves are persisted because they cannot be read at any time.
 */
@Data
public class GameSnapshot
{
	private Map<String, Integer> skillLevels = new HashMap<>();
	private Map<String, Long> skillXp = new HashMap<>();
	private Map<Integer, Long> bank = new HashMap<>();
	private Map<Integer, Long> inventory = new HashMap<>();
	private Map<Integer, Long> equipment = new HashMap<>();
	/**
	 * Lower-cased boss name -> kill count.
	 */
	private Map<String, Integer> killCounts = new HashMap<>();
	/**
	 * Lower-cased activity name -> best wave reached.
	 */
	private Map<String, Integer> bestWaves = new HashMap<>();
	private long gpTotal;
	private boolean bankSeen;
	private int questsCompleted;
	private int questsTotal;

	public static String normalize(String name)
	{
		return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
	}

	public long ownedQuantity(int itemId)
	{
		return bank.getOrDefault(itemId, 0L) + inventory.getOrDefault(itemId, 0L) + equipment.getOrDefault(itemId, 0L);
	}

	public int killCount(String boss)
	{
		return killCounts.getOrDefault(normalize(boss), 0);
	}

	public int bestWave(String activity)
	{
		return bestWaves.getOrDefault(normalize(activity), 0);
	}

	/**
	 * @return true if this is a new record
	 */
	public boolean recordKillCount(String boss, int count)
	{
		Integer old = killCounts.put(normalize(boss), count);
		return old == null || old != count;
	}

	/**
	 * @return true if this is a new best wave
	 */
	public boolean recordWave(String activity, int wave)
	{
		String key = normalize(activity);
		if (wave > bestWaves.getOrDefault(key, 0))
		{
			bestWaves.put(key, wave);
			return true;
		}
		return false;
	}
}
