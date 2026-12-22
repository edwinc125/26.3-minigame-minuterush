package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TravelTask implements MinuteRushTask {
	private final double distance;
	private final String direction;
	private final double directionX;
	private final double directionZ;
	private final Map<UUID, double[]> starts = new HashMap<>();

	public TravelTask(double distance) {
		this("any direction", 0.0, 0.0, distance);
	}

	public TravelTask(String direction, double directionX, double directionZ, double distance) {
		this.direction = direction;
		this.directionX = directionX;
		this.directionZ = directionZ;
		this.distance = distance;
	}

	@Override
	public String description() {
		if ("any direction".equals(direction)) {
			return "Get " + (int) distance + " blocks away from where you start";
		}
		return "Go " + (int) distance + " blocks " + direction + " of where you start";
	}

	@Override
	public void begin(ServerPlayer player) {
		starts.put(player.getUUID(), new double[] {player.getX(), player.getZ()});
		TaskMessages.send(player, Component.literal(description()).withStyle(net.minecraft.ChatFormatting.BLUE));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		double[] start = starts.get(player.getUUID());
		if (start == null) {
			begin(player);
			start = starts.get(player.getUUID());
		}
		return travelled(player, start) >= distance;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		double[] start = starts.get(player.getUUID());
		return start == null ? null : TaskProgress.of(travelled(player, start), (int) distance, "blocks");
	}

	/** Blocks from the start: straight-line, or along the task's direction. */
	private double travelled(ServerPlayer player, double[] start) {
		double deltaX = player.getX() - start[0];
		double deltaZ = player.getZ() - start[1];
		if ("any direction".equals(direction)) {
			return Math.hypot(deltaX, deltaZ);
		}
		return deltaX * directionX + deltaZ * directionZ;
	}
}
