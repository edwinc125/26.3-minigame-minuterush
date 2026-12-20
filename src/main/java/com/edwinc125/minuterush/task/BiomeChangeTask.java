package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

/** Get into any biome other than the one you were in when the task started. */
public final class BiomeChangeTask implements MinuteRushTask {
	private final Map<UUID, Holder<Biome>> start = new HashMap<>();

	@Override
	public String description() {
		return "Enter a different biome from the one you're in";
	}

	@Override
	public void begin(ServerPlayer player) {
		start.put(player.getUUID(), biome(player));
		TaskMessages.send(player, Component.literal(description()).withStyle(ChatFormatting.AQUA));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		Holder<Biome> first = start.computeIfAbsent(player.getUUID(), ignored -> biome(player));
		return !biome(player).equals(first);
	}

	private static Holder<Biome> biome(ServerPlayer player) {
		return player.level().getBiome(player.blockPosition());
	}
}
