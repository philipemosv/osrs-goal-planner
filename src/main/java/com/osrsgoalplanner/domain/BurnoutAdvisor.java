package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;
import lombok.Value;

/**
 * Anti-burnout rules. Only produces text suggestions; it never blocks anything.
 */
public final class BurnoutAdvisor
{
	@Value
	public static class Limits
	{
		int maxColosseumAttempts;
		int afkRepeatLimit;
	}

	private BurnoutAdvisor()
	{
	}

	public static List<String> warnings(PlannerService planner, java.time.LocalDate today, long nowMillis,
		boolean loggedIn, Limits limits)
	{
		List<String> out = new ArrayList<>();
		ActiveSession a = planner.getActive();
		if (a != null)
		{
			if (colosseumLimitReached(a, limits))
			{
				out.add("Você já fez " + a.getColosseumAttempts() + " tentativas de Colosseum nesta sessão (limite "
					+ limits.getMaxColosseumAttempts() + "). Hora de parar ou trocar de atividade.");
			}
			if (a.isOvertime(nowMillis))
			{
				out.add("Sessão passou " + (a.elapsedMinutes(nowMillis) - a.getTargetMinutes())
					+ " min da duração alvo. Considere encerrar.");
			}
		}

		String repeated = repeatedAfkSkill(planner.getState(), limits.getAfkRepeatLimit());
		if (repeated != null && hasUpcomingAfk(planner, today))
		{
			out.add("Você treinou " + GoalSeeds.titleCase(repeated) + " nas últimas " + limits.getAfkRepeatLimit()
				+ " sessões AFK. Que tal trocar de skill na próxima?");
		}

		if (loggedIn && planner.isRestDay(today))
		{
			out.add("Hoje é dia de descanso. Tudo bem jogar um pouco, mas sem metas nem pressão.");
		}
		return out;
	}

	public static boolean colosseumLimitReached(ActiveSession a, Limits limits)
	{
		return a != null && limits.getMaxColosseumAttempts() > 0 && a.getColosseumAttempts() >= limits.getMaxColosseumAttempts();
	}

	/**
	 * @return the skill trained in each of the last {@code limit} completed AFK sessions if they are all the same,
	 * otherwise null
	 */
	public static String repeatedAfkSkill(PlannerState state, int limit)
	{
		if (limit <= 1)
		{
			return null;
		}
		String skill = null;
		int count = 0;
		List<SessionRecord> history = state.getHistory();
		for (int i = history.size() - 1; i >= 0 && count < limit; i--)
		{
			SessionRecord r = history.get(i);
			if (r.getType() != SessionType.AFK_SKILL || r.getOutcome() != SessionRecord.Outcome.COMPLETED)
			{
				continue;
			}
			String act = GameSnapshot.normalize(r.getActivity());
			if (skill == null)
			{
				skill = act;
			}
			else if (!skill.equals(act))
			{
				return null;
			}
			count++;
		}
		return count >= limit && skill != null && !skill.isEmpty() ? skill : null;
	}

	private static boolean hasUpcomingAfk(PlannerService planner, java.time.LocalDate today)
	{
		for (int d = 0; d < 7; d++)
		{
			java.time.LocalDate date = today.plusDays(d);
			List<PlannedSession> list = planner.sessionsFor(date);
			for (int i = 0; i < list.size(); i++)
			{
				if (list.get(i).getType() == SessionType.AFK_SKILL && !planner.isResolved(date, i))
				{
					return true;
				}
			}
		}
		return false;
	}
}
