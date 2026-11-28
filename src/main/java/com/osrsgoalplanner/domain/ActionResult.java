package com.osrsgoalplanner.domain;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;

@Getter
public class ActionResult
{
	private boolean ok = true;
	private int pointsGained;
	private final List<String> messages = new ArrayList<>();

	public static ActionResult fail(String message)
	{
		ActionResult r = new ActionResult();
		r.ok = false;
		r.messages.add(message);
		return r;
	}

	public ActionResult message(String m)
	{
		messages.add(m);
		return this;
	}

	public ActionResult points(int p)
	{
		pointsGained += p;
		return this;
	}
}
