package com.edwinc125.minuterush.task;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Chat lines a task sends when it starts. They can be held back, so a Gauntlet in any order can start ten tasks at
 * once and show one tidy list instead of ten separate prompts.
 */
public final class TaskMessages {
	private static boolean quiet;

	private TaskMessages() {}

	static void send(ServerPlayer player, Component message) {
		if (!quiet) {
			player.sendSystemMessage(message);
		}
	}

	/** Runs {@code action} without the chat lines tasks send when they start. */
	public static void quietly(Runnable action) {
		boolean was = quiet;
		quiet = true;
		try {
			action.run();
		} finally {
			quiet = was;
		}
	}
}
