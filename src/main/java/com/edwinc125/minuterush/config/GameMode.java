package com.edwinc125.minuterush.config;

/**
 * What a match plays (discussion #49). {@link #MINUTE_RUSH}: everyone races the same task each round, first to the
 * points target wins. {@link #GAUNTLET}: everyone works through the same fixed list of tasks at their own pace, first to
 * finish them all wins. {@link #TIME_ATTACK}: everyone works through the same endless list for a fixed time, scoring
 * points by each task's difficulty; most points wins.
 */
public enum GameMode {
	MINUTE_RUSH("minute-rush", "Minute Rush"),
	GAUNTLET("gauntlet", "Gauntlet"),
	TIME_ATTACK("time-attack", "Time Attack");

	private final String id;
	private final String displayName;

	GameMode(String id, String displayName) {
		this.id = id;
		this.displayName = displayName;
	}

	/** Used in commands, e.g. "minute-rush". */
	public String id() {
		return id;
	}

	/** Shown to players, e.g. as the sidebar header. */
	public String displayName() {
		return displayName;
	}

	/** Parses a command argument such as "gauntlet"; returns null if it is not a mode. */
	public static GameMode parse(String id) {
		for (GameMode mode : values()) {
			if (mode.id.equalsIgnoreCase(id)) {
				return mode;
			}
		}
		return null;
	}
}
