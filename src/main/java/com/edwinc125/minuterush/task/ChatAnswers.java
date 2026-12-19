package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loose matching for typed answers: case, spaces, underscores, punctuation and a "minecraft:" prefix are ignored,
 * a trailing "s" is optional, and numbers can be written as digits or words ("4" or "four").
 */
public final class ChatAnswers {
	private ChatAnswers() {}

	private static final Map<String, String> NUMBER_WORDS = Map.ofEntries(
		Map.entry("zero", "0"), Map.entry("one", "1"), Map.entry("two", "2"), Map.entry("three", "3"),
		Map.entry("four", "4"), Map.entry("five", "5"), Map.entry("six", "6"), Map.entry("seven", "7"),
		Map.entry("eight", "8"), Map.entry("nine", "9"), Map.entry("ten", "10"), Map.entry("eleven", "11"),
		Map.entry("twelve", "12"), Map.entry("thirteen", "13"), Map.entry("fourteen", "14"),
		Map.entry("fifteen", "15"), Map.entry("sixteen", "16"), Map.entry("seventeen", "17"),
		Map.entry("eighteen", "18"), Map.entry("nineteen", "19"), Map.entry("twenty", "20"),
		Map.entry("twentyfour", "24"), Map.entry("thirty", "30"), Map.entry("thirtytwo", "32"),
		Map.entry("thirtysix", "36"), Map.entry("sixtyfour", "64"), Map.entry("hundred", "100"),
		Map.entry("onehundred", "100"));

	/** "Minecraft:Dark_Forest!" -> "darkforest"; "-64" keeps its minus sign; "four" -> "4". */
	public static String normalise(String text) {
		String lower = text.trim().toLowerCase(Locale.ROOT);
		if (lower.startsWith("minecraft:")) {
			lower = lower.substring("minecraft:".length());
		}
		boolean negative = lower.startsWith("-") || lower.startsWith("minus ");
		String letters = lower.replaceAll("[^a-z0-9]", "");
		if (letters.startsWith("minus")) {
			letters = letters.substring("minus".length());
		}
		letters = NUMBER_WORDS.getOrDefault(letters, letters);
		if (negative && letters.matches("[0-9]+")) {
			return "-" + letters;
		}
		return letters;
	}

	/** Whether {@code typed} matches any of the accepted answers. */
	public static boolean matches(String typed, List<String> accepted) {
		String answer = normalise(typed);
		if (answer.isEmpty()) {
			return false;
		}
		for (String option : accepted) {
			String expected = normalise(option);
			if (answer.equals(expected) || answer.equals(expected + "s") || (answer + "s").equals(expected)
					|| answer.equals(expected + "es")) {
				return true;
			}
		}
		return false;
	}
}
