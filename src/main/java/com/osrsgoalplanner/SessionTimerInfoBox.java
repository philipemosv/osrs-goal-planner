package com.osrsgoalplanner;

import com.osrsgoalplanner.domain.ActiveSession;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.function.Supplier;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.infobox.InfoBox;
import net.runelite.client.ui.overlay.infobox.InfoBoxPriority;

/**
 * Shows the elapsed time of the active planner session; turns red past the target duration.
 */
class SessionTimerInfoBox extends InfoBox
{
	private final Supplier<ActiveSession> active;

	SessionTimerInfoBox(BufferedImage image, Plugin plugin, Supplier<ActiveSession> active)
	{
		super(image, plugin);
		this.active = active;
		setPriority(InfoBoxPriority.MED);
	}

	@Override
	public String getText()
	{
		ActiveSession a = active.get();
		return a == null ? "" : formatElapsed(a.elapsedSeconds(System.currentTimeMillis()));
	}

	@Override
	public Color getTextColor()
	{
		ActiveSession a = active.get();
		if (a == null)
		{
			return Color.WHITE;
		}
		return a.isOvertime(System.currentTimeMillis()) ? Color.RED : a.isPaused() ? Color.YELLOW : Color.WHITE;
	}

	@Override
	public String getTooltip()
	{
		ActiveSession a = active.get();
		if (a == null)
		{
			return null;
		}
		String target = a.getTargetMinutes() > 0 ? a.getTargetMinutes() + " min" : "sem alvo";
		return a.getType().getLabel() + ": " + a.getActivity() + "</br>Alvo: " + target + (a.isPaused() ? "</br>Pausada" : "");
	}

	@Override
	public boolean render()
	{
		return active.get() != null;
	}

	static String formatElapsed(long seconds)
	{
		long h = seconds / 3600;
		long m = (seconds % 3600) / 60;
		long s = seconds % 60;
		return h > 0 ? String.format("%d:%02d", h, m) : String.format("%d:%02d", m, s);
	}
}
