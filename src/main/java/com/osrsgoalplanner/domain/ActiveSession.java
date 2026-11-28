package com.osrsgoalplanner.domain;

import java.util.HashMap;
import java.util.Map;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The session currently being timed, with per-session counters used by anti-burnout rules.
 */
@Data
@NoArgsConstructor
public class ActiveSession
{
	private String date;
	private int index;
	private SessionType type;
	private String activity;
	private int targetMinutes;
	private long startedAtMillis;
	private boolean overtimeNotified;
	private boolean attemptLimitNotified;

	private int colosseumAttempts;
	private int colosseumDeaths;
	private boolean colosseumRunActive;

	/**
	 * XP per skill when the session started; used to find which skill an AFK session trained.
	 */
	private Map<String, Long> xpAtStart = new HashMap<>();

	public long elapsedMinutes(long nowMillis)
	{
		return Math.max(0, (nowMillis - startedAtMillis) / 60_000L);
	}

	public long elapsedSeconds(long nowMillis)
	{
		return Math.max(0, (nowMillis - startedAtMillis) / 1000L);
	}

	public boolean isOvertime(long nowMillis)
	{
		return targetMinutes > 0 && elapsedSeconds(nowMillis) > targetMinutes * 60L;
	}

	/**
	 * A Colosseum run started (wave 1). Counts one attempt.
	 */
	public void onColosseumRunStart()
	{
		colosseumAttempts++;
		colosseumRunActive = true;
	}

	/**
	 * Death inside the Colosseum. If we never saw the run start (e.g. plugin enabled mid-run) the death still
	 * counts as an attempt.
	 */
	public void onColosseumDeath()
	{
		colosseumDeaths++;
		if (!colosseumRunActive)
		{
			colosseumAttempts++;
		}
		colosseumRunActive = false;
	}

	public void onColosseumRunEnd()
	{
		colosseumRunActive = false;
	}
}
