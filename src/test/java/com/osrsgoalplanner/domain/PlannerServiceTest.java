package com.osrsgoalplanner.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Before;
import org.junit.Test;

public class PlannerServiceTest
{
	static final LocalDate MON = LocalDate.of(2026, 11, 23);
	static final LocalDate TUE = MON.plusDays(1);
	static final LocalDate WED = MON.plusDays(2);
	static final LocalDate THU = MON.plusDays(3);
	static final LocalDate FRI = MON.plusDays(4);
	static final LocalDate SAT = MON.plusDays(5);
	static final LocalDate SUN = MON.plusDays(6);

	private PlannerState state;
	private PlannerService planner;

	@Before
	public void setUp()
	{
		assertEquals(DayOfWeek.MONDAY, MON.getDayOfWeek());
		state = new PlannerState();
		planner = new PlannerService(state, WeeklySchedule.seed());
	}

	private void completeAll(LocalDate d)
	{
		for (int i = 0; i < planner.sessionsFor(d).size(); i++)
		{
			assertTrue(planner.complete(d, i, 0, null).isOk());
		}
	}

	@Test
	public void seedScheduleMatchesSpec()
	{
		assertEquals(SessionType.AFK_SKILL, planner.sessionsFor(MON).get(0).getType());
		assertEquals("Duke Sucellus", planner.sessionsFor(TUE).get(0).getActivity());
		assertEquals(SessionType.MINIGAME, planner.sessionsFor(WED).get(0).getType());
		assertEquals(SessionType.LEARNING_PVM, planner.sessionsFor(THU).get(0).getType());
		assertTrue(planner.isRestDay(FRI));
		List<PlannedSession> sat = planner.sessionsFor(SAT);
		assertEquals(2, sat.size());
		assertEquals(SessionType.MONEY_PVM, sat.get(0).getType());
		assertEquals(SessionType.LEARNING_PVM, sat.get(1).getType());
		assertEquals(SessionType.SPEND_GP, planner.sessionsFor(SUN).get(0).getType());
	}

	@Test
	public void completeAwardsPointsAndStartsStreak()
	{
		ActionResult r = planner.complete(MON, 0, 0, null);
		assertTrue(r.isOk());
		assertEquals(SessionType.AFK_SKILL.getPoints(), r.getPointsGained());
		assertEquals(SessionType.AFK_SKILL.getPoints(), state.getPoints());
		assertEquals(1, planner.currentStreak(MON));
		assertFalse(planner.complete(MON, 0, 0, null).isOk());
	}

	@Test
	public void restCountsForPointsAndStreak()
	{
		planner.complete(THU, 0, 0, null);
		ActionResult r = planner.complete(FRI, 0, 0, null);
		assertEquals(SessionType.REST.getPoints(), r.getPointsGained());
		assertEquals(2, planner.currentStreak(FRI));
	}

	@Test
	public void streakCountsDaysNotSessions()
	{
		planner.complete(SAT, 0, 0, null);
		planner.complete(SAT, 1, 0, null);
		assertEquals(1, planner.currentStreak(SAT));
	}

	@Test
	public void streakResetsAfterMissedDay()
	{
		planner.complete(MON, 0, 0, null);
		planner.complete(TUE, 0, 0, null);
		assertEquals(2, planner.currentStreak(WED));
		assertEquals(0, planner.currentStreak(THU));
		planner.complete(THU, 0, 0, null);
		assertEquals(1, planner.currentStreak(THU));
	}

	@Test
	public void skipWithoutTokenBreaksStreak()
	{
		planner.complete(MON, 0, 0, null);
		ActionResult r = planner.skip(TUE, 0, true); // no tokens available
		assertTrue(r.isOk());
		assertEquals(0, planner.currentStreak(TUE));
		planner.complete(WED, 0, 0, null);
		assertEquals(1, planner.currentStreak(WED));
	}

	@Test
	public void skipWithTokenKeepsStreak()
	{
		state.setSkipTokens(2);
		planner.complete(MON, 0, 0, null);
		planner.skip(TUE, 0, true);
		assertEquals(1, state.getSkipTokens());
		assertEquals(2, planner.currentStreak(TUE));
		assertTrue(planner.recordFor(TUE, 0).isUsedToken());
	}

	@Test
	public void skipCanDeclineToken()
	{
		state.setSkipTokens(1);
		planner.complete(MON, 0, 0, null);
		planner.skip(TUE, 0, false);
		assertEquals(1, state.getSkipTokens());
		assertEquals(0, planner.currentStreak(TUE));
	}

	@Test
	public void skippingRestIsNeutral()
	{
		planner.complete(THU, 0, 0, null);
		planner.skip(FRI, 0, false);
		assertEquals(1, planner.currentStreak(FRI));
		assertEquals(SessionType.REST, planner.sessionsFor(FRI).get(0).getType());
	}

	@Test
	public void skipMovesSessionToNextLowerPriorityDay()
	{
		// Tuesday MONEY_PVM (prio 4) replaces Wednesday MINIGAME (prio 3)
		ActionResult r = planner.skip(TUE, 0, false);
		assertTrue(r.isOk());
		PlannedSession wed = planner.sessionsFor(WED).get(0);
		assertEquals(SessionType.MONEY_PVM, wed.getType());
		assertEquals("Duke Sucellus", wed.getActivity());
		// nothing else changed
		assertEquals(SessionType.LEARNING_PVM, planner.sessionsFor(THU).get(0).getType());
	}

	@Test
	public void skipNeverTakesRestDays()
	{
		// Thursday LEARNING_PVM (prio 5): Friday is REST, so it lands on Saturday's MONEY_PVM
		planner.skip(THU, 0, false);
		assertTrue(planner.isRestDay(FRI));
		List<PlannedSession> sat = planner.sessionsFor(SAT);
		assertEquals(SessionType.LEARNING_PVM, sat.get(0).getType());
		assertEquals(SessionType.LEARNING_PVM, sat.get(1).getType());
	}

	@Test
	public void skipOnSundayIsDropped()
	{
		ActionResult r = planner.skip(SUN, 0, false);
		assertTrue(r.isOk());
		assertTrue(state.getOverrides().isEmpty());
	}

	@Test
	public void skipDoesNotDisplaceHigherPriority()
	{
		// Sunday SPEND_GP is the lowest priority; skipping Saturday's MONEY_PVM displaces it
		planner.skip(SAT, 0, false);
		assertEquals(SessionType.MONEY_PVM, planner.sessionsFor(SUN).get(0).getType());
		// a SPEND_GP skip on Saturday-like low priority has nowhere to go
		WeeklySchedule s = new WeeklySchedule()
			.set(DayOfWeek.MONDAY, Collections.singletonList(new PlannedSession(SessionType.SPEND_GP, "GE", 30)))
			.set(DayOfWeek.TUESDAY, Collections.singletonList(new PlannedSession(SessionType.LEARNING_PVM, "Inferno", 60)));
		PlannerService p = new PlannerService(new PlannerState(), s);
		p.skip(MON, 0, false);
		assertEquals(SessionType.LEARNING_PVM, p.sessionsFor(TUE).get(0).getType());
	}

	@Test
	public void completeWeekGrantsTokenOnce()
	{
		for (LocalDate d = MON; !d.isAfter(SUN); d = d.plusDays(1))
		{
			completeAll(d);
		}
		assertEquals(1, state.getSkipTokens());
		assertEquals(7, planner.currentStreak(SUN));
		assertTrue(state.getAwardedWeeks().contains(MON.toString()));
	}

	@Test
	public void weekWithTokenSkipStillCountsButPlainSkipDoesNot()
	{
		state.setSkipTokens(1);
		for (LocalDate d = MON; !d.isAfter(SUN); d = d.plusDays(1))
		{
			if (d.equals(MON))
			{
				planner.skip(d, 0, true);
			}
			else
			{
				completeAll(d);
			}
		}
		assertEquals(1, state.getSkipTokens()); // spent one, earned one

		PlannerService other = new PlannerService(new PlannerState(), WeeklySchedule.seed());
		other.skip(MON, 0, false);
		for (LocalDate d = TUE; !d.isAfter(SUN); d = d.plusDays(1))
		{
			for (int i = 0; i < other.sessionsFor(d).size(); i++)
			{
				other.complete(d, i, 0, null);
			}
		}
		assertEquals(0, other.getState().getSkipTokens());
	}

	@Test
	public void tokensCapAtThree()
	{
		state.setSkipTokens(PlannerState.MAX_SKIP_TOKENS);
		for (LocalDate d = MON; !d.isAfter(SUN); d = d.plusDays(1))
		{
			completeAll(d);
		}
		assertEquals(PlannerState.MAX_SKIP_TOKENS, state.getSkipTokens());
	}

	@Test
	public void streakBonusEverySevenDays()
	{
		int expected = 0;
		for (LocalDate d = MON; !d.isAfter(SUN); d = d.plusDays(1))
		{
			for (PlannedSession s : planner.sessionsFor(d))
			{
				expected += s.getType().getPoints();
			}
			completeAll(d);
		}
		assertEquals(expected + PlannerService.STREAK_BONUS_POINTS, state.getPoints());
	}

	@Test
	public void swapExchangesSessionsWithinWeek()
	{
		List<SwapOption> options = planner.swapOptions(MON, 0);
		assertEquals(7, options.size()); // Tue..Sun, Saturday has two
		ActionResult r = planner.swap(MON, 0, THU, 0);
		assertTrue(r.isOk());
		assertEquals(SessionType.LEARNING_PVM, planner.sessionsFor(MON).get(0).getType());
		assertEquals(SessionType.AFK_SKILL, planner.sessionsFor(THU).get(0).getType());
	}

	@Test
	public void swapRejectsResolvedOrOtherWeek()
	{
		planner.complete(TUE, 0, 0, null);
		assertFalse(planner.swap(MON, 0, TUE, 0).isOk());
		assertFalse(planner.swap(MON, 0, MON.plusDays(7), 0).isOk());
		assertFalse(planner.swap(MON, 0, MON, 0).isOk());
		assertEquals(6, planner.swapOptions(MON, 0).size()); // Tue is no longer an option
	}

	@Test
	public void activeSessionTracksMinutesAndClearsOnComplete()
	{
		planner.start(TUE, 0, 0, Collections.singletonMap("SLAYER", 100L));
		ActiveSession a = planner.getActive();
		assertNotNull(a);
		assertFalse(a.isOvertime(89 * 60_000L));
		assertTrue(a.isOvertime(91 * 60_000L));
		planner.complete(TUE, 0, 95 * 60_000L, null);
		assertNull(planner.getActive());
		assertEquals(95, planner.recordFor(TUE, 0).getMinutes());
	}

	@Test
	public void completeRecordsActualActivity()
	{
		planner.start(MON, 0, 0, null);
		planner.complete(MON, 0, 60_000L, "Woodcutting");
		assertEquals("Woodcutting", planner.recordFor(MON, 0).getActivity());
	}

	@Test
	public void achievementsBaselineSilentlyThenAwardPoints()
	{
		List<Achievement> first = planner.applyAchievements(Collections.singletonList(new Achievement("99:ATTACK", "99 Attack")));
		assertTrue(first.isEmpty());
		assertEquals(0, state.getPoints());
		assertTrue(state.getAchievements().contains("99:ATTACK"));

		List<Achievement> next = planner.applyAchievements(Collections.singletonList(new Achievement("99:SLAYER", "99 Slayer")));
		assertEquals(1, next.size());
		assertEquals(PlannerService.ACHIEVEMENT_POINTS, state.getPoints());

		assertTrue(planner.applyAchievements(Collections.singletonList(new Achievement("99:SLAYER", "99 Slayer"))).isEmpty());
		assertEquals(PlannerService.ACHIEVEMENT_POINTS, state.getPoints());
	}

	@Test
	public void rewardsUnlockByPointsAndClaimOnce()
	{
		CustomReward reward = new CustomReward("Cosmético", 20);
		assertFalse(planner.claimReward(reward).isOk());
		state.setPoints(25);
		assertTrue(planner.claimReward(reward).isOk());
		assertFalse(planner.claimReward(reward).isOk());
		assertEquals(25, state.getPoints()); // unlocking does not spend points
	}

	@Test
	public void seedGoalsOnlyOnce()
	{
		planner.seedGoalsIfNeeded(java.util.Arrays.asList("ATTACK", "SAILING"), "21295");
		planner.seedGoalsIfNeeded(java.util.Arrays.asList("ATTACK", "SAILING"), "21295");
		long skillGoals = planner.getGoals().stream().filter(g -> g.getType() == GoalType.SKILL_LEVEL).count();
		assertEquals(2, skillGoals);
		assertTrue(planner.removeGoal("99-attack"));
		planner.seedGoalsIfNeeded(java.util.Arrays.asList("ATTACK", "SAILING"), "21295");
		assertEquals(1, planner.getGoals().stream().filter(g -> g.getType() == GoalType.SKILL_LEVEL).count());
	}

	@Test
	public void pruneDropsOldOverridesAndStaleActiveSession()
	{
		planner.skip(TUE, 0, false);
		planner.start(WED, 0, 0, null);
		planner.prune(WED.plusWeeks(3));
		assertTrue(state.getOverrides().isEmpty());
		assertNull(planner.getActive());
	}

	@Test
	public void undoSkipRestoresEverything()
	{
		planner.complete(MON, 0, 0, null);
		PlannerState before = copy();
		planner.skip(TUE, 0, false);
		assertFalse(state.getOverrides().isEmpty());
		assertTrue(planner.undoSkip(TUE, 0).isOk());
		assertEquals(before, state);
		assertFalse(planner.undoSkip(TUE, 0).isOk());
	}

	@Test
	public void undoSkipRefundsTokenBonusAndPreviousOverride()
	{
		state.setSkipTokens(1);
		state.setStreak(6);
		state.setLastKeptDate(MON.toString());
		planner.changeActivity(WED, 0, new PlannedSession(SessionType.MINIGAME, "Tempoross", 30));
		PlannerState before = copy();
		planner.skip(TUE, 0, true);
		assertEquals(PlannerService.STREAK_BONUS_POINTS, state.getPoints());
		assertTrue(planner.undoSkip(TUE, 0).isOk());
		assertEquals(before, state);
	}

	@Test
	public void undoSkipRevertsWeekAward()
	{
		for (LocalDate d = MON; d.isBefore(SUN); d = d.plusDays(1))
		{
			completeAll(d);
		}
		state.setSkipTokens(1);
		PlannerState before = copy();
		planner.skip(SUN, 0, true);
		assertEquals(1, state.getAwardedWeeks().size());
		assertTrue(planner.undoSkip(SUN, 0).isOk());
		assertEquals(before, state);
	}

	@Test
	public void undoWithoutUndoDataOnSundayAllowsCompleting()
	{
		planner.skip(SUN, 0, false);
		state.setSkipUndo(null); // skipped by a version that did not record undo data
		assertTrue(planner.undoSkip(SUN, 0).isOk());
		assertTrue(planner.complete(SUN, 0, 0, null).isOk());
		assertEquals(1, planner.currentStreak(SUN));
	}

	@Test
	public void undoRefusedWhenUnsafe()
	{
		planner.complete(MON, 0, 0, null);
		assertFalse(planner.undoSkip(MON, 0).isOk()); // completed, not skipped
		planner.skip(TUE, 0, false);
		planner.complete(WED, 0, 0, null); // the moved session was done
		assertFalse(planner.undoSkip(TUE, 0).isOk());
	}

	@Test
	public void changeActivityAffectsOnlyThatDate()
	{
		planner.start(SUN, 0, 0, null);
		assertTrue(planner.changeActivity(SUN, 0, new PlannedSession(SessionType.MINIGAME, "Tempoross", 60)).isOk());
		assertNull(planner.getActive());
		assertEquals("Tempoross", planner.sessionsFor(SUN).get(0).getActivity());
		assertEquals(SessionType.SPEND_GP, planner.sessionsFor(SUN.plusWeeks(1)).get(0).getType());
		assertEquals(10, planner.complete(SUN, 0, 0, null).getPointsGained());
	}

	@Test
	public void changeActivityWorksOnEmptyDayAndRefusesRestOrResolved()
	{
		planner.setSchedule(new WeeklySchedule());
		PlannedSession afk = new PlannedSession(SessionType.AFK_SKILL, "", 60);
		assertFalse(planner.changeActivity(MON, 0, new PlannedSession(SessionType.REST, "", 0)).isOk());
		assertFalse(planner.changeActivity(MON, 5, afk).isOk());
		assertTrue(planner.changeActivity(MON, 0, afk).isOk());
		planner.complete(MON, 0, 0, null);
		assertFalse(planner.changeActivity(MON, 0, afk).isOk());
	}

	private static final long MIN = 60_000L;

	@Test
	public void pausedTimeDoesNotCount()
	{
		planner.start(SUN, 0, 1000 * MIN, null);
		assertTrue(planner.pause(1010 * MIN).isOk());
		assertFalse(planner.pause(1011 * MIN).isOk());
		assertEquals(10, planner.getActive().elapsedMinutes(1500 * MIN));
		assertFalse(planner.getActive().isOvertime(1500 * MIN)); // 45 min target
		assertTrue(planner.resume(1500 * MIN).isOk());
		assertFalse(planner.resume(1501 * MIN).isOk());
		assertTrue(planner.pause(1505 * MIN).isOk());
		assertTrue(planner.resume(1600 * MIN).isOk());
		planner.complete(SUN, 0, 1607 * MIN, null);
		assertEquals(22, planner.recordFor(SUN, 0).getMinutes());
		assertFalse(planner.pause(1608 * MIN).isOk());
	}

	@Test
	public void completingWhilePausedRecordsPlayedTime()
	{
		planner.start(SUN, 0, 1000 * MIN, null);
		planner.pause(1010 * MIN);
		planner.complete(SUN, 0, 2000 * MIN, null);
		assertEquals(10, planner.recordFor(SUN, 0).getMinutes());
	}

	@Test
	public void loadPausesAtLastSeenAndSurvivesJson()
	{
		planner.start(SUN, 0, 1000 * MIN, null);
		state.getActive().setLastSeenMillis(1020 * MIN);
		PlannerState loaded = copy();
		PlannerService restored = new PlannerService(loaded, WeeklySchedule.seed());
		assertTrue(restored.pauseAfterLoad(5000 * MIN));
		assertFalse(restored.pauseAfterLoad(6000 * MIN));
		assertEquals(20, restored.getActive().elapsedMinutes(7000 * MIN));
	}

	@Test
	public void loadPausesOldSessionsNow()
	{
		planner.start(SUN, 0, 1000 * MIN, null);
		state.getActive().setLastSeenMillis(0); // saved by a version without pause
		assertTrue(planner.pauseAfterLoad(1030 * MIN));
		assertEquals(30, planner.getActive().elapsedMinutes(9000 * MIN));
	}

	private PlannerState copy()
	{
		com.google.gson.Gson gson = new com.google.gson.Gson();
		return gson.fromJson(gson.toJson(state), PlannerState.class).repair();
	}
}
