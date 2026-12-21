package com.edwinc125.minuterush.config;

import com.edwinc125.minuterush.task.MatchDifficulty;

/**
 * Match settings. {@code mode} picks the game mode; {@code gauntletTasks}, {@code gauntletMinutes} and
 * {@code gauntletAnyOrder} only apply to
 * {@link GameMode#GAUNTLET}, {@code timeAttackMinutes} and {@code bonusAwards} only to {@link GameMode#TIME_ATTACK}, {@code comeback} to
 * Minute Rush and Time Attack, and {@code targetScore}, {@code roundDurationSeconds} and {@code doublePoints} only to
 * {@link GameMode#MINUTE_RUSH}.
 */
public record MinuteRushConfig(
		int targetScore,
		int roundDurationSeconds,
		int preGameCountdownSeconds,
		int interRoundBreakSeconds,
		int arenaChunkWidth,
		int arenaChunkDepth,
		int borderExpansionBlocksPerSecond,
		int maxBorderSize,
		int keepInventoryGraceSeconds,
		MatchDifficulty difficulty,
		boolean pvp,
		boolean comeback,
		boolean doublePoints,
		GameMode mode,
		int gauntletTasks,
		int gauntletMinutes,
		boolean gauntletAnyOrder,
		int timeAttackMinutes,
		boolean bonusAwards) {
	public static final MinuteRushConfig DEFAULT = new MinuteRushConfig(10, 60);
	/** A Gauntlet list is between these sizes, so it still fits the sidebar. */
	public static final int MIN_GAUNTLET_TASKS = 5;
	public static final int MAX_GAUNTLET_TASKS = 15;
	public static final int MAX_GAUNTLET_MINUTES = 120;
	/** A Time Attack lasts between these many minutes. */
	public static final int MIN_TIME_ATTACK_MINUTES = 5;
	public static final int MAX_TIME_ATTACK_MINUTES = 60;

	public MinuteRushConfig(int targetScore, int roundDurationSeconds) {
		this(targetScore, roundDurationSeconds, 5, 5, 20, 20, 5, 1500, 5, MatchDifficulty.PROGRESSIVE, true, true, true,
			GameMode.MINUTE_RUSH, 10, 30, false, 15, true);
	}

	public MinuteRushConfig {
		if (targetScore < 1 || roundDurationSeconds < 1 || preGameCountdownSeconds < 1
				|| interRoundBreakSeconds < 1 || arenaChunkWidth < 1 || arenaChunkDepth < 1
				|| borderExpansionBlocksPerSecond < 1 || maxBorderSize < 1
				|| keepInventoryGraceSeconds < 1 || gauntletMinutes < 1) {
			throw new IllegalArgumentException("Minute Rush settings must be positive");
		}
		if (difficulty == null || mode == null) {
			throw new IllegalArgumentException("Minute Rush difficulty and mode must be set");
		}
		if (gauntletTasks < MIN_GAUNTLET_TASKS || gauntletTasks > MAX_GAUNTLET_TASKS
				|| gauntletMinutes > MAX_GAUNTLET_MINUTES) {
			throw new IllegalArgumentException("Gauntlet settings are out of range");
		}
		if (timeAttackMinutes < MIN_TIME_ATTACK_MINUTES || timeAttackMinutes > MAX_TIME_ATTACK_MINUTES) {
			throw new IllegalArgumentException("Time Attack settings are out of range");
		}
	}

	public MinuteRushConfig withTargetScore(int targetScore) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withRoundDurationSeconds(int roundDurationSeconds) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withDifficulty(MatchDifficulty difficulty) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/** @param pvp true: players can hurt each other all match; false: only during tasks that target a player */
	public MinuteRushConfig withPvp(boolean pvp) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/**
	 * @param comeback true: players in last place, at least {@link com.edwinc125.minuterush.game.Comeback#GAP}
	 *     points behind, get Speed, Haste and double points
	 */
	public MinuteRushConfig withComeback(boolean comeback) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/** @param doublePoints true: some rounds with an Easy, Medium or Hard task are worth 2 points */
	public MinuteRushConfig withDoublePoints(boolean doublePoints) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withMode(GameMode mode) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withGauntletTasks(int gauntletTasks) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/** @param anyOrder true: all Gauntlet tasks are shown at once and can be done in any order */
	public MinuteRushConfig withGauntletAnyOrder(boolean gauntletAnyOrder) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withGauntletMinutes(int gauntletMinutes) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	public MinuteRushConfig withTimeAttackMinutes(int timeAttackMinutes) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/** @param bonusAwards true: Time Attack ends with the Bonus Awards reveal */
	public MinuteRushConfig withBonusAwards(boolean bonusAwards) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints, mode, gauntletTasks,
			gauntletMinutes, gauntletAnyOrder, timeAttackMinutes, bonusAwards);
	}

	/** The time limit of the current mode in minutes: Gauntlet's or Time Attack's; 0 in Minute Rush. */
	public int runMinutes() {
		return switch (mode) {
			case GAUNTLET -> gauntletMinutes;
			case TIME_ATTACK -> timeAttackMinutes;
			case MINUTE_RUSH -> 0;
		};
	}

	/** Whether players work through tasks at their own pace (Gauntlet, Time Attack) rather than in shared rounds. */
	public boolean isRunMode() {
		return mode != GameMode.MINUTE_RUSH;
	}

	/**
	 * The difficulty a match actually plays at. Gauntlet has no progressive mode (its list is picked once, at the
	 * start), so progressive plays as medium there.
	 */
	public MatchDifficulty effectiveDifficulty() {
		return mode == GameMode.GAUNTLET && difficulty == MatchDifficulty.PROGRESSIVE ? MatchDifficulty.MEDIUM
			: difficulty;
	}

	public String matchStartSummary() {
		if (mode == GameMode.GAUNTLET) {
			String difficultyText = effectiveDifficulty() == difficulty ? difficulty.id()
				: effectiveDifficulty().id() + " (progressive isn't available in Gauntlet)";
			return "Match settings: Gauntlet, " + gauntletTasks + " tasks " + (gauntletAnyOrder ? "in any order" : "in order")
				+ ", time limit " + gauntletMinutes
				+ " minutes, difficulty " + difficultyText + ", PvP " + (pvp ? "on" : "off") + ".";
		}
		if (mode == GameMode.TIME_ATTACK) {
			return "Match settings: Time Attack, time limit " + timeAttackMinutes + " minutes, difficulty "
				+ difficulty.id() + ", PvP " + (pvp ? "on" : "off") + ", comeback help " + (comeback ? "on" : "off")
				+ ", bonus awards " + (bonusAwards ? "on" : "off") + ".";
		}
		return "Match settings: difficulty " + difficulty.id() + ", PvP " + (pvp ? "on" : "off")
			+ ", comeback help " + (comeback ? "on" : "off")
			+ ", double point rounds " + (doublePoints ? "on" : "off") + ", points to win " + targetScore
			+ ", time per round " + roundDurationSeconds + "s.";
	}
}
