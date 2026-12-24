package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;

/** Fall into water. The fall is measured from its highest point, wherever the player was when the task began. */
public final class WaterLandingTask implements MinuteRushTask {
	private final Map<UUID, WaterFall> falls = new HashMap<>();

	@Override
	public String description() {
		return "Fall at least 3 blocks and land in water";
	}

	@Override
	public void begin(ServerPlayer player) {
		falls.put(player.getUUID(), new WaterFall(player.getY()));
		TaskMessages.send(player, Component.literal(description()).withStyle(net.minecraft.ChatFormatting.BLUE));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		if (!player.isAlive()) {
			// Respawning somewhere else is not a fall.
			falls.remove(player.getUUID());
			return false;
		}
		WaterFall fall = falls.computeIfAbsent(player.getUUID(), ignored -> new WaterFall(player.getY()));
		return fall.landed(player.getY(), inWater(player), player.onGround() || player.onClimbable()
			|| player.isPassenger() || player.getAbilities().flying);
	}

	private static boolean inWater(ServerPlayer player) {
		return player.isInWater() || player.level().getFluidState(player.blockPosition()).is(FluidTags.WATER);
	}
}
