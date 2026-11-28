package com.osrsgoalplanner.domain;

import java.time.DayOfWeek;

public final class DayNames
{
	private static final String[] FULL = {"Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"};
	private static final String[] SHORT = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};

	private DayNames()
	{
	}

	public static String full(DayOfWeek d)
	{
		return FULL[d.getValue() - 1];
	}

	public static String shortName(DayOfWeek d)
	{
		return SHORT[d.getValue() - 1];
	}
}
