package com.edwinc125.minuterush.config;

import com.edwinc125.minuterush.task.MatchDifficulty;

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
		boolean doublePoints) {
	public static final MinuteRushConfig DEFAULT = new MinuteRushConfig(10, 60);

	public MinuteRushConfig(int targetScore, int roundDurationSeconds) {
		this(targetScore, roundDurationSeconds, 5, 5, 20, 20, 5, 1000, 5, MatchDifficulty.PROGRESSIVE, true, true, true);
	}

	public MinuteRushConfig {
		if (targetScore < 1 || roundDurationSeconds < 1 || preGameCountdownSeconds < 1
				|| interRoundBreakSeconds < 1 || arenaChunkWidth < 1 || arenaChunkDepth < 1
				|| borderExpansionBlocksPerSecond < 1 || maxBorderSize < 1
				|| keepInventoryGraceSeconds < 1) {
			throw new IllegalArgumentException("Minute Rush settings must be positive");
		}
		if (difficulty == null) {
			throw new IllegalArgumentException("Minute Rush difficulty must be set");
		}
	}

	public MinuteRushConfig withTargetScore(int targetScore) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	public MinuteRushConfig withRoundDurationSeconds(int roundDurationSeconds) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	public MinuteRushConfig withDifficulty(MatchDifficulty difficulty) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	/** @param pvp true: players can hurt each other all match; false: only during tasks that target a player */
	public MinuteRushConfig withPvp(boolean pvp) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	/**
	 * @param comeback true: players in last place, at least {@link com.edwinc125.minuterush.game.Comeback#GAP}
	 *     points behind, get Speed, Haste and double points
	 */
	public MinuteRushConfig withComeback(boolean comeback) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	/** @param doublePoints true: some rounds with an Easy, Medium or Hard task are worth 2 points */
	public MinuteRushConfig withDoublePoints(boolean doublePoints) {
		return new MinuteRushConfig(targetScore, roundDurationSeconds, preGameCountdownSeconds,
			interRoundBreakSeconds, arenaChunkWidth, arenaChunkDepth, borderExpansionBlocksPerSecond,
			maxBorderSize, keepInventoryGraceSeconds, difficulty, pvp, comeback, doublePoints);
	}

	public String matchStartSummary() {
		return "Match settings: difficulty " + difficulty.id() + ", PvP " + (pvp ? "on" : "off")
			+ ", comeback help " + (comeback ? "on" : "off")
			+ ", double point rounds " + (doublePoints ? "on" : "off") + ", points to win " + targetScore
			+ ", time per round " + roundDurationSeconds + "s.";
	}
}
