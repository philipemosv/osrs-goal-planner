package com.osrsgoalplanner.domain;

/**
 * OSRS experience table, computed with the standard formula (no game dependency).
 */
public final class Experience
{
	public static final int MAX_LEVEL = 99;
	private static final long[] XP_FOR_LEVEL = new long[127];

	static
	{
		double points = 0;
		for (int lvl = 1; lvl < XP_FOR_LEVEL.length; lvl++)
		{
			XP_FOR_LEVEL[lvl] = (long) Math.floor(points / 4);
			points += Math.floor(lvl + 300.0 * Math.pow(2.0, lvl / 7.0));
		}
	}

	private Experience()
	{
	}

	public static long xpForLevel(int level)
	{
		int l = Math.max(1, Math.min(level, XP_FOR_LEVEL.length - 1));
		return XP_FOR_LEVEL[l];
	}

	public static int levelForXp(long xp)
	{
		int level = 1;
		while (level < MAX_LEVEL && XP_FOR_LEVEL[level + 1] <= xp)
		{
			level++;
		}
		return level;
	}
}
