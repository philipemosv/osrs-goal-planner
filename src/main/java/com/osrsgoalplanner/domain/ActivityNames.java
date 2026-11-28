package com.osrsgoalplanner.domain;

/**
 * Canonical activity names and the map regions they live in. Region ids match RuneLite's own
 * DiscordGameEventType (Fortis Colosseum 7216, Inferno 9043, Fight Caves 9551).
 */
public final class ActivityNames
{
	public static final String COLOSSEUM = "Fortis Colosseum";
	public static final String INFERNO = "Inferno";
	public static final String FIGHT_CAVES = "Fight Caves";
	public static final String GOTR = "Guardians of the Rift";

	public static final int COLOSSEUM_REGION = 7216;
	public static final int INFERNO_REGION = 9043;
	public static final int FIGHT_CAVES_REGION = 9551;

	private ActivityNames()
	{
	}

	/**
	 * @return wave-based activity for a region, or null
	 */
	public static String waveActivityForRegion(int regionId)
	{
		switch (regionId)
		{
			case COLOSSEUM_REGION:
				return COLOSSEUM;
			case INFERNO_REGION:
				return INFERNO;
			case FIGHT_CAVES_REGION:
				return FIGHT_CAVES;
			default:
				return null;
		}
	}
}
