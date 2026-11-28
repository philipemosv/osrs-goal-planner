package com.osrsgoalplanner.domain;

import java.time.LocalDate;
import lombok.Value;

@Value
public class SwapOption
{
	LocalDate date;
	int index;
	PlannedSession session;
}
