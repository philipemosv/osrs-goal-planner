package com.osrsgoalplanner.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * Small icons drawn in code, so the plugin ships no image assets.
 */
public final class Icons
{
	private Icons()
	{
	}

	/**
	 * A target: three rings and a center dot.
	 */
	public static BufferedImage target(int size)
	{
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		float stroke = Math.max(1f, size / 12f);
		g.setStroke(new BasicStroke(stroke));
		int pad = Math.round(stroke);
		g.setColor(new Color(0xE0B040));
		g.drawOval(pad, pad, size - 2 * pad - 1, size - 2 * pad - 1);
		int mid = size / 4;
		g.setColor(new Color(0xD04040));
		g.drawOval(mid, mid, size - 2 * mid - 1, size - 2 * mid - 1);
		int dot = Math.max(2, size / 5);
		g.fillOval((size - dot) / 2, (size - dot) / 2, dot, dot);
		g.dispose();
		return img;
	}
}
