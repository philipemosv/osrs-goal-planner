package com.osrsgoalplanner.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlannedSession
{
	private SessionType type;
	private String activity;
	private int targetMinutes;

	public PlannedSession copy()
	{
		return new PlannedSession(type, activity, targetMinutes);
	}

	public String describe()
	{
		String base = type.getLabel() + (activity == null || activity.isEmpty() ? "" : ": " + activity);
		return targetMinutes > 0 ? base + " (" + targetMinutes + " min)" : base;
	}
}
