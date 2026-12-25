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

	/** Time Attack: the list starts this long and grows by {@link #TIME_ATTACK_GROW_BY} once anyone gets within
	 * {@link #TIME_ATTACK_GROW_WITHIN} tasks of its end. */
	static final int TIME_ATTACK_START_TASKS = 20;
	static final int TIME_ATTACK_GROW_BY = 10;
	static final int TIME_ATTACK_GROW_WITHIN = 5;
	/** Time Attack's easy start is a little longer, since nobody has to finish the list. */
	static final int TIME_ATTACK_EASY_START_TASKS = 3;
	/** Time-sensitive tasks (night, mobs) only from this slot in Time Attack. */
	static final int TIME_ATTACK_LATE_FROM = 6;
	/** Skips in a row from which each one costs a point (the 4th onward). */
	static final int SKIP_COST_FROM = 3;
	/** Comeback help in Time Attack: players this many points behind the leader get Speed and Haste. */
	static final int TIME_ATTACK_COMEBACK_GAP = 5;
	/** Progressive Time Attack: Easy mix up to this slot, Medium up to {@link #PROGRESSIVE_HARD_FROM}, then Hard. */
	static final int PROGRESSIVE_MEDIUM_FROM = 8;
	static final int PROGRESSIVE_HARD_FROM = 15;

	private GauntletRules() {}

	/** The tiers to try for a replacement: the old task's own, then one lower. */
	static List<DifficultyMix.Tier> replacementTiers(DifficultyMix.Tier tier) {
		return switch (tier) {
			case HARD -> List.of(DifficultyMix.Tier.HARD, DifficultyMix.Tier.MEDIUM);
			case MEDIUM -> List.of(DifficultyMix.Tier.MEDIUM, DifficultyMix.Tier.SIMPLE_OR_EASY);
			case SIMPLE_OR_EASY -> List.of(DifficultyMix.Tier.SIMPLE_OR_EASY);
		};
	}

	/**
	 * Time Attack: how long a player must be on a task before skipping it. Simple and Easy 20 s, Medium 30 s, Hard 40 s,
	 * plus 20 s for the 2nd and 3rd skip in a row and 40 s from the 4th. {@code inARow} = skips in a row before this one.
	 */
	static int timeAttackSkipTicks(TaskDifficulty difficulty, int inARow) {
		int base = switch (difficulty) {
			case SIMPLE, EASY -> 20;
			case MEDIUM -> 30;
			case HARD -> 40;
		};
		int extra = inARow <= 0 ? 0 : inARow < SKIP_COST_FROM ? 20 : 40;
		return (base + extra) * 20;
	}

	/** Time Attack: the points a skip costs, 1 from the 4th skip in a row, else 0. */
	static int skipCost(int inARow) {
		return inARow >= SKIP_COST_FROM ? 1 : 0;
	}

	/** Time Attack Hard streak bonus: the 2nd Hard task in a streak +1, the 3rd and later +2. */
	static int streakBonus(int streak) {
		return streak >= 3 ? 2 : streak == 2 ? 1 : 0;
	}

	/** Time Attack points for a task: Simple and Easy 1, Medium 2, Hard 3. */
	static int points(TaskDifficulty difficulty) {
		return switch (difficulty) {
			case SIMPLE, EASY -> 1;
			case MEDIUM -> 2;
			case HARD -> 3;
		};
	}

	/**
	 * The mix for Time Attack slot {@code slot}: Simple or Easy for the easy start, then the match difficulty's mix.
	 * Progressive goes by slot, so each player's tasks get harder the further they get.
	 */
	static DifficultyMix timeAttackMix(int slot, MatchDifficulty difficulty) {
		if (slot < TIME_ATTACK_EASY_START_TASKS) {
			return DifficultyMix.WARM_UP;
		}
		return phase(slot, difficulty).mix();
	}

	/** The difficulty Time Attack slot {@code slot} plays at: the match difficulty, or progressive's phase there. */
	static MatchDifficulty phase(int slot, MatchDifficulty difficulty) {
		if (difficulty != MatchDifficulty.PROGRESSIVE) {
			return difficulty;
		}
		return slot < PROGRESSIVE_MEDIUM_FROM ? MatchDifficulty.EASY
			: slot < PROGRESSIVE_HARD_FROM ? MatchDifficulty.MEDIUM : MatchDifficulty.HARD;
	}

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
		return allowedFrom(id, difficulty, slot, lateFrom(count));
	}

	/** As {@link #allowedAt}, with time-sensitive tasks allowed from slot {@code lateFrom}. */
	static boolean allowedFrom(String id, TaskDifficulty difficulty, int slot, int lateFrom) {
		if (TaskFactory.isPlayerTask(id)) {
			return false;
		}
		if (timeSensitive(id)) {
			return slot >= lateFrom && difficulty != TaskDifficulty.HARD;
		}
		return true;
	}

	/** Match time when players are expected to reach a slot: about 45 s a task in Time Attack, up to 2 min in a Gauntlet. */
	static long expectedTicks(int slot, boolean timeAttack, int minutes, int count) {
		int seconds = timeAttack ? 45 : Math.min(120, secondsPerTask(minutes, count));
		return slot * seconds * 20L;
	}

	/**
	 * Whether it should be the right time of day for a task: when players reach its slot, or at some point in the match
	 * if they can do the tasks in any order. {@code startTime} is the time of day when the match starts.
	 */
	static boolean fitsClock(String id, int slot, boolean timeAttack, boolean anyOrder, int minutes, int count,
			long startTime) {
		long from = startTime + (anyOrder ? 0 : expectedTicks(slot, timeAttack, minutes, count));
		long to = anyOrder ? startTime + minutes * 60L * 20L : from;
		for (long time = from; time <= to; time += 60 * 20) {
			if (TaskTiming.fitsTimeOfDay(id, time, false, 60 * 20)) {
				return true;
			}
		}
		return false;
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
