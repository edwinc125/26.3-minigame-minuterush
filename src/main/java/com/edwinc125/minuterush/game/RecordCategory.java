package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.GameMode;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import java.util.Locale;

/**
 * Which record a run counts for. Times and scores are only comparable between runs with the same settings, so a
 * Gauntlet has a record for each list length, difficulty and layout, and Time Attack for each time limit and difficulty.
 *
 * @param id            how it is saved, e.g. "gauntlet/10/medium/in-order"
 * @param lowerIsBetter a finish time in ticks (Gauntlet) rather than points (Time Attack)
 */
record RecordCategory(String id, String label, boolean lowerIsBetter) {
	/** The category for these settings; null in Minute Rush, which only counts wins. */
	static RecordCategory of(MinuteRushConfig config) {
		String difficulty = config.effectiveDifficulty().id();
		return switch (config.mode()) {
			case MINUTE_RUSH -> null;
			case GAUNTLET -> parse(GameMode.GAUNTLET.id() + "/" + config.gauntletTasks() + "/" + difficulty + "/"
				+ (config.gauntletAnyOrder() ? "any-order" : "in-order"));
			case TIME_ATTACK -> parse(GameMode.TIME_ATTACK.id() + "/" + config.timeAttackMinutes() + "/" + difficulty);
		};
	}

	/** Rebuilds a category from its saved id; null if it isn't one. */
	static RecordCategory parse(String id) {
		String[] parts = id.split("/");
		if (parts.length == 4 && parts[0].equals(GameMode.GAUNTLET.id())) {
			return new RecordCategory(id, "Gauntlet, " + parts[1] + " tasks, " + capitalize(parts[2]) + ", "
				+ parts[3].replace('-', ' '), true);
		}
		if (parts.length == 3 && parts[0].equals(GameMode.TIME_ATTACK.id())) {
			return new RecordCategory(id, "Time Attack, " + parts[1] + " min, " + capitalize(parts[2]), false);
		}
		return null;
	}

	boolean better(long value, long than) {
		return lowerIsBetter ? value < than : value > than;
	}

	/** "12:34" for a time, "27 points" for a score. */
	String show(long value) {
		return lowerIsBetter ? GauntletRules.clock(value) : value + (value == 1 ? " point" : " points");
	}

	private static String capitalize(String word) {
		return word.isEmpty() ? word : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1);
	}
}
