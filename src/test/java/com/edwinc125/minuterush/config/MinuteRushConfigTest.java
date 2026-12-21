package com.edwinc125.minuterush.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class MinuteRushConfigTest {
	@Test
	void defaultsMatchTheGameRules() {
		assertEquals(10, MinuteRushConfig.DEFAULT.targetScore());
		assertEquals(60, MinuteRushConfig.DEFAULT.roundDurationSeconds());
		assertEquals(com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE, MinuteRushConfig.DEFAULT.difficulty());
		assertEquals(1500, MinuteRushConfig.DEFAULT.maxBorderSize());
	}

	@Test
	void rejectsNonPositiveSettings() {
		assertThrows(IllegalArgumentException.class, () -> new MinuteRushConfig(0, 60));
		assertThrows(IllegalArgumentException.class, () -> new MinuteRushConfig(10, 0));
	}

	@Test
	void summarizesTheSettingsThatWillBeUsedForTheMatch() {
		assertEquals("Match settings: difficulty progressive, PvP on, comeback help on, double point rounds on, points to win 10, time per round 60s.",
			MinuteRushConfig.DEFAULT.matchStartSummary());
		assertEquals("Match settings: difficulty hard, PvP off, comeback help off, double point rounds off, points to win 8, time per round 45s.",
			MinuteRushConfig.DEFAULT.withDifficulty(com.edwinc125.minuterush.task.MatchDifficulty.HARD)
				.withPvp(false).withComeback(false).withDoublePoints(false)
				.withTargetScore(8).withRoundDurationSeconds(45).matchStartSummary());
	}

	@Test
	void gauntletDefaultsAndProgressivePlaysAsMedium() {
		assertEquals(GameMode.MINUTE_RUSH, MinuteRushConfig.DEFAULT.mode());
		MinuteRushConfig gauntlet = MinuteRushConfig.DEFAULT.withMode(GameMode.GAUNTLET);
		assertEquals(10, gauntlet.gauntletTasks());
		assertEquals(30, gauntlet.gauntletMinutes());
		assertEquals(com.edwinc125.minuterush.task.MatchDifficulty.MEDIUM, gauntlet.effectiveDifficulty());
		assertEquals(com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE,
			MinuteRushConfig.DEFAULT.effectiveDifficulty());
		assertEquals("Match settings: Gauntlet, 12 tasks in order, time limit 20 minutes, difficulty medium (progressive isn't"
			+ " available in Gauntlet), PvP on.", gauntlet.withGauntletTasks(12).withGauntletMinutes(20)
			.matchStartSummary());
	}

	@Test
	void rejectsGauntletListsThatDontFitTheSidebar() {
		assertThrows(IllegalArgumentException.class, () -> MinuteRushConfig.DEFAULT.withGauntletTasks(4));
		assertThrows(IllegalArgumentException.class, () -> MinuteRushConfig.DEFAULT.withGauntletTasks(16));
		assertThrows(IllegalArgumentException.class, () -> MinuteRushConfig.DEFAULT.withGauntletMinutes(0));
	}

	@Test
	void parsesModes() {
		assertEquals(GameMode.GAUNTLET, GameMode.parse("Gauntlet"));
		assertEquals(GameMode.MINUTE_RUSH, GameMode.parse("minute-rush"));
		assertEquals(null, GameMode.parse("zen"));
	}

	@Test
	void timeAttackHasItsOwnTimeLimitAndKeepsProgressive() {
		MinuteRushConfig timeAttack = MinuteRushConfig.DEFAULT.withMode(GameMode.TIME_ATTACK);
		assertEquals(15, timeAttack.timeAttackMinutes());
		assertEquals(15, timeAttack.runMinutes());
		assertEquals(30, timeAttack.withMode(GameMode.GAUNTLET).runMinutes());
		assertEquals(com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE, timeAttack.effectiveDifficulty());
		assertEquals("Match settings: Time Attack, time limit 20 minutes, difficulty progressive, PvP on, comeback help"
			+ " on, bonus awards on.", timeAttack.withTimeAttackMinutes(20).matchStartSummary());
		assertEquals(GameMode.TIME_ATTACK, GameMode.parse("time-attack"));
	}

	@Test
	void rejectsTimeAttackLimitsOutOfRange() {
		assertThrows(IllegalArgumentException.class, () -> MinuteRushConfig.DEFAULT.withTimeAttackMinutes(4));
		assertThrows(IllegalArgumentException.class, () -> MinuteRushConfig.DEFAULT.withTimeAttackMinutes(61));
	}
}
