package com.edwinc125.minuterush.game;

public enum MatchState {
	IDLE,
	PREPARING_ARENA,
	PRE_GAME_COUNTDOWN,
	COUNTDOWN,
	ROUND_ACTIVE,
	INTERMISSION,
	/** A Gauntlet is being played: everyone on their own task, no rounds. */
	RUN_ACTIVE,
	MATCH_OVER
}
