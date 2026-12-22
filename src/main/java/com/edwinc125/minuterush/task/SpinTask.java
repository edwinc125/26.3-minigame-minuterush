package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/**
 * Turn all the way around a number of times in one direction, seen from above. Turning the other way takes
 * progress off again. Minecraft's yaw grows when you turn right, which is clockwise from above.
 */
public final class SpinTask implements MinuteRushTask {
	private final int turns;
	private final boolean clockwise;
	private final Map<UUID, Spin> spins = new HashMap<>();

	public SpinTask(int turns, boolean clockwise) {
		this.turns = turns;
		this.clockwise = clockwise;
	}

	@Override
	public String description() {
		return "Spin around " + turns + " times " + (clockwise ? "clockwise (turn right)" : "anticlockwise (turn left)");
	}

	@Override
	public void begin(ServerPlayer player) {
		spins.put(player.getUUID(), new Spin(player.getYRot()));
		TaskMessages.send(player, Component.literal(description()).withStyle(ChatFormatting.BLUE));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		Spin spin = spins.computeIfAbsent(player.getUUID(), ignored -> new Spin(player.getYRot()));
		return spin.turn(player.getYRot(), clockwise) >= turns * 360.0f;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		Spin spin = spins.get(player.getUUID());
		return spin == null ? null : TaskProgress.of(spin.degrees / 360.0, turns, "turns");
	}

	/** Degrees turned in the asked direction, never below zero. */
	static final class Spin {
		private float lastYaw;
		private float degrees;

		Spin(float yaw) {
			lastYaw = yaw;
		}

		float turn(float yaw, boolean clockwise) {
			float delta = Mth.wrapDegrees(yaw - lastYaw);
			lastYaw = yaw;
			degrees = Math.max(0.0f, degrees + (clockwise ? delta : -delta));
			return degrees;
		}
	}
}
