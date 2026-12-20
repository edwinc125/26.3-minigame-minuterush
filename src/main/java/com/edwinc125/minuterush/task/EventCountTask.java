package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Like {@link EntityEventTask}, but any of several event keys counts (e.g. eating any kind of raw meat). */
public final class EventCountTask implements MinuteRushTask {
	private final String prompt;
	private final List<String> events;
	private final Map<UUID, Integer> baselines = new HashMap<>();

	public EventCountTask(String prompt, List<String> events) {
		this.prompt = prompt;
		this.events = List.copyOf(events);
	}

	private int count(UUID player) {
		int total = 0;
		for (String event : events) total += EntityTaskProgress.count(player, event);
		return total;
	}

	@Override
	public String description() {
		return prompt;
	}

	@Override
	public void begin(ServerPlayer player) {
		baselines.put(player.getUUID(), count(player.getUUID()));
		TaskMessages.send(player, Component.literal(prompt).withStyle(ChatFormatting.GOLD));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		return count(player.getUUID()) > baselines.getOrDefault(player.getUUID(), 0);
	}
}
