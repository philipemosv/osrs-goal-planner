package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;
import lombok.Value;

/**
 * A reward the player defines in the config, unlocked once total points reach its cost.
 * Config format: {@code Nome:custo;Nome:custo}.
 */
@Value
public class CustomReward
{
	String name;
	int cost;

	public boolean isUnlocked(int points)
	{
		return points >= cost;
	}

	public static List<CustomReward> parse(String text)
	{
		List<CustomReward> out = new ArrayList<>();
		if (text == null)
		{
			return out;
		}
		for (String entry : text.split(";"))
		{
			int colon = entry.lastIndexOf(':');
			if (colon <= 0)
			{
				continue;
			}
			String name = entry.substring(0, colon).trim();
			try
			{
				int cost = Integer.parseInt(entry.substring(colon + 1).trim());
				if (!name.isEmpty() && cost >= 0)
				{
					out.add(new CustomReward(name, cost));
				}
			}
			catch (NumberFormatException ignored)
			{
				// skip invalid entry
			}
		}
		return out;
	}
}
