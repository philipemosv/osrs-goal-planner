package com.osrsgoalplanner.domain;

import lombok.Value;

@Value
public class GoalProgress
{
	Goal goal;
	long current;
	long target;
	/**
	 * 0..1, used for progress bars. For skills this is XP based, so it moves between levels.
	 */
	double fraction;
	boolean complete;
}
