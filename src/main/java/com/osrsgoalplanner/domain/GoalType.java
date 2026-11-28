package com.osrsgoalplanner.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Goal kinds. The meaning of {@link Goal#getKey()} depends on the type:
 * <ul>
 * <li>SKILL_LEVEL: skill name, e.g. {@code ATTACK}</li>
 * <li>OWN_ITEM: one or more item ids separated by commas (any variant counts)</li>
 * <li>KILL_COUNT: boss/activity name as shown in the kill count chat message</li>
 * <li>WAVE_REACHED: activity name, e.g. {@code Fortis Colosseum}, {@code Inferno}</li>
 * <li>GP_TOTAL: unused</li>
 * </ul>
 */
@Getter
@RequiredArgsConstructor
public enum GoalType
{
	SKILL_LEVEL("Nível de skill"),
	OWN_ITEM("Possuir item"),
	KILL_COUNT("Kill count"),
	WAVE_REACHED("Wave alcançada"),
	GP_TOTAL("GP total");

	private final String label;
}
