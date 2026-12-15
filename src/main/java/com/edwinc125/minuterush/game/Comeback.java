package com.edwinc125.minuterush.game;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Comeback help: when the player(s) in last place are {@link #GAP} or more points behind the next-lowest score, they
 * get Speed and Haste for the round and score double points if they win it. Can be turned off in the settings book.
 */
public final class Comeback {
	/** How far the last player(s) must be behind the second-last score before they get help. */
	public static final int GAP = 3;

	private Comeback() {}

	/**
	 * The players who get comeback help this round.
	 *
	 * @param scores the score of every match participant, online or not
	 * @return the players tied for last place, if the next-lowest score is at least {@link #GAP} ahead; otherwise
	 *     nobody (including when everyone is tied)
	 */
	public static Set<UUID> trailing(Map<UUID, Integer> scores) {
		if (scores.size() < 2) {
			return Set.of();
		}
		int lowest = scores.values().stream().mapToInt(Integer::intValue).min().orElse(0);
		int secondLowest = scores.values().stream().mapToInt(Integer::intValue).filter(score -> score > lowest)
			.min().orElse(lowest);
		if (secondLowest - lowest < GAP) {
			return Set.of();
		}
		return scores.entrySet().stream().filter(entry -> entry.getValue() == lowest).map(Map.Entry::getKey)
			.collect(Collectors.toUnmodifiableSet());
	}
}
