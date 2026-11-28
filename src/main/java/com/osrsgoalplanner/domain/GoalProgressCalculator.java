package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;

public final class GoalProgressCalculator
{
	private GoalProgressCalculator()
	{
	}

	public static GoalProgress progress(Goal goal, GameSnapshot s)
	{
		long target = Math.max(1, goal.getTarget());
		switch (goal.getType())
		{
			case SKILL_LEVEL:
			{
				String skill = goal.getKey() == null ? "" : goal.getKey().trim().toUpperCase();
				int level = s.getSkillLevels().getOrDefault(skill, 1);
				long xp = s.getSkillXp().getOrDefault(skill, Experience.xpForLevel(level));
				long targetXp = Experience.xpForLevel((int) target);
				double fraction = targetXp <= 0 ? 1.0 : Math.min(1.0, (double) xp / targetXp);
				boolean complete = level >= target;
				return new GoalProgress(goal, level, target, complete ? 1.0 : fraction, complete);
			}
			case OWN_ITEM:
			{
				long owned = 0;
				for (int id : parseItemIds(goal.getKey()))
				{
					owned += s.ownedQuantity(id);
				}
				return ratio(goal, owned, target);
			}
			case KILL_COUNT:
				return ratio(goal, s.killCount(goal.getKey()), target);
			case WAVE_REACHED:
				return ratio(goal, s.bestWave(goal.getKey()), target);
			case GP_TOTAL:
				return ratio(goal, s.getGpTotal(), target);
			default:
				return ratio(goal, 0, target);
		}
	}

	private static GoalProgress ratio(Goal goal, long current, long target)
	{
		boolean complete = current >= target;
		return new GoalProgress(goal, current, target, Math.min(1.0, (double) Math.max(0, current) / target), complete);
	}

	public static List<Integer> parseItemIds(String key)
	{
		List<Integer> ids = new ArrayList<>();
		if (key == null)
		{
			return ids;
		}
		for (String part : key.split(","))
		{
			try
			{
				ids.add(Integer.parseInt(part.trim()));
			}
			catch (NumberFormatException ignored)
			{
				// skip invalid id
			}
		}
		return ids;
	}
}
