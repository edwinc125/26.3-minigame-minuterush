package com.edwinc125.minuterush.task;

import net.minecraft.server.level.ServerPlayer;

public interface MinuteRushTask {
	String description();
	void begin(ServerPlayer player);
	boolean isComplete(ServerPlayer player);

	/** How far the player is, for tasks with something to count; null for the rest. Must not change the task's state. */
	default TaskProgress progress(ServerPlayer player) {
		return null;
	}
}
