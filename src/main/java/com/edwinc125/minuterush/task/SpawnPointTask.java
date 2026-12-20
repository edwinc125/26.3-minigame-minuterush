package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.AbstractBedBlock;

/**
 * Set your spawn point with a bed. By day, right-clicking a bed sets the spawn without sleeping; vanilla has no
 * stat for it, so this watches the player's respawn point move onto a bed.
 */
public final class SpawnPointTask implements MinuteRushTask {
	private final Map<UUID, ServerPlayer.RespawnConfig> start = new HashMap<>();

	@Override
	public String description() {
		return "Set your spawn point with a bed (right-click it)";
	}

	@Override
	public void begin(ServerPlayer player) {
		start.put(player.getUUID(), player.getRespawnConfig());
		TaskMessages.send(player, Component.literal(description()).withStyle(ChatFormatting.AQUA));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		ServerPlayer.RespawnConfig now = player.getRespawnConfig();
		if (now == null) return false;
		ServerPlayer.RespawnConfig before = start.get(player.getUUID());
		if (before != null && now.isSamePosition(before)) return false;
		var data = now.respawnData();
		return data.dimension().equals(player.level().dimension())
			&& player.level().getBlockState(data.pos()).getBlock() instanceof AbstractBedBlock;
	}
}
