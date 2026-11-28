package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Computes achievements not yet unlocked from the current game snapshot and streak.
 */
public final class AchievementEngine
{
	private AchievementEngine()
	{
	}

	public static List<Achievement> evaluate(GameSnapshot s, int streak, Set<String> unlocked)
	{
		List<Achievement> out = new ArrayList<>();

		// First kill: only when the kill count message says exactly 1, so old KCs don't count as "first".
		for (Map.Entry<String, Integer> e : s.getKillCounts().entrySet())
		{
			if (e.getValue() == 1)
			{
				add(out, unlocked, "first-kill:" + e.getKey(), "Primeiro kill: " + GoalSeeds.titleCase(e.getKey()));
			}
		}

		if (s.bestWave(ActivityNames.COLOSSEUM) >= 12)
		{
			add(out, unlocked, "colosseum-wave-12", "Fortis Colosseum: wave 12");
		}
		if (s.bestWave(ActivityNames.INFERNO) >= 69)
		{
			add(out, unlocked, "inferno-wave-69", "Inferno: wave 69");
		}

		for (Map.Entry<String, Integer> e : s.getSkillLevels().entrySet())
		{
			if (e.getValue() >= 99)
			{
				add(out, unlocked, "99:" + e.getKey(), "99 " + GoalSeeds.titleCase(e.getKey()));
			}
		}

		if (streak >= 7)
		{
			add(out, unlocked, "streak-7", "Streak de 7 dias");
		}
		if (streak >= 30)
		{
			add(out, unlocked, "streak-30", "Streak de 30 dias");
		}
		return out;
	}

	/**
	 * Display title for a stored achievement id.
	 */
	public static String titleFor(String id)
	{
		if (id.startsWith("first-kill:"))
		{
			return "Primeiro kill: " + GoalSeeds.titleCase(id.substring("first-kill:".length()));
		}
		if (id.startsWith("99:"))
		{
			return "99 " + GoalSeeds.titleCase(id.substring(3));
		}
		switch (id)
		{
			case "colosseum-wave-12":
				return "Fortis Colosseum: wave 12";
			case "inferno-wave-69":
				return "Inferno: wave 69";
			case "streak-7":
				return "Streak de 7 dias";
			case "streak-30":
				return "Streak de 30 dias";
			default:
				return id;
		}
	}

	private static void add(List<Achievement> out, Set<String> unlocked, String id, String title)
	{
		if (!unlocked.contains(id))
		{
			out.add(new Achievement(id, title));
		}
	}
}
