package com.customitems.data;

import java.util.Locale;

/**
 * Lets the player type stats the way they think about them:
 * <pre>
 *   11     absolute value
 *   +3     base + 3
 *   -1     base - 1
 *   2x     base * 2
 *   -25%   base lowered by 25%
 *   +10%   base raised by 10%
 * </pre>
 */
public final class StatParser {
	private StatParser() {
	}

	/** @return the parsed value, or null if the text isn't valid yet. */
	public static Double parse(String text, double base) {
		String s = text == null ? "" : text.trim().toLowerCase(Locale.ROOT).replace(',', '.');
		if (s.isEmpty()) {
			return null;
		}
		try {
			if (s.endsWith("x")) {
				return base * Double.parseDouble(s.substring(0, s.length() - 1));
			}
			if (s.endsWith("%")) {
				double pct = Double.parseDouble(s.substring(0, s.length() - 1));
				return base * (1.0 + pct / 100.0);
			}
			if (s.startsWith("+") || s.startsWith("-")) {
				return base + Double.parseDouble(s);
			}
			return Double.parseDouble(s);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static String format(double v) {
		String s = String.format(Locale.ROOT, "%.3f", v);
		if (s.indexOf('.') >= 0) {
			s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		}
		return s.equals("-0") ? "0" : s;
	}
}
