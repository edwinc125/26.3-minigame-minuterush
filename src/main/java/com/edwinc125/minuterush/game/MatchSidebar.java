package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.task.TaskDifficulty;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The lines of the Minute Rush sidebar during a match, in the same style as the Gauntlet and Time Attack ones: your
 * score and the clock, the task with what it's worth, then the live standings.
 */
final class MatchSidebar {
	enum Phase { PREPARING, BREAK, ROUND, OVER }

	/** What every viewer shares. {@code seconds} is the time left in the round, or until the next one. */
	record Match(Phase phase, int seconds, String task, TaskDifficulty difficulty, boolean doublePoints,
			int targetScore, Map<UUID, Integer> scores, Map<UUID, String> names) {}

	private MatchSidebar() {}

	/**
	 * @param viewer the player the sidebar is for; someone who isn't in the match has no score, streak or comeback lines
	 * @param streak the viewer's round wins in a row, or 0 for no streak worth showing
	 * @param comeback whether the viewer has comeback help this round
	 */
	static List<Component> lines(Match match, UUID viewer, int streak, boolean comeback) {
		List<Component> lines = new ArrayList<>();
		if (match.phase() == Phase.OVER) {
			lines.add(heading("Final standings:"));
			addStandings(lines, match);
			return lines;
		}
		if (match.scores().containsKey(viewer)) {
			lines.add(Component.literal("Score: ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
				.append(Component.literal(match.scores().get(viewer) + "/" + match.targetScore())
					.withStyle(ChatFormatting.WHITE)));
		}
		switch (match.phase()) {
			case ROUND -> lines.add(clock("Time left: ", match.seconds(), timeColor(match.seconds())));
			case BREAK -> lines.add(clock("Next round in: ", match.seconds(), ChatFormatting.WHITE));
			default -> lines.add(Component.literal("Preparing the arena...").withStyle(ChatFormatting.GRAY));
		}
		if (streak > 0) {
			lines.add(Component.literal("Win streak: ").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(String.valueOf(streak)).withStyle(ChatFormatting.WHITE)));
		}
		boolean round = match.phase() == Phase.ROUND;
		if (match.doublePoints()) {
			lines.add(Component.literal(round ? "Double points!" : "Double points next!")
				.withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		} else if (round && comeback) {
			lines.add(Component.literal("Comeback: double points").withStyle(ChatFormatting.GREEN));
		}
		if (round && match.task() != null) {
			lines.add(Component.literal("  "));
			lines.add(heading("Task (+" + RoundPoints.points(match.doublePoints(), comeback) + "):"));
			ChatFormatting color = match.difficulty() == null ? ChatFormatting.WHITE
				: MinuteRushGame.taskColor(match.difficulty());
			for (String line : GauntletRules.wrap(match.task(), GauntletRules.LINE_WIDTH, GauntletRules.TASK_LINES)) {
				lines.add(Component.literal(line).withStyle(color));
			}
		}
		lines.add(Component.literal(" "));
		lines.add(heading("Standings:"));
		addStandings(lines, match);
		return lines;
	}

	/** The round timer turns from white to yellow to red as time runs out, here and on the bossbar. */
	static ChatFormatting timeColor(int seconds) {
		return seconds <= 10 ? ChatFormatting.RED : seconds <= 20 ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
	}

	private static Component heading(String text) {
		return Component.literal(text).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	private static Component clock(String label, int seconds, ChatFormatting color) {
		return Component.literal(label).withStyle(ChatFormatting.GRAY)
			.append(Component.literal(GauntletRules.clock(seconds * 20L)).withStyle(color));
	}

	/** "1. Alex 7/10" for each player, best first and tied players by name; those that don't fit become "+N more". */
	private static void addStandings(List<Component> lines, Match match) {
		List<UUID> ranking = match.scores().keySet().stream()
			.sorted(Comparator.comparingInt((UUID id) -> -match.scores().get(id))
				.thenComparing(id -> match.names().getOrDefault(id, "?"), String.CASE_INSENSITIVE_ORDER)
				.thenComparing(Comparator.naturalOrder()))
			.toList();
		int room = GauntletRules.MAX_SIDEBAR_LINES - lines.size();
		int shown = ranking.size() > room ? room - 1 : ranking.size();
		for (UUID player : ranking.subList(0, shown)) {
			int place = Standings.rank(match.scores(), player);
			lines.add(Component.literal(place + ". ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(match.names().getOrDefault(player, "?") + " ")
					.withStyle(place == 1 ? ChatFormatting.GOLD : ChatFormatting.WHITE))
				.append(Component.literal(match.scores().get(player) + "/" + match.targetScore())
					.withStyle(ChatFormatting.AQUA)));
		}
		if (shown < ranking.size()) {
			lines.add(Component.literal("+" + (ranking.size() - shown) + " more").withStyle(ChatFormatting.GRAY));
		}
	}
}
