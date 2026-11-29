package com.osrsgoalplanner.domain;

import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * What the latest skip changed, so it can be reverted. Points and tokens are deltas because other things
 * (achievements) may change them afterwards.
 */
@Data
@NoArgsConstructor
public class SkipUndo
{
	private String date;
	private int index;
	private int streak;
	private String lastKeptDate;
	private int pointsDelta;
	private int tokensDelta;
	private boolean weekAwarded;
	/**
	 * Day changed by the reorganization, or null. A null {@code movedOverride} means it had no override before.
	 */
	private String movedDate;
	private List<PlannedSession> movedOverride;
}
