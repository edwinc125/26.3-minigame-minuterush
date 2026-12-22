package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class StatTask implements MinuteRushTask {
	private final String prompt;
	private final int required;
	private final ToIntFunction<ServerPlayer> value;
	private String unit;
	private int perUnit = 1;
	private final Map<UUID, Integer> baselines = new HashMap<>();

	public StatTask(String prompt, int required, ToIntFunction<ServerPlayer> value) {
		this.prompt = prompt;
		this.required = required;
		this.value = value;
	}

	/** Shows progress in {@code unit}, e.g. "blocks" with {@code perUnit} 100 for a distance stat in centimetres. */
	StatTask counted(String unit, int perUnit) {
		this.unit = unit;
		this.perUnit = perUnit;
		return this;
	}

	@Override
	public String description() {
		return prompt;
	}

	@Override
	public void begin(ServerPlayer player) {
		baselines.put(player.getUUID(), value.applyAsInt(player));
		TaskMessages.send(player, Component.literal(prompt).withStyle(net.minecraft.ChatFormatting.YELLOW));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		return value.applyAsInt(player) - baselines.getOrDefault(player.getUUID(), 0) >= required;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		if (unit == null) {
			return null;
		}
		int now = value.applyAsInt(player);
		int gained = now - baselines.getOrDefault(player.getUUID(), now);
		return TaskProgress.of(gained / (double) perUnit, required / perUnit, unit);
	}
}
