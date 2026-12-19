package com.edwinc125.minuterush.game;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * The trivia questions asked most recently, kept in a small file in the server folder so a new match doesn't repeat
 * the questions of the last one. Within a match, answered questions are already left out by {@code TaskHistory}.
 */
final class TriviaHistory {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("minuterush");
	/** About two thirds of the hand-written questions, so a match still has plenty to pick from. */
	static final int SIZE = 40;

	private final Path file;
	private final Deque<String> recent = new ArrayDeque<>();

	TriviaHistory(Path file) {
		this.file = file;
		load();
	}

	boolean isRecent(String taskId) {
		return recent.contains(taskId);
	}

	/** Records a question that was asked, dropping the oldest beyond {@link #SIZE}, and saves the file. */
	void asked(String taskId) {
		recent.remove(taskId);
		recent.addLast(taskId);
		while (recent.size() > SIZE) {
			recent.removeFirst();
		}
		save();
	}

	private void load() {
		try {
			if (Files.exists(file)) {
				for (String line : Files.readAllLines(file)) {
					if (!line.isBlank()) recent.addLast(line.trim());
				}
				while (recent.size() > SIZE) recent.removeFirst();
			}
		} catch (IOException e) {
			LOGGER.warn("Could not read {}: {}", file, e.getMessage());
		}
	}

	private void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.write(file, List.copyOf(recent));
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", file, e.getMessage());
		}
	}
}
