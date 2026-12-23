package com.edwinc125.minuterush.task;

/**
 * How far a player is through a counted task, e.g. 3 of 8 oak logs. {@code done} never reaches {@code total} here: the
 * task is complete by then, and its own check decides that.
 */
public record TaskProgress(int done, int total, String unit) {
	/** Null when there is nothing worth showing (a task done in one go). */
	public static TaskProgress of(double done, int total, String unit) {
		if (total < 2) {
			return null;
		}
		return new TaskProgress((int) Math.floor(Math.max(0, Math.min(total, done))), total, unit);
	}

	/** "3/8", for the sidebar. */
	public String count() {
		return done + "/" + total;
	}

	/** "3/8 oak logs", for the action bar. */
	public String text() {
		return count() + " " + unit;
	}
}
