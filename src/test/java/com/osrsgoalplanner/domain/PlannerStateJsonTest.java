package com.osrsgoalplanner.domain;

import com.google.gson.Gson;
import java.time.LocalDate;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

/**
 * The plugin persists PlannerState as JSON through RuneLite's Gson; make sure it round-trips.
 */
public class PlannerStateJsonTest
{
	@Test
	public void roundTrip()
	{
		LocalDate mon = PlannerServiceTest.MON;
		PlannerService planner = new PlannerService(new PlannerState(), WeeklySchedule.seed());
		planner.complete(mon, 0, 0, "Fishing");
		planner.skip(mon.plusDays(1), 0, false);
		planner.start(mon.plusDays(3), 0, 1234L, java.util.Collections.singletonMap("SLAYER", 5L));
		planner.seedGoalsIfNeeded(java.util.Arrays.asList("ATTACK"), "21295");

		Gson gson = new Gson();
		String json = gson.toJson(planner.getState());
		PlannerState back = gson.fromJson(json, PlannerState.class).repair();

		assertEquals(planner.getState(), back);
		PlannerService restored = new PlannerService(back, WeeklySchedule.seed());
		assertEquals(SessionType.MONEY_PVM, restored.sessionsFor(mon.plusDays(2)).get(0).getType());
		assertNotNull(restored.getActive());
		assertEquals(5L, (long) restored.getActive().getXpAtStart().get("SLAYER"));
	}

	@Test
	public void repairFillsMissingCollections()
	{
		PlannerState s = new Gson().fromJson("{\"points\":5}", PlannerState.class).repair();
		assertEquals(5, s.getPoints());
		assertTrue(s.getHistory().isEmpty());
		assertTrue(s.getGoals().isEmpty());
	}
}
