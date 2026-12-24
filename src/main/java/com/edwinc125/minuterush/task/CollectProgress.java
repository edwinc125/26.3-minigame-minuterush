package com.edwinc125.minuterush.task;

public final class CollectProgress {
	private CollectProgress() {}

	/** Items gained over the amount the player had when the task began; never negative. */
	public static int gained(int baseline, int held) {
		return Math.max(0, held - baseline);
	}
}
