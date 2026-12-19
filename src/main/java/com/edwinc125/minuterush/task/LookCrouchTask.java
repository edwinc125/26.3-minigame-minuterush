package com.edwinc125.minuterush.task;

import net.minecraft.server.level.ServerPlayer;

/** Look straight up while crouching. */
public final class LookCrouchTask extends EnterConditionTask {
	public LookCrouchTask() {
		super("Look straight up while crouching");
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		return player.isShiftKeyDown() && LookTask.matches(player.getXRot(), true);
	}
}
