package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.task.TaskDifficulty;
import java.util.random.RandomGenerator;

/** How many points a round is worth. */
public final class RoundPoints {
	/** The chance that a round with an Easy, Medium or Hard task is a double point round. */
	public static final double DOUBLE_ROUND_CHANCE = 0.15;

	private RoundPoints() {}

	/** Rolls whether this round is a double point round. Simple tasks (no items needed) never are. */
	public static boolean rollDoubleRound(RandomGenerator random, TaskDifficulty difficulty) {
		return difficulty != null && difficulty != TaskDifficulty.SIMPLE && random.nextDouble() < DOUBLE_ROUND_CHANCE;
	}

	/**
	 * Points for winning the round. A double point round and comeback help each double the point, but they don't
	 * stack: a winner gets at most 2 points.
	 */
	public static int points(boolean doubleRound, boolean comeback) {
		return doubleRound || comeback ? 2 : 1;
	}
}
