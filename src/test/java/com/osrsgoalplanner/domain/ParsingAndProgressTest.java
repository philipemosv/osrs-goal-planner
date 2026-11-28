package com.osrsgoalplanner.domain;

import java.time.DayOfWeek;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class ParsingAndProgressTest
{
	// ------------------------------------------------------------ schedule

	@Test
	public void parseDayWithMultipleSessionsAndInvalidEntries()
	{
		List<PlannedSession> s = ScheduleParser.parseDay("MONEY_PVM|Duke|60; bogus|x|1 ;learning_pvm|Colosseum|abc;REST");
		assertEquals(3, s.size());
		assertEquals(new PlannedSession(SessionType.MONEY_PVM, "Duke", 60), s.get(0));
		assertEquals(new PlannedSession(SessionType.LEARNING_PVM, "Colosseum", 0), s.get(1));
		assertEquals(new PlannedSession(SessionType.REST, "", 0), s.get(2));
	}

	@Test
	public void formatRoundTrips()
	{
		List<PlannedSession> s = ScheduleParser.parseDay(WeeklySchedule.SEED_SATURDAY);
		assertEquals(s, ScheduleParser.parseDay(ScheduleParser.format(s)));
	}

	@Test
	public void emptyDayBecomesRest()
	{
		WeeklySchedule w = WeeklySchedule.fromText("", null, "x", "", "", "", "");
		assertEquals(SessionType.REST, w.sessionsFor(DayOfWeek.MONDAY).get(0).getType());
		assertEquals(SessionType.REST, w.sessionsFor(DayOfWeek.WEDNESDAY).get(0).getType());
	}

	// ------------------------------------------------------------ chat

	@Test
	public void parsesKillCounts()
	{
		ChatParser.KillCount kc = ChatParser.parseKillCount("Your Duke Sucellus kill count is: 12.");
		assertEquals("Duke Sucellus", kc.getName());
		assertEquals(12, kc.getCount());

		kc = ChatParser.parseKillCount("Your completed Chambers of Xeric count is: 1,234.");
		assertEquals("Chambers of Xeric", kc.getName());
		assertEquals(1234, kc.getCount());

		kc = ChatParser.parseKillCount("Your Tombs of Amascut completion count is: 3.");
		assertEquals("Tombs of Amascut", kc.getName());

		kc = ChatParser.parseKillCount("Your Lunar Chest count is: 5.");
		assertEquals("Lunar Chest", kc.getName());

		kc = ChatParser.parseKillCount("Amount of Rifts you have closed: 57.");
		assertEquals(ActivityNames.GOTR, kc.getName());
		assertEquals(57, kc.getCount());

		assertNull(ChatParser.parseKillCount("Your reward is: a bronze dagger"));
		assertNull(ChatParser.parseKillCount("Welcome to Old School RuneScape."));
	}

	@Test
	public void parsesWaves()
	{
		assertEquals(45, ChatParser.parseWave("Wave: 45"));
		assertEquals(3, ChatParser.parseWave("Wave 3 completed! Wave duration: 0:52"));
		assertEquals(12, ChatParser.parseWave("Wave 12 completed!"));
		assertEquals(-1, ChatParser.parseWave("You have completed a wave"));
		assertEquals(-1, ChatParser.parseWave(null));
	}

	@Test
	public void waveRegions()
	{
		assertEquals(ActivityNames.COLOSSEUM, ActivityNames.waveActivityForRegion(7216));
		assertEquals(ActivityNames.INFERNO, ActivityNames.waveActivityForRegion(9043));
		assertNull(ActivityNames.waveActivityForRegion(12850));
	}

	// ------------------------------------------------------------ progress

	@Test
	public void experienceTable()
	{
		assertEquals(0, Experience.xpForLevel(1));
		assertEquals(83, Experience.xpForLevel(2));
		assertEquals(6_517_253, Experience.xpForLevel(92));
		assertEquals(13_034_431, Experience.xpForLevel(99));
		assertEquals(92, Experience.levelForXp(6_517_253));
		assertEquals(99, Experience.levelForXp(200_000_000));
	}

	@Test
	public void skillGoalUsesXpFraction()
	{
		GameSnapshot s = new GameSnapshot();
		s.getSkillLevels().put("SLAYER", 92);
		s.getSkillXp().put("SLAYER", 6_517_253L);
		Goal g = new Goal("99-slayer", GoalType.SKILL_LEVEL, "99 Slayer", "slayer", 99);
		GoalProgress p = GoalProgressCalculator.progress(g, s);
		assertEquals(92, p.getCurrent());
		assertEquals(0.5, p.getFraction(), 0.001);
		assertFalse(p.isComplete());

		s.getSkillLevels().put("SLAYER", 99);
		s.getSkillXp().put("SLAYER", 13_034_431L);
		assertTrue(GoalProgressCalculator.progress(g, s).isComplete());
	}

	@Test
	public void ownItemCountsAllContainersAndVariants()
	{
		GameSnapshot s = new GameSnapshot();
		Goal g = new Goal("cape", GoalType.OWN_ITEM, "Infernal cape", "21295, 24224", 1);
		assertFalse(GoalProgressCalculator.progress(g, s).isComplete());
		s.getEquipment().put(24224, 1L);
		assertTrue(GoalProgressCalculator.progress(g, s).isComplete());

		Goal many = new Goal("bones", GoalType.OWN_ITEM, "Bones", "526", 100);
		s.getBank().put(526, 60L);
		s.getInventory().put(526, 20L);
		GoalProgress p = GoalProgressCalculator.progress(many, s);
		assertEquals(80, p.getCurrent());
		assertEquals(0.8, p.getFraction(), 1e-9);
	}

	@Test
	public void killCountWaveAndGpGoals()
	{
		GameSnapshot s = new GameSnapshot();
		s.recordKillCount("Duke Sucellus", 50);
		s.recordWave(ActivityNames.COLOSSEUM, 7);
		assertFalse(s.recordWave(ActivityNames.COLOSSEUM, 5)); // keeps best
		s.setGpTotal(500_000_000L);

		assertEquals(50, GoalProgressCalculator.progress(new Goal("k", GoalType.KILL_COUNT, "Duke", "duke sucellus", 100), s).getCurrent());
		assertEquals(7, GoalProgressCalculator.progress(new Goal("w", GoalType.WAVE_REACHED, "Colo", "Fortis Colosseum", 12), s).getCurrent());
		GoalProgress gp = GoalProgressCalculator.progress(new Goal("g", GoalType.GP_TOTAL, "1B", "", 1_000_000_000L), s);
		assertEquals(0.5, gp.getFraction(), 1e-9);
	}

	@Test
	public void seedsHaveAll99sAndEndgameGoals()
	{
		List<Goal> goals = GoalSeeds.defaults(java.util.Arrays.asList("ATTACK", "RUNECRAFT", "SAILING"), "21295,24224");
		assertEquals(6, goals.size());
		assertEquals("99 Runecraft", goals.get(1).getName());
		assertTrue(goals.stream().anyMatch(g -> g.getType() == GoalType.WAVE_REACHED && g.getTarget() == 12));
	}

	// ------------------------------------------------------------ achievements, rewards, gp

	@Test
	public void achievementsFromSnapshot()
	{
		GameSnapshot s = new GameSnapshot();
		s.recordKillCount("Duke Sucellus", 1);
		s.recordKillCount("Vorkath", 300); // old KC, not a "first kill"
		s.recordWave(ActivityNames.COLOSSEUM, 12);
		s.getSkillLevels().put("FISHING", 99);
		s.getSkillLevels().put("MINING", 98);

		List<Achievement> a = AchievementEngine.evaluate(s, 7, new HashSet<>());
		List<String> ids = new java.util.ArrayList<>();
		a.forEach(x -> ids.add(x.getId()));
		assertTrue(ids.contains("first-kill:duke sucellus"));
		assertFalse(ids.contains("first-kill:vorkath"));
		assertTrue(ids.contains("colosseum-wave-12"));
		assertTrue(ids.contains("99:FISHING"));
		assertFalse(ids.contains("99:MINING"));
		assertTrue(ids.contains("streak-7"));

		assertTrue(AchievementEngine.evaluate(s, 7, new HashSet<>(ids)).isEmpty());
		assertEquals("Primeiro kill: Duke Sucellus", AchievementEngine.titleFor("first-kill:duke sucellus"));
		assertEquals("99 Fishing", AchievementEngine.titleFor("99:FISHING"));
	}

	@Test
	public void customRewardParsing()
	{
		List<CustomReward> r = CustomReward.parse("Cosmético:100; Noite livre : 150 ;inválido;Sem custo:x;Tempo: 2h:50");
		assertEquals(3, r.size());
		assertEquals(new CustomReward("Cosmético", 100), r.get(0));
		assertEquals(new CustomReward("Noite livre", 150), r.get(1));
		assertEquals(new CustomReward("Tempo: 2h", 50), r.get(2));
		assertTrue(r.get(0).isUnlocked(100));
		assertFalse(r.get(1).isUnlocked(149));
	}

	@Test
	public void gpValuationAndTopXp()
	{
		Map<Integer, Long> fixed = new HashMap<>();
		fixed.put(995, 1L);
		fixed.put(13204, 1000L);
		Map<Integer, Long> bank = new HashMap<>();
		bank.put(995, 1_000L);
		bank.put(13204, 10L);
		bank.put(4151, 2L);
		long total = GpValuation.total(fixed, id -> id == 4151 ? 1_500_000L : 0L, bank, Collections.singletonMap(4151, 1L));
		assertEquals(1_000 + 10_000 + 3 * 1_500_000L, total);

		Map<String, Long> before = new HashMap<>();
		before.put("FISHING", 100L);
		before.put("COOKING", 100L);
		Map<String, Long> after = new HashMap<>();
		after.put("FISHING", 5_000L);
		after.put("COOKING", 200L);
		assertEquals("FISHING", GpValuation.topXpGain(before, after));
		assertNull(GpValuation.topXpGain(before, before));
	}
}
