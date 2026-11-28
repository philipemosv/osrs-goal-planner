package com.osrsgoalplanner.domain;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;

/**
 * Parses game chat messages (with tags already stripped) into kill counts and waves.
 * The kill count pattern follows RuneLite's ChatCommandsPlugin KILLCOUNT_PATTERN.
 */
public final class ChatParser
{
	private static final Pattern KILL_COUNT = Pattern.compile(
		"^Your (?:completion count for |subdued |completed )?(.+?) (?:(?:kill|harvest|lap|completion|success) )?(?:count )?is: ?([0-9,]+)");
	private static final Pattern GOTR_RIFTS = Pattern.compile("^Amount of Rifts you have closed: ([0-9,]+)", Pattern.CASE_INSENSITIVE);
	/**
	 * "Wave: 12" (Inferno / Fight Caves / Colosseum start) or "Wave 12 completed!" (Colosseum).
	 */
	private static final Pattern WAVE = Pattern.compile("^Wave:? (\\d+)(?: completed)?\\b");

	@Value
	public static class KillCount
	{
		String name;
		int count;
	}

	private ChatParser()
	{
	}

	public static KillCount parseKillCount(String message)
	{
		if (message == null)
		{
			return null;
		}
		Matcher m = KILL_COUNT.matcher(message.trim());
		if (m.find())
		{
			return new KillCount(m.group(1).trim(), parseInt(m.group(2)));
		}
		m = GOTR_RIFTS.matcher(message.trim());
		if (m.find())
		{
			return new KillCount(ActivityNames.GOTR, parseInt(m.group(1)));
		}
		return null;
	}

	/**
	 * @return wave number, or -1
	 */
	public static int parseWave(String message)
	{
		if (message == null)
		{
			return -1;
		}
		Matcher m = WAVE.matcher(message.trim());
		return m.find() ? parseInt(m.group(1)) : -1;
	}

	private static int parseInt(String s)
	{
		return Integer.parseInt(s.replace(",", ""));
	}
}
