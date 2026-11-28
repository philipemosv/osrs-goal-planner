package com.osrsgoalplanner.domain;

import java.util.Map;
import java.util.function.IntToLongFunction;

public final class GpValuation
{
	private GpValuation()
	{
	}

	/**
	 * Total value of the given containers. Items in {@code fixedPrices} (coins, platinum tokens) use that value;
	 * everything else uses {@code priceOf} (e.g. RuneLite's ItemManager GE price).
	 */
	@SafeVarargs
	public static long total(Map<Integer, Long> fixedPrices, IntToLongFunction priceOf, Map<Integer, Long>... containers)
	{
		long total = 0;
		for (Map<Integer, Long> c : containers)
		{
			for (Map.Entry<Integer, Long> e : c.entrySet())
			{
				int id = e.getKey();
				Long fixed = fixedPrices.get(id);
				long price = fixed != null ? fixed : priceOf.applyAsLong(id);
				total += price * e.getValue();
			}
		}
		return total;
	}

	/**
	 * Picks the skill with the largest XP gain between two snapshots, or null if nothing changed.
	 */
	public static String topXpGain(Map<String, Long> before, Map<String, Long> after)
	{
		String best = null;
		long bestGain = 0;
		for (Map.Entry<String, Long> e : after.entrySet())
		{
			long gain = e.getValue() - before.getOrDefault(e.getKey(), e.getValue());
			if (gain > bestGain)
			{
				bestGain = gain;
				best = e.getKey();
			}
		}
		return best;
	}
}
