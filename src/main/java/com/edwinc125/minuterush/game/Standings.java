package com.edwinc125.minuterush.game;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The action bar line from discussion #23, for players who can't see the sidebar:
 * {@code Leader: Alex - 7 | Your score: 3 - 2nd/4}, plus the current win streak when there is one worth announcing.
 */
public final class Standings {
	/** More players than this tied for the lead are shown as a count, e.g. "4 players". */
	static final int MAX_LEADER_NAMES = 2;

	private Standings() {}

	/**
	 * @param scores every match participant's score, online or not
	 * @param names display names by player; players with no name are shown as "?"
	 * @param viewer the player the line is for, who must be in {@code scores}
	 * @param streakText e.g. "Alex 3-win streak", or null for none
	 */
	public static String actionBar(Map<UUID, Integer> scores, Map<UUID, String> names, UUID viewer,
			String streakText) {
		Line line = line(scores, names, viewer);
		String text = "Leader: " + line.leader() + " - " + line.top()
			+ " | Your score: " + line.own() + " - " + ordinal(line.rank()) + "/" + line.players();
		return streakText == null ? text : text + " | " + streakText;
	}

	/** The parts of the line, for building a coloured version of it. */
	public record Line(String leader, int top, int own, int rank, int players) {}

	public static Line line(Map<UUID, Integer> scores, Map<UUID, String> names, UUID viewer) {
		int top = scores.values().stream().mapToInt(Integer::intValue).max().orElse(0);
		List<String> leaders = scores.entrySet().stream()
			.filter(entry -> entry.getValue() == top)
			.map(entry -> names.getOrDefault(entry.getKey(), "?"))
			.sorted(String.CASE_INSENSITIVE_ORDER)
			.toList();
		String leader = leaders.isEmpty() ? "-" : leaders.size() > MAX_LEADER_NAMES ? leaders.size() + " players"
			: WinnerNames.join(leaders);
		return new Line(leader, top, scores.getOrDefault(viewer, 0), rank(scores, viewer), scores.size());
	}

	/** 1 + the number of players with a strictly higher score, so tied players share a place. */
	public static int rank(Map<UUID, Integer> scores, UUID viewer) {
		int own = scores.getOrDefault(viewer, 0);
		return 1 + (int) scores.values().stream().filter(score -> score > own).count();
	}

	public static String ordinal(int n) {
		int lastTwo = n % 100;
		if (lastTwo >= 11 && lastTwo <= 13) {
			return n + "th";
		}
		return n + switch (n % 10) {
			case 1 -> "st";
			case 2 -> "nd";
			case 3 -> "rd";
			default -> "th";
		};
	}
}
