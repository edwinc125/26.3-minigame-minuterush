package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class ChatTask implements MinuteRushTask {
	private final String prompt;
	private final java.util.function.Predicate<String> matcher;
	/** For answers that depend on the player (their biome, their Y level); null for a fixed answer. */
	private final java.util.function.BiPredicate<ServerPlayer, String> playerMatcher;
	private final Map<UUID, Boolean> completed = new HashMap<>();

	public ChatTask(String prompt, java.util.function.Predicate<String> matcher) {
		this.prompt = prompt;
		this.matcher = matcher;
		this.playerMatcher = null;
	}

	public ChatTask(String prompt, java.util.function.BiPredicate<ServerPlayer, String> playerMatcher) {
		this.prompt = prompt;
		this.matcher = ignored -> false;
		this.playerMatcher = playerMatcher;
	}

	@Override
	public String description() {
		return prompt;
	}

	@Override
	public void begin(ServerPlayer player) {
		begin(player.getUUID());
		TaskMessages.send(player, Component.literal(prompt).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
	}

	public void accept(ServerPlayer player, String message) {
		if (playerMatcher != null) {
			if (completed.containsKey(player.getUUID()) && playerMatcher.test(player, message.trim())) {
				completed.put(player.getUUID(), true);
			}
			return;
		}
		accept(player.getUUID(), message);
	}

	void begin(UUID player) {
		completed.put(player, false);
	}

	void accept(UUID player, String message) {
		if (completed.containsKey(player) && matches(message)) {
			completed.put(player, true);
		}
	}

	/**
	 * Whether the message would answer this task for the player, whether or not they are on it. Used to keep answers
	 * out of chat in modes where players reach the same question at different times.
	 */
	public boolean answers(ServerPlayer player, String message) {
		return playerMatcher != null ? playerMatcher.test(player, message.trim()) : matches(message);
	}

	boolean matches(String message) {
		return matcher.test(message.trim());
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		return completed(player.getUUID());
	}

	boolean completed(UUID player) {
		return completed.getOrDefault(player, false);
	}
}
