package com.edwinc125.minuterush.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Where each player is in a Gauntlet: the same list of tasks for everyone, worked through in order at each player's
 * own pace. Tasks are numbered from 0. A skipped task moves to the end of that player's list; it still has to be done.
 */
public final class GauntletProgress {
	private final int taskCount;
	private final Map<UUID, Run> runs = new LinkedHashMap<>();

	private static final class Run {
		final Deque<Integer> queue = new ArrayDeque<>();
		final Set<Integer> done = new LinkedHashSet<>();
		/** When the player last completed a task; ties on task count go to whoever got there first. */
		long lastCompletionTick;
		/** When the current task became current. */
		long currentSinceTick;
	}

	public GauntletProgress(int taskCount) {
		if (taskCount < 1) {
			throw new IllegalArgumentException("A Gauntlet needs at least one task");
		}
		this.taskCount = taskCount;
	}

	public int taskCount() {
		return taskCount;
	}

	/** Adds a player at the start of the list; does nothing if they already have a run. */
	public void join(UUID player, long now) {
		runs.computeIfAbsent(player, id -> {
			Run run = new Run();
			for (int i = 0; i < taskCount; i++) {
				run.queue.add(i);
			}
			run.currentSinceTick = now;
			return run;
		});
	}

	public Set<UUID> players() {
		return runs.keySet();
	}

	/** The task the player is on, or -1 when they have finished (or aren't in the Gauntlet). */
	public int current(UUID player) {
		Run run = runs.get(player);
		return run == null || run.queue.isEmpty() ? -1 : run.queue.peekFirst();
	}

	/** The player's current task number as shown, 1 for the first: tasks done + 1. */
	public int position(UUID player) {
		return done(player) + 1;
	}

	public int done(UUID player) {
		Run run = runs.get(player);
		return run == null ? 0 : run.done.size();
	}

	public boolean hasDone(UUID player, int task) {
		Run run = runs.get(player);
		return run != null && run.done.contains(task);
	}

	public boolean finished(UUID player) {
		Run run = runs.get(player);
		return run != null && run.queue.isEmpty();
	}

	/** Completes the player's current task. Returns false if they had none. */
	public boolean completeCurrent(UUID player, long now) {
		Run run = runs.get(player);
		if (run == null || run.queue.isEmpty()) {
			return false;
		}
		run.done.add(run.queue.removeFirst());
		run.lastCompletionTick = now;
		run.currentSinceTick = now;
		return true;
	}

	/** The tasks the player still has to do, in list order (any order) or in the order they come (in order). */
	public List<Integer> remaining(UUID player) {
		Run run = runs.get(player);
		return run == null ? List.of() : List.copyOf(run.queue);
	}

	/** Completes any one of the player's remaining tasks (any order). Returns false if it wasn't remaining. */
	public boolean complete(UUID player, int task, long now) {
		Run run = runs.get(player);
		if (run == null || !run.queue.remove(task)) {
			return false;
		}
		run.done.add(task);
		run.lastCompletionTick = now;
		run.currentSinceTick = now;
		return true;
	}

	/** Moves the current task to the end of the player's list. Refused when it is the only task left. */
	public boolean skip(UUID player, long now) {
		Run run = runs.get(player);
		if (run == null || run.queue.size() < 2) {
			return false;
		}
		run.queue.addLast(run.queue.removeFirst());
		run.currentSinceTick = now;
		return true;
	}

	/** Restarts the clock on the current task, e.g. after it was replaced with a new one. */
	public void restartCurrent(UUID player, long now) {
		Run run = runs.get(player);
		if (run != null) {
			run.currentSinceTick = now;
		}
	}

	public long ticksOnCurrent(UUID player, long now) {
		Run run = runs.get(player);
		return run == null ? 0 : now - run.currentSinceTick;
	}

	public long lastCompletionTick(UUID player) {
		Run run = runs.get(player);
		return run == null ? 0 : run.lastCompletionTick;
	}

	/** Players best first: most tasks done, then whoever reached that count first. */
	public List<UUID> ranking() {
		List<UUID> players = new ArrayList<>(runs.keySet());
		players.sort(order());
		return players;
	}

	/** 1 + the number of players strictly ahead, so players level on tasks and time share a place. */
	public int place(UUID player) {
		Comparator<UUID> order = order();
		int place = 1;
		for (UUID other : runs.keySet()) {
			if (order.compare(other, player) < 0) {
				place++;
			}
		}
		return place;
	}

	/** Everyone sharing first place, or nobody when no task has been done yet. */
	public List<UUID> leaders() {
		List<UUID> leaders = new ArrayList<>();
		for (UUID player : ranking()) {
			if (place(player) == 1 && done(player) > 0) {
				leaders.add(player);
			}
		}
		return leaders;
	}

	private Comparator<UUID> order() {
		return Comparator.<UUID>comparingInt(id -> -done(id))
			.thenComparingLong(id -> done(id) == 0 ? 0 : lastCompletionTick(id));
	}
}
