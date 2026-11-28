package com.osrsgoalplanner.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SessionRecord
{
	public enum Outcome
	{
		COMPLETED,
		SKIPPED
	}

	/**
	 * ISO date (yyyy-MM-dd). Stored as text so persistence needs no java.time adapters.
	 */
	private String date;
	private int index;
	private SessionType type;
	private String activity;
	private Outcome outcome;
	private boolean usedToken;
	private int minutes;
	private int points;
}
