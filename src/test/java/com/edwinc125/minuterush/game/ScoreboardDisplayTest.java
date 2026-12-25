package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ScoreboardDisplayTest {
	@Test
	void removesPlayersWhoAreNoLongerListed() {
		List<String> reset = ScoreboardDisplay.entriesToReset(
			List.of("Alice", "Bob"), Set.of("Alice"));
		assertEquals(List.of("Bob"), reset);
	}

	@Test
	void keepsListedPlayers() {
		List<String> reset = ScoreboardDisplay.entriesToReset(
			List.of("Alice", "Bob"), Set.of("Alice", "Bob"));
		assertTrue(reset.isEmpty());
	}

	@Test
	void lobbyListsTheModesSettingsThenABlankLine() {
		var config = com.edwinc125.minuterush.config.MinuteRushConfig.DEFAULT;
		List<String> entries = ScoreboardDisplay.lobbySettingEntries(config);
		assertEquals("§7Points to win: §f" + config.targetScore(), entries.get(2));
		assertEquals("§r", entries.get(entries.size() - 1));
		assertEquals(Set.copyOf(entries).size(), entries.size());
	}
}
