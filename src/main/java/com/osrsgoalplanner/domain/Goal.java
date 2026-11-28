package com.osrsgoalplanner.domain;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Goal
{
	private String id;
	private GoalType type;
	private String name;
	private String key;
	private long target;
}
