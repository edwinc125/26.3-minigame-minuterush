package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/**
 * Face a compass direction and hold it, so sweeping the camera around doesn't pass by chance. The hold resets
 * whenever the player turns more than {@link #TOLERANCE} degrees away.
 */
public final class FacingTask implements MinuteRushTask {
	static final float TOLERANCE = 10.0f;
	static final int HOLD_TICKS = 5 * 20;

	private final String direction;
	private final float yaw;
	private final Map<UUID, Integer> held = new HashMap<>();

	/** @param direction north, south, east or west */
	public FacingTask(String direction) {
		this.direction = direction;
		this.yaw = yawOf(direction);
	}

	/** Minecraft's yaw for a direction: south is 0 and it turns clockwise (west 90, north 180, east 270). */
	static float yawOf(String direction) {
		return switch (direction) {
			case "south" -> 0.0f;
			case "west" -> 90.0f;
			case "north" -> 180.0f;
			case "east" -> -90.0f;
			default -> throw new IllegalArgumentException("Unknown direction: " + direction);
		};
	}

	static boolean facing(float playerYaw, float targetYaw) {
		return Math.abs(Mth.wrapDegrees(playerYaw - targetYaw)) <= TOLERANCE;
	}

	@Override
	public String description() {
		return "Face " + direction + " and hold it for 5 seconds";
	}

	@Override
	public void begin(ServerPlayer player) {
		held.put(player.getUUID(), 0);
		TaskMessages.send(player, Component.literal(description() + " (F3 shows which way you face)")
			.withStyle(ChatFormatting.BLUE));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		int ticks = facing(player.getYRot(), yaw) ? held.getOrDefault(player.getUUID(), 0) + 1 : 0;
		held.put(player.getUUID(), Math.min(ticks, HOLD_TICKS));
		return ticks >= HOLD_TICKS;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		return TaskProgress.of(held.getOrDefault(player.getUUID(), 0) / 20.0, HOLD_TICKS / 20, "seconds");
	}
}
