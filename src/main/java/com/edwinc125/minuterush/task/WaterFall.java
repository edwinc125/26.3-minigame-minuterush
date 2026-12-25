package com.edwinc125.minuterush.task;

/** Follows one player's height to tell when they drop into water from at least {@link #BLOCKS} blocks up. */
final class WaterFall {
	static final double BLOCKS = 3.0;

	/** The highest the player has been since they last stood on, held on to or swam in something. */
	private double top;

	WaterFall(double y) {
		this.top = y;
	}

	/**
	 * Call every tick. Water counts before the ground does, because a fast fall into shallow water reaches the bottom
	 * in the same tick.
	 *
	 * @param held on the ground, climbing, flying or riding, so not falling
	 * @return whether the player just landed in water after a long enough fall
	 */
	boolean landed(double y, boolean inWater, boolean held) {
		double drop = top - y;
		top = inWater || held ? y : Math.max(top, y);
		return inWater && drop >= BLOCKS;
	}
}
