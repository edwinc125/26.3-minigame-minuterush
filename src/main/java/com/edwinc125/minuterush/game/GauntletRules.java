package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.task.DifficultyMix;
import com.edwinc125.minuterush.task.MatchDifficulty;
import com.edwinc125.minuterush.task.TaskDifficulty;
import com.edwinc125.minuterush.task.TaskFactory;
import com.edwinc125.minuterush.task.TaskTiming;
import java.util.ArrayList;
import java.util.List;

/** Which tasks can go where in a Gauntlet list, and other Gauntlet rules that need no game state. */
public final class GauntletRules {
	/** The first tasks of every list are Simple or Easy, so players can gather resources first. */
	static final int EASY_START_TASKS = 2;
	/** After this long on a task, a player can move it to the end of their list. */
	static final int SKIP_AFTER_TICKS = 2 * 60 * 20;
	/** Seconds the final standings stay up before everyone returns to the lobby. */
	static final int MATCH_END_SECONDS = 15;
	/** Sidebar lines a task's text may wrap over, and how wide each one is. */
	static final int TASK_LINES = 3;
	static final int LINE_WIDTH = 28;
	/** The client shows at most this many sidebar lines. */
	static final int MAX_SIDEBAR_LINES = 15;

	private GauntletRules() {}

	/** The mix for list slot {@code slot} (from 0): the easy start, then the match difficulty's own mix. */
	static DifficultyMix mix(int slot, MatchDifficulty difficulty) {
		return slot < EASY_START_TASKS ? DifficultyMix.WARM_UP : difficulty.mix();
	}

	/** The first slot of the later part of a list of {@code count} tasks. */
	static int lateFrom(int count) {
		return (count + 1) / 2;
	}

	/**
	 * Tasks that need a certain moment: hostile mobs (night or a storm), night to sleep, day to set a spawn point, or
	 * the match having run a while (eggs).
	 */
	static boolean timeSensitive(String id) {
		return TaskTiming.needsHostiles(id) || TaskTiming.needsNightToSleep(id) || TaskTiming.needsDay(id)
			|| TaskTiming.minMatchTicks(id) > 0;
	}

	/**
	 * Whether a task may fill this slot. Player tasks never: everyone is on a different task. Time-sensitive tasks
	 * only in the later part of the list, so there's time for night to fall, and only when Easy or Medium.
	 */
	static boolean allowedAt(String id, TaskDifficulty difficulty, int slot, int count) {
		if (TaskFactory.isPlayerTask(id)) {
			return false;
		}
		if (timeSensitive(id)) {
			return slot >= lateFrom(count) && difficulty != TaskDifficulty.HARD;
		}
		return true;
	}

	/** Seconds per task in a Gauntlet, used to judge how far away a biome task may be. */
	static int secondsPerTask(int minutes, int count) {
		return Math.max(60, minutes * 60 / Math.max(1, count));
	}

	/** "12:34", or "1:02:03" past an hour. */
	static String clock(long ticks) {
		long seconds = Math.max(0, (ticks + 19) / 20);
		long hours = seconds / 3600;
		long minutes = (seconds / 60) % 60;
		long secs = seconds % 60;
		return hours > 0 ? String.format("%d:%02d:%02d", hours, minutes, secs)
			: String.format("%d:%02d", minutes, secs);
	}

	/** Splits text into lines of at most {@code width} characters, breaking at spaces, over at most {@code max} lines. */
	static List<String> wrap(String text, int width, int max) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.trim().split("\\s+")) {
			if (line.length() > 0 && line.length() + 1 + word.length() > width) {
				lines.add(line.toString());
				line.setLength(0);
			}
			if (line.length() > 0) {
				line.append(' ');
			}
			line.append(word);
		}
		if (line.length() > 0) {
			lines.add(line.toString());
		}
		if (lines.size() > max) {
			List<String> kept = new ArrayList<>(lines.subList(0, max));
			String last = kept.get(max - 1);
			kept.set(max - 1, (last.length() > width - 3 ? last.substring(0, width - 3) : last) + "...");
			return kept;
		}
		return lines;
	}

	/** Warnings before the time limit runs out, in ticks left. */
	static final long[] TIME_WARNINGS = {10 * 60 * 20, 5 * 60 * 20, 60 * 20, 30 * 20};

	/** "10 minutes", "1 minute", "30 seconds". */
	static String warningText(long ticksLeft) {
		long seconds = ticksLeft / 20;
		if (seconds >= 60) {
			long minutes = seconds / 60;
			return minutes + (minutes == 1 ? " minute" : " minutes");
		}
		return seconds + " seconds";
	}
}
