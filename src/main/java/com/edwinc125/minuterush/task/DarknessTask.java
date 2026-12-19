package com.edwinc125.minuterush.task;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/**
 * Stand in complete darkness: light level 0 at your head, counting block light and the sky (which is darker at
 * night), the same reading mobs spawn by.
 */
public final class DarknessTask extends EnterConditionTask {
	public DarknessTask() {
		super("Stand in complete darkness (light level 0)");
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		return inDarkness(player);
	}

	public static boolean inDarkness(ServerPlayer player) {
		return player.level().getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())) == 0;
	}
}
