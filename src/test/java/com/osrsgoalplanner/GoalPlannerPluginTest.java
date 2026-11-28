package com.osrsgoalplanner;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/**
 * Dev launcher: {@code ./gradlew run} starts RuneLite with this plugin loaded.
 */
public class GoalPlannerPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(GoalPlannerPlugin.class);
		RuneLite.main(args);
	}
}
