package com.edwinc125.minuterush.game;

import java.util.List;
import java.util.UUID;

/**
 * Tracks the current round-win streak. Only won rounds count: a round that times out or is skipped neither extends
 * nor breaks the streak. When several players finish on the same tick, the streak continues if its holder is one of
 * them; otherwise it is broken and nobody holds one until the next single winner.
 */
public final class WinStreak {
	/** Streaks are announced from this many wins in a row. */
	public static final int ANNOUNCE_FROM = 3;

	private UUID holder;
	private int count;

	/**
	 * @param holder the player now on a streak, or null
	 * @param count their wins in a row (0 when holder is null)
	 * @param broken the player whose streak of at least {@link #ANNOUNCE_FROM} just ended, or null
	 * @param brokenCount how long that streak was
	 */
	public record Update(UUID holder, int count, UUID broken, int brokenCount) {
		/** Whether the current streak is long enough to announce (and, with PvP on, to make its holder glow). */
		public boolean notable() {
			return holder != null && count >= ANNOUNCE_FROM;
		}
	}

	public Update roundWon(List<UUID> winners) {
		if (holder != null && winners.contains(holder)) {
			count++;
			return new Update(holder, count, null, 0);
		}
		UUID broken = holder != null && count >= ANNOUNCE_FROM ? holder : null;
		int brokenCount = broken == null ? 0 : count;
		holder = winners.size() == 1 ? winners.get(0) : null;
		count = holder == null ? 0 : 1;
		return new Update(holder, count, broken, brokenCount);
	}

	public UUID holder() {
		return holder;
	}

	public int count() {
		return count;
	}

	/** Whether {@code player} holds a streak of at least {@link #ANNOUNCE_FROM} wins. */
	public boolean isNotable(UUID player) {
		return holder != null && holder.equals(player) && count >= ANNOUNCE_FROM;
	}

	public void clear() {
		holder = null;
		count = 0;
	}
}
