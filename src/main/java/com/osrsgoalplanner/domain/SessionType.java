package com.osrsgoalplanner.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Kind of play session planned for a day.
 * <p>
 * {@code priority} is used when skipping reorganizes the week: a skipped session may only displace a
 * later session with lower priority. REST never gets displaced and never displaces anything.
 */
@Getter
@RequiredArgsConstructor
public enum SessionType
{
	LEARNING_PVM("Aprender PvM", 15, 5),
	MONEY_PVM("PvM lucrativo", 10, 4),
	MINIGAME("Minigame", 10, 3),
	AFK_SKILL("Skill AFK", 8, 2),
	SPEND_GP("Gastar GP", 5, 1),
	REST("Descanso", 10, 0);

	private final String label;
	private final int points;
	private final int priority;

	public static SessionType parse(String s)
	{
		if (s == null)
		{
			return null;
		}
		try
		{
			return valueOf(s.trim().toUpperCase());
		}
		catch (IllegalArgumentException e)
		{
			return null;
		}
	}
}
