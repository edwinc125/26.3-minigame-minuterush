package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Get a number of blocks higher than where the round started, by any means: climbing, pillaring, a hill, ... */
public final class RiseTask implements MinuteRushTask {
	private final int blocks;
	private final Map<UUID, Double> starts = new HashMap<>();

	public RiseTask(int blocks) {
		this.blocks = blocks;
	}

	@Override
	public String description() {
		return "Go up " + blocks + " blocks from where you start (any way)";
	}

	@Override
	public void begin(ServerPlayer player) {
		starts.put(player.getUUID(), player.getY());
		TaskMessages.send(player, Component.literal(description()).withStyle(net.minecraft.ChatFormatting.BLUE));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		double start = starts.computeIfAbsent(player.getUUID(), ignored -> player.getY());
		return risen(start, player.getY(), blocks);
	}

	static boolean risen(double startY, double y, int blocks) {
		return y - startY >= blocks;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		Double start = starts.get(player.getUUID());
		return start == null ? null : TaskProgress.of(player.getY() - start, blocks, "blocks up");
	}
}
