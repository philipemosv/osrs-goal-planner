package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;

public final class GoalSeeds
{
	private GoalSeeds()
	{
	}

	/**
	 * @param infernalCapeIds comma separated item ids for the Infernal cape goal (the game layer passes gameval ids)
	 */
	public static List<Goal> defaults(List<String> skillNames, String infernalCapeIds)
	{
		List<Goal> goals = new ArrayList<>();
		for (String skill : skillNames)
		{
			String key = skill.toUpperCase();
			goals.add(new Goal("99-" + key.toLowerCase(), GoalType.SKILL_LEVEL, "99 " + titleCase(key), key, 99));
		}
		goals.add(new Goal("colosseum-wave-12", GoalType.WAVE_REACHED, "Fortis Colosseum: wave 12", ActivityNames.COLOSSEUM, 12));
		goals.add(new Goal("inferno-wave-69", GoalType.WAVE_REACHED, "Inferno: wave 69 (Zuk)", ActivityNames.INFERNO, 69));
		goals.add(new Goal("infernal-cape", GoalType.OWN_ITEM, "Possuir Infernal cape", infernalCapeIds, 1));
		return goals;
	}

	public static String titleCase(String s)
	{
		StringBuilder sb = new StringBuilder();
		for (String word : s.toLowerCase().split("[ _]+"))
		{
			if (word.isEmpty())
			{
				continue;
			}
			if (sb.length() > 0)
			{
				sb.append(' ');
			}
			sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return sb.toString();
	}
}
