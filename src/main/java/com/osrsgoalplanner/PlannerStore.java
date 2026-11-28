package com.osrsgoalplanner;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.osrsgoalplanner.domain.GameSnapshot;
import com.osrsgoalplanner.domain.PlannerState;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Persists planner state and the parts of the game snapshot that cannot be re-read at will (bank, kill counts,
 * waves) in the RuneLite config, scoped to the current RuneScape profile.
 */
@Slf4j
@Singleton
public class PlannerStore
{
	private static final String KEY_STATE = "state";
	private static final String KEY_BANK = "bank";
	private static final String KEY_KC = "killCounts";
	private static final String KEY_WAVES = "bestWaves";

	private static final Type INT_LONG_MAP = new com.google.gson.reflect.TypeToken<HashMap<Integer, Long>>()
	{
	}.getType();
	private static final Type STRING_INT_MAP = new com.google.gson.reflect.TypeToken<HashMap<String, Integer>>()
	{
	}.getType();

	@Inject
	private ConfigManager configManager;

	@Inject
	private Gson gson;

	static boolean isDataKey(String key)
	{
		return KEY_STATE.equals(key) || KEY_BANK.equals(key) || KEY_KC.equals(key) || KEY_WAVES.equals(key);
	}

	public boolean hasProfile()
	{
		return configManager.getRSProfileKey() != null;
	}

	public PlannerState loadState()
	{
		PlannerState state = read(KEY_STATE, PlannerState.class);
		return (state == null ? new PlannerState() : state).repair();
	}

	public void saveState(PlannerState state)
	{
		write(KEY_STATE, state);
	}

	public void loadSnapshot(GameSnapshot snapshot)
	{
		Map<Integer, Long> bank = read(KEY_BANK, INT_LONG_MAP);
		if (bank != null)
		{
			snapshot.setBank(bank);
			snapshot.setBankSeen(true);
		}
		Map<String, Integer> kc = read(KEY_KC, STRING_INT_MAP);
		if (kc != null)
		{
			snapshot.setKillCounts(kc);
		}
		Map<String, Integer> waves = read(KEY_WAVES, STRING_INT_MAP);
		if (waves != null)
		{
			snapshot.setBestWaves(waves);
		}
	}

	public void saveBank(GameSnapshot snapshot)
	{
		write(KEY_BANK, snapshot.getBank());
	}

	public void saveCounters(GameSnapshot snapshot)
	{
		write(KEY_KC, snapshot.getKillCounts());
		write(KEY_WAVES, snapshot.getBestWaves());
	}

	private <T> T read(String key, Type type)
	{
		if (!hasProfile())
		{
			return null;
		}
		String json = configManager.getRSProfileConfiguration(GoalPlannerConfig.GROUP, key);
		if (json == null || json.isEmpty())
		{
			return null;
		}
		try
		{
			return gson.fromJson(json, type);
		}
		catch (JsonParseException e)
		{
			log.warn("Could not read goal planner data '{}', starting fresh", key, e);
			return null;
		}
	}

	private void write(String key, Object value)
	{
		if (hasProfile())
		{
			configManager.setRSProfileConfiguration(GoalPlannerConfig.GROUP, key, gson.toJson(value));
		}
	}
}
