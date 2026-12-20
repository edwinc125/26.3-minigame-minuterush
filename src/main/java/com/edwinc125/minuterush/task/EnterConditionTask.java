package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * A task done by getting into some state: a biome, standing on a block, darkness, wearing armour, an effect. A
 * player already in that state when the task starts must leave it and come back, so nobody wins just by where
 * they happened to be standing when it was announced (the same rule as the Reach-Y tasks).
 */
public abstract class EnterConditionTask implements MinuteRushTask {
	private final String prompt;
	private final Map<UUID, Progress> progress = new HashMap<>();

	protected EnterConditionTask(String prompt) {
		this.prompt = prompt;
	}

	/** Whether the player is in the state the task asks for right now. */
	protected abstract boolean inside(ServerPlayer player);

	@Override
	public String description() {
		return prompt;
	}

	@Override
	public void begin(ServerPlayer player) {
		progress.put(player.getUUID(), new Progress(inside(player)));
		TaskMessages.send(player, Component.literal(prompt).withStyle(ChatFormatting.AQUA));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		return progress.computeIfAbsent(player.getUUID(), ignored -> new Progress(inside(player)))
			.update(inside(player));
	}

	/** Armed once the player has been outside the state; done the first time they are inside while armed. */
	static final class Progress {
		private boolean armed;
		private boolean done;

		Progress(boolean insideAtStart) {
			armed = !insideAtStart;
		}

		boolean update(boolean inside) {
			if (done) return true;
			if (!inside) {
				armed = true;
			} else if (armed) {
				done = true;
			}
			return done;
		}
	}
}
