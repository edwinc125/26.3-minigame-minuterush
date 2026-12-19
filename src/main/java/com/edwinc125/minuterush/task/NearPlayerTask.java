package com.edwinc125.minuterush.task;

import net.minecraft.server.level.ServerPlayer;

/**
 * Get within a few blocks of another player. Both players are close on the same tick, so both score. Players
 * already together when it starts must split up first.
 */
public final class NearPlayerTask extends EnterConditionTask {
	private final double distance;

	public NearPlayerTask(double distance) {
		super("Get within " + (int) distance + " blocks of another player");
		this.distance = distance;
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		for (var other : player.level().players()) {
			if (other != player && !other.isSpectator() && other.isAlive()
					&& other.distanceToSqr(player) <= distance * distance) {
				return true;
			}
		}
		return false;
	}
}
