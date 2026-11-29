package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Data;

/**
 * Everything the planner persists per RuneScape profile. Plain data, serialized as JSON.
 */
@Data
public class PlannerState
{
	public static final int MAX_SKIP_TOKENS = 3;

	private int points;
	private int streak;
	/**
	 * ISO date of the last day that counted for the streak.
	 */
	private String lastKeptDate;
	private int skipTokens;
	/**
	 * ISO dates of the Mondays of weeks that already granted a skip token.
	 */
	private Set<String> awardedWeeks = new LinkedHashSet<>();
	private List<SessionRecord> history = new ArrayList<>();
	/**
	 * ISO date -> sessions that replace the weekly schedule for that date (skip reorganization / swaps).
	 */
	private Map<String, List<PlannedSession>> overrides = new HashMap<>();
	private ActiveSession active;
	/**
	 * Set by the latest skip; cleared by any later action that would make reverting it unsafe.
	 */
	private SkipUndo skipUndo;

	private Set<String> achievements = new LinkedHashSet<>();
	private boolean achievementsBaselined;
	private Set<String> claimedRewards = new LinkedHashSet<>();

	private List<Goal> goals = new ArrayList<>();
	private boolean goalsSeeded;

	/**
	 * Last ISO date for which the "playing on a rest day" hint was shown.
	 */
	private String restWarnedDate;

	/**
	 * Gson leaves fields null when an older JSON lacks them; call after loading.
	 */
	public PlannerState repair()
	{
		if (awardedWeeks == null)
		{
			awardedWeeks = new LinkedHashSet<>();
		}
		if (history == null)
		{
			history = new ArrayList<>();
		}
		if (overrides == null)
		{
			overrides = new HashMap<>();
		}
		if (achievements == null)
		{
			achievements = new LinkedHashSet<>();
		}
		if (claimedRewards == null)
		{
			claimedRewards = new LinkedHashSet<>();
		}
		if (goals == null)
		{
			goals = new ArrayList<>();
		}
		if (active != null && active.getXpAtStart() == null)
		{
			active.setXpAtStart(new HashMap<>());
		}
		return this;
	}
}
