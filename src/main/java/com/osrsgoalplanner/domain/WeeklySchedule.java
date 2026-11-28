package com.osrsgoalplanner.domain;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class WeeklySchedule
{
	public static final String SEED_MONDAY = "AFK_SKILL|Skill AFK à escolha|120";
	public static final String SEED_TUESDAY = "MONEY_PVM|Duke Sucellus|90";
	public static final String SEED_WEDNESDAY = "MINIGAME|Guardians of the Rift|90";
	public static final String SEED_THURSDAY = "LEARNING_PVM|Fortis Colosseum|90";
	public static final String SEED_FRIDAY = "REST|Descanso|0";
	public static final String SEED_SATURDAY = "MONEY_PVM|Maggot King / Duke Sucellus|60;LEARNING_PVM|Fortis Colosseum|60";
	public static final String SEED_SUNDAY = "SPEND_GP|Gastar GP em upgrades|45";

	private final Map<DayOfWeek, List<PlannedSession>> days = new EnumMap<>(DayOfWeek.class);

	public WeeklySchedule set(DayOfWeek day, List<PlannedSession> sessions)
	{
		days.put(day, new ArrayList<>(sessions));
		return this;
	}

	/**
	 * Sessions for a weekday. An empty day is treated as REST so every day has something to resolve.
	 */
	public List<PlannedSession> sessionsFor(DayOfWeek day)
	{
		List<PlannedSession> list = days.get(day);
		if (list == null || list.isEmpty())
		{
			return Collections.singletonList(new PlannedSession(SessionType.REST, "Descanso", 0));
		}
		List<PlannedSession> copy = new ArrayList<>();
		for (PlannedSession s : list)
		{
			copy.add(s.copy());
		}
		return copy;
	}

	public static WeeklySchedule fromText(String mon, String tue, String wed, String thu, String fri, String sat, String sun)
	{
		return new WeeklySchedule()
			.set(DayOfWeek.MONDAY, ScheduleParser.parseDay(mon))
			.set(DayOfWeek.TUESDAY, ScheduleParser.parseDay(tue))
			.set(DayOfWeek.WEDNESDAY, ScheduleParser.parseDay(wed))
			.set(DayOfWeek.THURSDAY, ScheduleParser.parseDay(thu))
			.set(DayOfWeek.FRIDAY, ScheduleParser.parseDay(fri))
			.set(DayOfWeek.SATURDAY, ScheduleParser.parseDay(sat))
			.set(DayOfWeek.SUNDAY, ScheduleParser.parseDay(sun));
	}

	public static WeeklySchedule seed()
	{
		return fromText(SEED_MONDAY, SEED_TUESDAY, SEED_WEDNESDAY, SEED_THURSDAY, SEED_FRIDAY, SEED_SATURDAY, SEED_SUNDAY);
	}
}
