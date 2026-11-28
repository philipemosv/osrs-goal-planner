package com.osrsgoalplanner.domain;

import java.time.LocalDate;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class BurnoutAdvisorTest
{
	private static final LocalDate MON = PlannerServiceTest.MON;
	private static final BurnoutAdvisor.Limits LIMITS = new BurnoutAdvisor.Limits(3, 3);

	private PlannerService planner;

	@Before
	public void setUp()
	{
		planner = new PlannerService(new PlannerState(), WeeklySchedule.seed());
	}

	private static boolean contains(List<String> warnings, String fragment)
	{
		return warnings.stream().anyMatch(w -> w.contains(fragment));
	}

	@Test
	public void colosseumAttemptLimit()
	{
		LocalDate thu = MON.plusDays(3);
		planner.start(thu, 0, 0, null);
		ActiveSession a = planner.getActive();
		a.onColosseumRunStart();
		a.onColosseumDeath();
		a.onColosseumRunStart();
		a.onColosseumDeath();
		assertFalse(BurnoutAdvisor.colosseumLimitReached(a, LIMITS));
		a.onColosseumRunStart();
		assertTrue(BurnoutAdvisor.colosseumLimitReached(a, LIMITS));
		assertTrue(contains(BurnoutAdvisor.warnings(planner, thu, 0, true, LIMITS), "3 tentativas"));
		assertFalse(BurnoutAdvisor.colosseumLimitReached(a, new BurnoutAdvisor.Limits(0, 3)));
	}

	@Test
	public void overtimeWarning()
	{
		LocalDate tue = MON.plusDays(1);
		planner.start(tue, 0, 0, null);
		assertFalse(contains(BurnoutAdvisor.warnings(planner, tue, 60 * 60_000L, true, LIMITS), "duração alvo"));
		assertTrue(contains(BurnoutAdvisor.warnings(planner, tue, 100 * 60_000L, true, LIMITS), "passou 10 min"));
	}

	@Test
	public void restDayWarningOnlyWhenLoggedIn()
	{
		LocalDate fri = MON.plusDays(4);
		assertTrue(contains(BurnoutAdvisor.warnings(planner, fri, 0, true, LIMITS), "descanso"));
		assertFalse(contains(BurnoutAdvisor.warnings(planner, fri, 0, false, LIMITS), "descanso"));
		assertFalse(contains(BurnoutAdvisor.warnings(planner, MON, 0, true, LIMITS), "descanso"));
	}

	@Test
	public void afkRepeatDetectedAfterThreeSameSkillSessions()
	{
		PlannerState state = planner.getState();
		LocalDate d = MON.minusWeeks(3);
		for (int week = 0; week < 3; week++)
		{
			planner.complete(d.plusWeeks(week), 0, 0, "Woodcutting");
		}
		assertEquals("woodcutting", BurnoutAdvisor.repeatedAfkSkill(state, 3));
		assertTrue(contains(BurnoutAdvisor.warnings(planner, MON, 0, true, LIMITS), "Woodcutting"));
		assertNull(BurnoutAdvisor.repeatedAfkSkill(state, 0));
	}

	@Test
	public void afkRepeatBrokenByDifferentSkill()
	{
		PlannerState state = planner.getState();
		LocalDate d = MON.minusWeeks(3);
		planner.complete(d, 0, 0, "Woodcutting");
		planner.complete(d.plusWeeks(1), 0, 0, "Fishing");
		planner.complete(d.plusWeeks(2), 0, 0, "Woodcutting");
		assertNull(BurnoutAdvisor.repeatedAfkSkill(state, 3));
	}

	@Test
	public void afkRepeatNeedsEnoughSessions()
	{
		planner.complete(MON.minusWeeks(1), 0, 0, "Woodcutting");
		planner.complete(MON.minusWeeks(2), 0, 0, "Woodcutting");
		assertNull(BurnoutAdvisor.repeatedAfkSkill(planner.getState(), 3));
	}

	@Test
	public void colosseumDeathWithoutSeenStartCountsAsAttempt()
	{
		ActiveSession a = new ActiveSession();
		a.onColosseumDeath();
		assertEquals(1, a.getColosseumAttempts());
		a.onColosseumRunStart();
		a.onColosseumDeath();
		assertEquals(2, a.getColosseumAttempts());
		assertEquals(2, a.getColosseumDeaths());
		a.onColosseumRunStart();
		a.onColosseumRunEnd();
		assertEquals(3, a.getColosseumAttempts());
	}
}
