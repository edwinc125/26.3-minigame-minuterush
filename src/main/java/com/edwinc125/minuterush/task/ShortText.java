package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Short forms of task descriptions for a sidebar that lists many tasks at once (Gauntlet, any order). The full text
 * is always available elsewhere (the task list book, chat), so a short form only has to be recognisable.
 */
public final class ShortText {
	/** Short forms are at most this long; longer ones are cut with "...". */
	public static final int MAX_LENGTH = 28;
	/** Shown instead of a trivia question, which can't be shortened; the caller adds a number. */
	public static final String TRIVIA = "Trivia question";

	private static final Pattern PARENTHESES = Pattern.compile("\\s*\\([^)]*\\)");
	private static final Pattern ARTICLE = Pattern.compile("^(\\S+) (?:a|an|the) ");
	/** "Craft a wooden fence of any type" becomes "Craft any wooden fence". */
	private static final Pattern OF_ANY = Pattern.compile("^(\\S+) (.+) of any \\w+$");
	private static final List<String[]> REPLACEMENTS = List.of(
		new String[] {"Be killed by ", "Killed by "},
		new String[] {"Spin around ", "Spin "},
		new String[] {" and hold it for ", " for "},
		new String[] {"Sprint continuously ", "Sprint "},
		new String[] {" from where you start", ""},
		new String[] {" of where you start", ""},
		new String[] {" in chat", ""},
		new String[] {" anywhere", ""},
		new String[] {" wood ", " "});

	private ShortText() {}

	public static String of(String description) {
		if (description.startsWith("Trivia:")) {
			return TRIVIA;
		}
		if (description.length() <= MAX_LENGTH) {
			return description;
		}
		String maths = "Type the answer in chat: ";
		if (description.startsWith(maths)) {
			return cut("Solve " + description.substring(maths.length()));
		}
		String text = PARENTHESES.matcher(description).replaceAll("");
		for (String[] replacement : REPLACEMENTS) {
			text = text.replace(replacement[0], replacement[1]);
		}
		if (text.startsWith("Enter ") && text.endsWith(" biome")) {
			text = text.substring(0, text.length() - " biome".length());
		}
		text = ARTICLE.matcher(text).replaceFirst("$1 ");
		text = OF_ANY.matcher(text).replaceFirst("$1 any $2");
		return cut(text.trim());
	}

	private static String cut(String text) {
		return text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH - 3).trim() + "..." : text;
	}
}
