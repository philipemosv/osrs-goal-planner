package com.osrsgoalplanner.ui;

import com.osrsgoalplanner.domain.GoalProgress;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * Immutable snapshot of everything the side panel shows. Built on the client thread, rendered on the EDT.
 */
@Value
@Builder
public class PanelModel
{
	public enum Status
	{
		PENDING("Pendente"),
		ACTIVE("Em andamento"),
		COMPLETED("Concluída"),
		SKIPPED("Pulada"),
		SKIPPED_TOKEN("Pulada (vale)");

		public final String label;

		Status(String label)
		{
			this.label = label;
		}
	}

	@Value
	public static class SessionView
	{
		int index;
		String title;
		String detail;
		Status status;
		boolean rest;
		/**
		 * Start shifted forward by finished pauses, so that now minus this is the played time.
		 */
		long startedAtMillis;
		int targetMinutes;
		/**
		 * e.g. "Tentativas de Colosseum: 2/3", or null.
		 */
		String counters;
		boolean undoable;
		boolean paused;
		/**
		 * Elapsed time of the active session when the model was built; what a paused session shows.
		 */
		long elapsedSeconds;
	}

	@Value
	public static class DayView
	{
		String day;
		String text;
		boolean today;
	}

	@Value
	public static class RewardView
	{
		String name;
		int cost;
		boolean unlocked;
		boolean claimed;
	}

	boolean hasProfile;
	String todayLabel;
	int points;
	int streak;
	int skipTokens;
	int maxSkipTokens;
	@Builder.Default
	List<SessionView> sessions = new ArrayList<>();
	@Builder.Default
	List<String> warnings = new ArrayList<>();
	@Builder.Default
	List<DayView> week = new ArrayList<>();
	@Builder.Default
	List<GoalProgress> goals = new ArrayList<>();
	@Builder.Default
	List<String> achievements = new ArrayList<>();
	@Builder.Default
	List<RewardView> rewards = new ArrayList<>();
	int questsCompleted;
	int questsTotal;
	long gpTotal;
	boolean bankSeen;
}
