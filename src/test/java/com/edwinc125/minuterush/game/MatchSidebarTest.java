package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.edwinc125.minuterush.game.MatchSidebar.Phase;
import com.edwinc125.minuterush.task.TaskDifficulty;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class MatchSidebarTest {
	private static final UUID ALEX = new UUID(0, 1);
	private static final UUID BEN = new UUID(0, 2);
	private static final UUID CARA = new UUID(0, 3);
	private static final UUID WATCHER = new UUID(0, 9);

	private static MatchSidebar.Match match(Phase phase, boolean doublePoints) {
		return new MatchSidebar.Match(phase, 42, "Collect 8 oak logs", TaskDifficulty.EASY, doublePoints, 10,
			Map.of(ALEX, 3, BEN, 7, CARA, 3), Map.of(ALEX, "Alex", BEN, "Ben", CARA, "Cara"));
	}

	private static List<String> text(MatchSidebar.Match match, UUID viewer, int streak, boolean comeback) {
		return MatchSidebar.lines(match, viewer, streak, comeback).stream().map(Component::getString).toList();
	}

	@Test
	void showsScoreClockTaskAndSortedStandings() {
		assertEquals(List.of("Score: 3/10", "Time left: 0:42", "  ", "Task (+1):", "Collect 8 oak logs", " ",
			"Standings:", "1. Ben 7/10", "2. Alex 3/10", "2. Cara 3/10"), text(match(Phase.ROUND, false), ALEX, 0, false));
	}

	@Test
	void showsStreakAndDoublePoints() {
		assertEquals(List.of("Score: 7/10", "Time left: 0:42", "Win streak: 4", "Double points!", "  ", "Task (+2):"),
			text(match(Phase.ROUND, true), BEN, 4, false).subList(0, 6));
	}

	@Test
	void comebackHelpIsWorthTwoPoints() {
		assertEquals(List.of("Comeback: double points", "  ", "Task (+2):"),
			text(match(Phase.ROUND, false), ALEX, 0, true).subList(2, 5));
	}

	@Test
	void theBreakKeepsTheTaskHidden() {
		List<String> lines = text(match(Phase.BREAK, true), ALEX, 0, false);
		assertEquals(List.of("Score: 3/10", "Next round in: 0:42", "Double points next!", " ", "Standings:"),
			lines.subList(0, 5));
		assertFalse(lines.contains("Collect 8 oak logs"));
	}

	@Test
	void spectatorsHaveNoScoreLine() {
		assertEquals("Time left: 0:42", text(match(Phase.ROUND, false), WATCHER, 0, false).get(0));
	}

	@Test
	void theMatchEndShowsOnlyTheFinalStandings() {
		assertEquals(List.of("Final standings:", "1. Ben 7/10", "2. Alex 3/10", "2. Cara 3/10"),
			text(match(Phase.OVER, false), ALEX, 0, false));
	}

	@Test
	void foldsPlayersWhoDoNotFit() {
		Map<UUID, Integer> scores = new HashMap<>();
		for (int i = 0; i < 20; i++) {
			scores.put(new UUID(0, i), i);
		}
		List<String> lines = text(new MatchSidebar.Match(Phase.ROUND, 5, "Jump", TaskDifficulty.SIMPLE, false, 30,
			scores, Map.of()), ALEX, 0, false);
		assertEquals(GauntletRules.MAX_SIDEBAR_LINES, lines.size());
		assertEquals("+13 more", lines.get(lines.size() - 1));
	}

	@Test
	void theClockWarnsAsTimeRunsOut() {
		assertEquals(ChatFormatting.WHITE, MatchSidebar.timeColor(21));
		assertEquals(ChatFormatting.YELLOW, MatchSidebar.timeColor(20));
		assertEquals(ChatFormatting.RED, MatchSidebar.timeColor(10));
	}
}
