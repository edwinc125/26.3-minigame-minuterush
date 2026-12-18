package com.edwinc125.minuterush.game;

/**
 * Tells real-paced server ticks from catch-up ticks. After a lag spike the server runs the ticks it missed back to
 * back, with no wait between them, so anything counted in ticks (like the start countdown) races through while
 * players are still frozen on the spike. Feed this the wall clock once per server tick: a tick counts as on pace
 * when a normal amount of real time passed since the one before.
 */
public final class TickPacer {
	/** A tick that started sooner than this after the one before is a catch-up tick. Normal ticks are 50 ms apart. */
	static final long MIN_PACED_NANOS = 30_000_000L;
	/** A tick that started later than this after the one before followed a lag spike. */
	static final long MAX_STEADY_NANOS = 150_000_000L;

	private long lastTickNanos = Long.MIN_VALUE;
	private boolean onPace;
	private int steadyTicks;

	/** Records that a server tick started at {@code nanos} (from {@link System#nanoTime()}). */
	public void tick(long nanos) {
		if (lastTickNanos == Long.MIN_VALUE) {
			onPace = true;
			steadyTicks = 0;
		} else {
			long gap = nanos - lastTickNanos;
			onPace = gap >= MIN_PACED_NANOS;
			if (onPace && gap <= MAX_STEADY_NANOS) {
				steadyTicks++;
			} else {
				steadyTicks = 0;
			}
		}
		lastTickNanos = nanos;
	}

	/** Whether the latest tick came a normal amount of real time after the one before, rather than in a catch-up burst. */
	public boolean onPace() {
		return onPace;
	}

	/** How many ticks in a row have run at a normal pace, with no lag spike and no catch-up burst. */
	public int steadyTicks() {
		return steadyTicks;
	}
}
