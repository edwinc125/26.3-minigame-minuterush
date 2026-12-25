package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The tasks one match has had, by {@link TaskVariety#key}, so that none comes up twice. */
public final class TaskHistory {
	private final Set<String> completed = new HashSet<>();
	private final List<String> selected = new ArrayList<>();
	private final Set<String> shown = new HashSet<>();

	public void selected(String id) {
		selected.add(id);
		shown.add(TaskVariety.key(id));
	}

	public void completed(String id) {
		completed.add(TaskVariety.key(id));
	}

	/** Keys of the tasks someone completed. */
	public Set<String> completed() {
		return Set.copyOf(completed);
	}

	/** Keys of every task this match has had, including skipped and timed-out ones. */
	public Set<String> shown() {
		return Set.copyOf(shown);
	}

	/** How much a task resembles the last few (see {@link TaskVariety#clash}). */
	public int clash(String id) {
		return TaskVariety.clash(id, selected, selected.size());
	}

	public void clear() {
		completed.clear();
		selected.clear();
		shown.clear();
	}
}
