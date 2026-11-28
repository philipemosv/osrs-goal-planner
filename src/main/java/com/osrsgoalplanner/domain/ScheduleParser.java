package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses the text format used in the config panel for one day of the schedule:
 * {@code TYPE|Atividade|minutos;TYPE|Atividade|minutos}. Invalid entries are skipped.
 */
public final class ScheduleParser
{
	private ScheduleParser()
	{
	}

	public static List<PlannedSession> parseDay(String text)
	{
		List<PlannedSession> out = new ArrayList<>();
		if (text == null)
		{
			return out;
		}
		for (String entry : text.split(";"))
		{
			String[] parts = entry.split("\\|", -1);
			SessionType type = SessionType.parse(parts[0]);
			if (type == null)
			{
				continue;
			}
			String activity = parts.length > 1 ? parts[1].trim() : "";
			int minutes = 0;
			if (parts.length > 2)
			{
				try
				{
					minutes = Math.max(0, Integer.parseInt(parts[2].trim()));
				}
				catch (NumberFormatException ignored)
				{
					// keep 0 = no target
				}
			}
			out.add(new PlannedSession(type, activity, minutes));
		}
		return out;
	}

	public static String format(List<PlannedSession> sessions)
	{
		StringBuilder sb = new StringBuilder();
		for (PlannedSession s : sessions)
		{
			if (sb.length() > 0)
			{
				sb.append(';');
			}
			sb.append(s.getType().name()).append('|').append(s.getActivity()).append('|').append(s.getTargetMinutes());
		}
		return sb.toString();
	}
}
