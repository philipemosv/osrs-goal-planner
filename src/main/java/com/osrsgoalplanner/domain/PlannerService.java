package com.osrsgoalplanner.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Pure planner rules: today's agenda, complete / skip / swap, points, streak, skip tokens and achievements.
 * <p>
 * All methods take the current date/time as arguments so they are deterministic in tests. Methods are
 * synchronized because the panel (Swing thread) and game events (client thread) both call in.
 */
public class PlannerService
{
	public static final int STREAK_BONUS_EVERY = 7;
	public static final int STREAK_BONUS_POINTS = 20;
	public static final int ACHIEVEMENT_POINTS = 25;
	private static final int MAX_HISTORY = 300;

	private final PlannerState state;
	private WeeklySchedule schedule;

	public PlannerService(PlannerState state, WeeklySchedule schedule)
	{
		this.state = state.repair();
		this.schedule = schedule;
	}

	public synchronized PlannerState getState()
	{
		return state;
	}

	public synchronized void setSchedule(WeeklySchedule schedule)
	{
		this.schedule = schedule;
	}

	// ---------------------------------------------------------------- agenda

	public synchronized List<PlannedSession> sessionsFor(LocalDate date)
	{
		List<PlannedSession> override = state.getOverrides().get(date.toString());
		if (override != null)
		{
			List<PlannedSession> copy = new ArrayList<>();
			for (PlannedSession s : override)
			{
				copy.add(s.copy());
			}
			return copy;
		}
		return schedule.sessionsFor(date.getDayOfWeek());
	}

	public synchronized SessionRecord recordFor(LocalDate date, int index)
	{
		String iso = date.toString();
		for (int i = state.getHistory().size() - 1; i >= 0; i--)
		{
			SessionRecord r = state.getHistory().get(i);
			if (iso.equals(r.getDate()) && r.getIndex() == index)
			{
				return r;
			}
		}
		return null;
	}

	public synchronized boolean isResolved(LocalDate date, int index)
	{
		return recordFor(date, index) != null;
	}

	public synchronized boolean isRestDay(LocalDate date)
	{
		for (PlannedSession s : sessionsFor(date))
		{
			if (s.getType() != SessionType.REST)
			{
				return false;
			}
		}
		return true;
	}

	public synchronized ActiveSession getActive()
	{
		return state.getActive();
	}

	// ---------------------------------------------------------------- actions

	public synchronized ActionResult start(LocalDate date, int index, long nowMillis, Map<String, Long> xpNow)
	{
		PlannedSession s = sessionAt(date, index);
		if (s == null)
		{
			return ActionResult.fail("Sessão inexistente.");
		}
		if (isResolved(date, index))
		{
			return ActionResult.fail("Essa sessão já foi resolvida hoje.");
		}
		ActiveSession a = new ActiveSession();
		a.setDate(date.toString());
		a.setIndex(index);
		a.setType(s.getType());
		a.setActivity(s.getActivity());
		a.setTargetMinutes(s.getTargetMinutes());
		a.setStartedAtMillis(nowMillis);
		a.setXpAtStart(xpNow == null ? new HashMap<>() : new HashMap<>(xpNow));
		state.setActive(a);
		return new ActionResult().message("Sessão iniciada: " + s.describe());
	}

	/**
	 * @param activityOverride what was actually done (e.g. the skill an AFK session trained); null keeps the plan
	 */
	public synchronized ActionResult complete(LocalDate date, int index, long nowMillis, String activityOverride)
	{
		PlannedSession s = sessionAt(date, index);
		if (s == null)
		{
			return ActionResult.fail("Sessão inexistente.");
		}
		if (isResolved(date, index))
		{
			return ActionResult.fail("Essa sessão já foi resolvida.");
		}

		ActiveSession a = state.getActive();
		boolean wasActive = a != null && date.toString().equals(a.getDate()) && a.getIndex() == index;
		int minutes = wasActive ? (int) a.elapsedMinutes(nowMillis) : s.getTargetMinutes();
		if (wasActive)
		{
			state.setActive(null);
		}

		String activity = activityOverride != null && !activityOverride.isEmpty() ? activityOverride : s.getActivity();
		int points = s.getType().getPoints();
		ActionResult result = new ActionResult().points(points)
			.message("Concluído: " + s.getType().getLabel() + " (+" + points + " pts)");

		addRecord(new SessionRecord(date.toString(), index, s.getType(), activity, SessionRecord.Outcome.COMPLETED,
			false, minutes, points));
		state.setPoints(state.getPoints() + points);

		keepDay(date, result);
		checkWeekCompleted(date, result);
		return result;
	}

	/**
	 * Skips a session. With a token the streak is preserved; without one it breaks. Skipping a non-REST session
	 * reorganizes the rest of the week (see {@link #reorganizeAfterSkip}). Skipping REST is neutral.
	 */
	public synchronized ActionResult skip(LocalDate date, int index, boolean useToken)
	{
		PlannedSession s = sessionAt(date, index);
		if (s == null)
		{
			return ActionResult.fail("Sessão inexistente.");
		}
		if (isResolved(date, index))
		{
			return ActionResult.fail("Essa sessão já foi resolvida.");
		}
		ActiveSession a = state.getActive();
		if (a != null && date.toString().equals(a.getDate()) && a.getIndex() == index)
		{
			state.setActive(null);
		}

		ActionResult result = new ActionResult();
		if (s.getType() == SessionType.REST)
		{
			addRecord(new SessionRecord(date.toString(), index, s.getType(), s.getActivity(),
				SessionRecord.Outcome.SKIPPED, false, 0, 0));
			result.message("Descanso pulado. Sem problema, só não esqueça de descansar outro dia.");
			checkWeekCompleted(date, result);
			return result;
		}

		boolean token = useToken && state.getSkipTokens() > 0;
		addRecord(new SessionRecord(date.toString(), index, s.getType(), s.getActivity(),
			SessionRecord.Outcome.SKIPPED, token, 0, 0));
		if (token)
		{
			state.setSkipTokens(state.getSkipTokens() - 1);
			result.message("Vale de pulo usado: streak preservado (" + state.getSkipTokens() + " restantes).");
			keepDay(date, result);
		}
		else
		{
			state.setStreak(0);
			state.setLastKeptDate(date.toString());
			result.message("Sessão pulada sem vale: streak zerado. Amanhã recomeça!");
		}
		reorganizeAfterSkip(date, s, result);
		checkWeekCompleted(date, result);
		return result;
	}

	/**
	 * Options for swapping a session: unresolved sessions on later days of the same week (Mon-Sun).
	 */
	public synchronized List<SwapOption> swapOptions(LocalDate date, int index)
	{
		List<SwapOption> out = new ArrayList<>();
		LocalDate end = date.with(DayOfWeek.SUNDAY);
		for (LocalDate d = date.plusDays(1); !d.isAfter(end); d = d.plusDays(1))
		{
			List<PlannedSession> list = sessionsFor(d);
			for (int i = 0; i < list.size(); i++)
			{
				if (!isResolved(d, i))
				{
					out.add(new SwapOption(d, i, list.get(i)));
				}
			}
		}
		return out;
	}

	public synchronized ActionResult swap(LocalDate date, int index, LocalDate otherDate, int otherIndex)
	{
		if (date.equals(otherDate))
		{
			return ActionResult.fail("Escolha uma sessão de outro dia.");
		}
		if (!date.with(DayOfWeek.MONDAY).equals(otherDate.with(DayOfWeek.MONDAY)))
		{
			return ActionResult.fail("Só é possível trocar dentro da mesma semana.");
		}
		if (isResolved(date, index) || isResolved(otherDate, otherIndex))
		{
			return ActionResult.fail("Não dá para trocar sessões já resolvidas.");
		}
		List<PlannedSession> a = sessionsFor(date);
		List<PlannedSession> b = sessionsFor(otherDate);
		if (index < 0 || index >= a.size() || otherIndex < 0 || otherIndex >= b.size())
		{
			return ActionResult.fail("Sessão inexistente.");
		}
		PlannedSession tmp = a.get(index);
		a.set(index, b.get(otherIndex));
		b.set(otherIndex, tmp);
		state.getOverrides().put(date.toString(), a);
		state.getOverrides().put(otherDate.toString(), b);

		ActiveSession active = state.getActive();
		if (active != null && date.toString().equals(active.getDate()) && active.getIndex() == index)
		{
			state.setActive(null);
		}
		return new ActionResult().message("Trocado: hoje agora é " + a.get(index).describe()
			+ "; " + tmp.getType().getLabel() + " foi para " + DayNames.full(otherDate.getDayOfWeek()) + ".");
	}

	// ---------------------------------------------------------------- streak & tokens

	public synchronized int currentStreak(LocalDate today)
	{
		if (state.getLastKeptDate() == null)
		{
			return 0;
		}
		LocalDate last = LocalDate.parse(state.getLastKeptDate());
		return last.equals(today) || last.equals(today.minusDays(1)) ? state.getStreak() : 0;
	}

	private void keepDay(LocalDate date, ActionResult result)
	{
		LocalDate last = state.getLastKeptDate() == null ? null : LocalDate.parse(state.getLastKeptDate());
		if (date.equals(last))
		{
			if (state.getStreak() > 0)
			{
				return; // today already counted
			}
			state.setStreak(1); // streak broken earlier today; today starts a new one
		}
		else if (last != null && last.equals(date.minusDays(1)))
		{
			state.setStreak(state.getStreak() + 1);
		}
		else
		{
			state.setStreak(1);
		}
		state.setLastKeptDate(date.toString());

		if (state.getStreak() % STREAK_BONUS_EVERY == 0)
		{
			state.setPoints(state.getPoints() + STREAK_BONUS_POINTS);
			result.points(STREAK_BONUS_POINTS).message("Streak de " + state.getStreak() + " dias! +" + STREAK_BONUS_POINTS + " pts");
		}
	}

	/**
	 * A week is complete when every session of every day (Mon-Sun) is resolved and nothing was skipped without a
	 * token. Each complete week grants one skip token, up to {@link PlannerState#MAX_SKIP_TOKENS}.
	 */
	private void checkWeekCompleted(LocalDate date, ActionResult result)
	{
		LocalDate monday = date.with(DayOfWeek.MONDAY);
		if (state.getAwardedWeeks().contains(monday.toString()))
		{
			return;
		}
		for (LocalDate d = monday; !d.isAfter(monday.plusDays(6)); d = d.plusDays(1))
		{
			List<PlannedSession> list = sessionsFor(d);
			for (int i = 0; i < list.size(); i++)
			{
				SessionRecord r = recordFor(d, i);
				if (r == null)
				{
					return;
				}
				if (r.getOutcome() == SessionRecord.Outcome.SKIPPED && !r.isUsedToken() && r.getType() != SessionType.REST)
				{
					return;
				}
			}
		}
		state.getAwardedWeeks().add(monday.toString());
		if (state.getSkipTokens() < PlannerState.MAX_SKIP_TOKENS)
		{
			state.setSkipTokens(state.getSkipTokens() + 1);
			result.message("Semana completa! Você ganhou um vale de pulo (" + state.getSkipTokens() + "/" + PlannerState.MAX_SKIP_TOKENS + ").");
		}
		else
		{
			result.message("Semana completa! (vales já no máximo de " + PlannerState.MAX_SKIP_TOKENS + ")");
		}
	}

	// ---------------------------------------------------------------- reorganization

	/**
	 * Moves a skipped session to the first later day of the same week holding an unresolved session with lower
	 * priority (never a REST day). The displaced lower-priority session is dropped, so skipping never adds load
	 * or eats a rest day. If nothing qualifies, the skipped session is simply dropped.
	 */
	void reorganizeAfterSkip(LocalDate date, PlannedSession skipped, ActionResult result)
	{
		LocalDate end = date.with(DayOfWeek.SUNDAY);
		for (LocalDate d = date.plusDays(1); !d.isAfter(end); d = d.plusDays(1))
		{
			List<PlannedSession> list = sessionsFor(d);
			for (int i = 0; i < list.size(); i++)
			{
				PlannedSession candidate = list.get(i);
				if (candidate.getType() == SessionType.REST || isResolved(d, i))
				{
					continue;
				}
				if (candidate.getType().getPriority() < skipped.getType().getPriority())
				{
					list.set(i, skipped.copy());
					state.getOverrides().put(d.toString(), list);
					result.message("Semana reorganizada: " + skipped.getType().getLabel() + " foi para "
						+ DayNames.full(d.getDayOfWeek()) + " no lugar de " + candidate.getType().getLabel() + ".");
					return;
				}
			}
		}
		result.message("Sem espaço mais leve nesta semana; a sessão pulada não foi remarcada.");
	}

	// ---------------------------------------------------------------- achievements & rewards

	/**
	 * Applies newly unlocked achievements. The very first evaluation is a silent baseline (e.g. 99s you already
	 * had) so it does not flood points.
	 */
	public synchronized List<Achievement> applyAchievements(List<Achievement> unlocked)
	{
		List<Achievement> announced = new ArrayList<>();
		boolean baseline = !state.isAchievementsBaselined();
		for (Achievement a : unlocked)
		{
			if (state.getAchievements().add(a.getId()) && !baseline)
			{
				state.setPoints(state.getPoints() + ACHIEVEMENT_POINTS);
				announced.add(a);
			}
		}
		state.setAchievementsBaselined(true);
		return announced;
	}

	public synchronized ActionResult claimReward(CustomReward reward)
	{
		if (state.getPoints() < reward.getCost())
		{
			return ActionResult.fail("Faltam " + (reward.getCost() - state.getPoints()) + " pontos para " + reward.getName() + ".");
		}
		if (!state.getClaimedRewards().add(reward.getName()))
		{
			return ActionResult.fail("Recompensa já resgatada.");
		}
		return new ActionResult().message("Recompensa resgatada: " + reward.getName() + ". Aproveite!");
	}

	// ---------------------------------------------------------------- goals

	public synchronized List<Goal> getGoals()
	{
		return Collections.unmodifiableList(new ArrayList<>(state.getGoals()));
	}

	public synchronized void seedGoalsIfNeeded(List<String> skillNames, String infernalCapeIds)
	{
		if (!state.isGoalsSeeded())
		{
			state.getGoals().addAll(GoalSeeds.defaults(skillNames, infernalCapeIds));
			state.setGoalsSeeded(true);
		}
	}

	public synchronized void addGoal(Goal goal)
	{
		state.getGoals().add(goal);
	}

	public synchronized boolean removeGoal(String id)
	{
		return state.getGoals().removeIf(g -> g.getId().equals(id));
	}

	// ---------------------------------------------------------------- housekeeping

	public synchronized void prune(LocalDate today)
	{
		LocalDate cutoff = today.with(DayOfWeek.MONDAY).minusWeeks(2);
		Iterator<String> it = state.getOverrides().keySet().iterator();
		while (it.hasNext())
		{
			if (LocalDate.parse(it.next()).isBefore(cutoff))
			{
				it.remove();
			}
		}
		ActiveSession a = state.getActive();
		if (a != null && LocalDate.parse(a.getDate()).isBefore(today.minusDays(1)))
		{
			state.setActive(null);
		}
	}

	private PlannedSession sessionAt(LocalDate date, int index)
	{
		List<PlannedSession> list = sessionsFor(date);
		return index >= 0 && index < list.size() ? list.get(index) : null;
	}

	private void addRecord(SessionRecord r)
	{
		state.getHistory().add(r);
		while (state.getHistory().size() > MAX_HISTORY)
		{
			state.getHistory().remove(0);
		}
	}
}
