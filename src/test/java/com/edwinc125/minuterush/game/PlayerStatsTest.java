package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.edwinc125.minuterush.config.GameMode;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class PlayerStatsTest {
	private static final UUID ALEX = new UUID(0, 1);
	private static final UUID BO = new UUID(0, 2);
	private static final RecordCategory GAUNTLET = RecordCategory.of(MinuteRushConfig.DEFAULT.withMode(GameMode.GAUNTLET));
	private static final RecordCategory TIME_ATTACK =
		RecordCategory.of(MinuteRushConfig.DEFAULT.withMode(GameMode.TIME_ATTACK));

	@Test
	void aFasterGauntletAndAHigherScoreAreBetter() {
		PlayerStats stats = new PlayerStats();
		assertTrue(stats.runFinished(GAUNTLET, ALEX, "Alex", 6000).serverRecord());
		assertFalse(stats.runFinished(GAUNTLET, ALEX, "Alex", 7000).personalBest());
		PlayerStats.Outcome slower = stats.runFinished(GAUNTLET, BO, "Bo", 6500);
		assertTrue(slower.personalBest());
		assertFalse(slower.serverRecord());
		PlayerStats.Outcome record = stats.runFinished(GAUNTLET, BO, "Bo", 5000);
		assertTrue(record.serverRecord());
		assertEquals("Alex", record.previous().name());
		assertEquals("Bo", stats.record(GAUNTLET).name());

		stats.runFinished(TIME_ATTACK, ALEX, "Alex", 20);
		assertTrue(stats.runFinished(TIME_ATTACK, BO, "Bo", 21).serverRecord());
		assertFalse(stats.runFinished(TIME_ATTACK, ALEX, "Alex", 21).serverRecord(), "a tie is no new record");
	}

	@Test
	void runsWithDifferentSettingsHaveSeparateRecords() {
		MinuteRushConfig config = MinuteRushConfig.DEFAULT.withMode(GameMode.GAUNTLET);
		for (MinuteRushConfig other : List.of(config.withGauntletTasks(5), config.withGauntletAnyOrder(true),
				config.withDifficulty(com.edwinc125.minuterush.task.MatchDifficulty.HARD))) {
			assertNotEquals(GAUNTLET.id(), RecordCategory.of(other).id());
		}
		assertEquals("Gauntlet, 10 tasks, Medium, in order", GAUNTLET.label());
		assertNull(RecordCategory.of(MinuteRushConfig.DEFAULT), "Minute Rush only counts wins");
	}

	@Test
	void countsMatchesAndWinsByMode() {
		PlayerStats stats = new PlayerStats();
		stats.matchFinished(GameMode.MINUTE_RUSH, Map.of(ALEX, "Alex", BO, "Bo"), List.of(ALEX));
		stats.matchFinished(GameMode.GAUNTLET, Map.of(ALEX, "Alex", BO, "Bo"), List.of(ALEX, BO));
		assertEquals(1, stats.of(ALEX).won(GameMode.MINUTE_RUSH));
		assertEquals(1, stats.of(BO).played(GameMode.MINUTE_RUSH));
		assertEquals(0, stats.of(BO).won(GameMode.MINUTE_RUSH));
		assertEquals(List.of("Alex", "Bo"), stats.mostWins(10).stream().map(PlayerStats.Entry::name).toList());
	}

	@Test
	void statsSurviveSerialization() {
		PlayerStats stats = new PlayerStats();
		stats.matchFinished(GameMode.GAUNTLET, Map.of(ALEX, "Alex", BO, "Bo"), List.of(BO));
		stats.runFinished(GAUNTLET, BO, "Bo", 5000);
		var saved = PlayerStats.CODEC.encodeStart(JsonOps.INSTANCE, stats).getOrThrow();
		PlayerStats restored = PlayerStats.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
		assertEquals(stats.of(ALEX), restored.of(ALEX));
		assertEquals(stats.of(BO), restored.of(BO));
		assertEquals(List.of(GAUNTLET), restored.categories());
	}

	@Test
	void theBookShowsTheRecordAndYourOwnBest() {
		PlayerStats stats = new PlayerStats();
		stats.runFinished(GAUNTLET, ALEX, "Alex", 20 * 754);
		stats.runFinished(GAUNTLET, BO, "Bo", 20 * 800);
		List<Component> pages = StatsBook.pages(stats, BO);
		assertEquals(3, pages.size());
		assertTrue(pages.get(2).getString().contains("Alex: 12:34"), pages.get(2).getString());
		assertTrue(pages.get(2).getString().contains("You: 13:20"), pages.get(2).getString());
		assertFalse(StatsBook.pages(stats, ALEX).get(2).getString().contains("You:"));
	}
}
