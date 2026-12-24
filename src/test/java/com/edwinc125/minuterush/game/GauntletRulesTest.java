package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.edwinc125.minuterush.task.DifficultyMix;
import com.edwinc125.minuterush.task.MatchDifficulty;
import com.edwinc125.minuterush.task.TaskDifficulty;
import java.util.List;
import org.junit.jupiter.api.Test;

class GauntletRulesTest {
	@Test
	void theFirstTwoSlotsAreSimpleOrEasy() {
		assertEquals(DifficultyMix.WARM_UP, GauntletRules.mix(0, MatchDifficulty.HARD));
		assertEquals(DifficultyMix.WARM_UP, GauntletRules.mix(1, MatchDifficulty.HARD));
		assertEquals(MatchDifficulty.HARD.mix(), GauntletRules.mix(2, MatchDifficulty.HARD));
	}

	@Test
	void playerTasksNeverFitAGauntlet() {
		assertFalse(GauntletRules.allowedAt("hit-player", TaskDifficulty.SIMPLE, 5, 10));
		assertFalse(GauntletRules.allowedAt("quickfire-near-player", TaskDifficulty.SIMPLE, 5, 10));
	}

	@Test
	void nightTasksOnlyComeLaterAndNeverHard() {
		assertFalse(GauntletRules.allowedAt("kill-zombie", TaskDifficulty.EASY, 2, 10));
		assertTrue(GauntletRules.allowedAt("kill-zombie", TaskDifficulty.EASY, 5, 10));
		assertTrue(GauntletRules.allowedAt("death-medium-enderman", TaskDifficulty.MEDIUM, 9, 10));
		assertFalse(GauntletRules.allowedAt("basic:ender-pearl:collect", TaskDifficulty.HARD, 9, 10));
		assertFalse(GauntletRules.allowedAt("throw-egg", TaskDifficulty.EASY, 0, 10));
		assertTrue(GauntletRules.allowedAt("throw-egg", TaskDifficulty.EASY, 7, 10));
	}

	@Test
	void nightTasksWaitForTheSlotsPlayersReachAtNight() {
		// Time Attack from morning (1000): about 45 s a task, so night comes after slot 13 and ends by slot 25.
		assertFalse(GauntletRules.fitsClock("hit-zombie", 8, true, false, 15, 20, 1000));
		assertTrue(GauntletRules.fitsClock("hit-zombie", 15, true, false, 15, 20, 1000));
		assertFalse(GauntletRules.fitsClock("hit-zombie", 26, true, false, 15, 20, 1000));
		assertTrue(GauntletRules.fitsClock("walk-25", 8, true, false, 15, 20, 1000));
		// Gauntlet in order: up to 2 min a task. In any order night only has to come before the time limit.
		assertFalse(GauntletRules.fitsClock("hit-zombie", 4, false, false, 30, 10, 1000));
		assertTrue(GauntletRules.fitsClock("hit-zombie", 6, false, false, 30, 10, 1000));
		assertTrue(GauntletRules.fitsClock("hit-zombie", 0, false, true, 30, 10, 1000));
		assertFalse(GauntletRules.fitsClock("hit-zombie", 9, false, true, 5, 10, 1000));
	}

	@Test
	void otherTasksGoAnywhere() {
		assertTrue(GauntletRules.allowedAt("reach-y-0", TaskDifficulty.MEDIUM, 2, 10));
		assertTrue(GauntletRules.allowedAt("death-easy-fall", TaskDifficulty.SIMPLE, 0, 10));
	}

	@Test
	void theLaterPartStartsHalfway() {
		assertEquals(5, GauntletRules.lateFrom(10));
		assertEquals(3, GauntletRules.lateFrom(5));
	}

	@Test
	void clocksShowMinutesAndSeconds() {
		assertEquals("0:00", GauntletRules.clock(0));
		assertEquals("1:05", GauntletRules.clock(65 * 20));
		assertEquals("30:00", GauntletRules.clock(30 * 60 * 20));
		assertEquals("1:00:01", GauntletRules.clock(3601 * 20));
	}

	@Test
	void longTasksWrapOverAtMostThreeLines() {
		assertEquals(List.of("Craft 4 ladders"), GauntletRules.wrap("Craft 4 ladders", 28, 3));
		assertEquals(List.of("Which mob drops the most", "experience when killed?"),
			GauntletRules.wrap("Which mob drops the most experience when killed?", 28, 3));
		List<String> capped = GauntletRules.wrap("one two three four five six seven eight nine ten eleven", 10, 3);
		assertEquals(3, capped.size());
		assertTrue(capped.get(2).endsWith("..."), capped.toString());
	}

	@Test
	void warningsSayMinutesOrSeconds() {
		assertEquals("10 minutes", GauntletRules.warningText(10 * 60 * 20));
		assertEquals("1 minute", GauntletRules.warningText(60 * 20));
		assertEquals("30 seconds", GauntletRules.warningText(30 * 20));
	}

	@Test
	void timeAttackScoresByDifficulty() {
		assertEquals(1, GauntletRules.points(TaskDifficulty.SIMPLE));
		assertEquals(1, GauntletRules.points(TaskDifficulty.EASY));
		assertEquals(2, GauntletRules.points(TaskDifficulty.MEDIUM));
		assertEquals(3, GauntletRules.points(TaskDifficulty.HARD));
	}

	@Test
	void timeAttackStartsEasyAndProgressiveGoesBySlot() {
		for (int slot = 0; slot < 3; slot++) {
			assertEquals(DifficultyMix.WARM_UP, GauntletRules.timeAttackMix(slot, MatchDifficulty.HARD));
		}
		assertEquals(MatchDifficulty.HARD.mix(), GauntletRules.timeAttackMix(3, MatchDifficulty.HARD));
		assertEquals(MatchDifficulty.EASY.mix(), GauntletRules.timeAttackMix(3, MatchDifficulty.PROGRESSIVE));
		assertEquals(MatchDifficulty.MEDIUM.mix(), GauntletRules.timeAttackMix(8, MatchDifficulty.PROGRESSIVE));
		assertEquals(MatchDifficulty.HARD.mix(), GauntletRules.timeAttackMix(15, MatchDifficulty.PROGRESSIVE));
		assertEquals(MatchDifficulty.MEDIUM, GauntletRules.phase(40, MatchDifficulty.MEDIUM));
	}

	@Test
	void timeAttackKeepsNightTasksAfterTheStart() {
		assertFalse(GauntletRules.allowedFrom("kill-zombie", TaskDifficulty.EASY, 5, GauntletRules.TIME_ATTACK_LATE_FROM));
		assertTrue(GauntletRules.allowedFrom("kill-zombie", TaskDifficulty.EASY, 6, GauntletRules.TIME_ATTACK_LATE_FROM));
		assertFalse(GauntletRules.allowedFrom("hit-player", TaskDifficulty.SIMPLE, 30, GauntletRules.TIME_ATTACK_LATE_FROM));
	}

	@Test
	void replacementsKeepTheTierOrGoOneLower() {
		assertEquals(List.of(DifficultyMix.Tier.HARD, DifficultyMix.Tier.MEDIUM),
			GauntletRules.replacementTiers(DifficultyMix.Tier.HARD));
		assertEquals(List.of(DifficultyMix.Tier.SIMPLE_OR_EASY),
			GauntletRules.replacementTiers(DifficultyMix.Tier.SIMPLE_OR_EASY));
	}

	@Test
	void timeAttackSkipWaitsGrowWithDifficultyAndSkipsInARow() {
		assertEquals(20 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.SIMPLE, 0));
		assertEquals(30 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.MEDIUM, 0));
		assertEquals(40 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.HARD, 0));
		assertEquals(40 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.EASY, 1));
		assertEquals(40 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.EASY, 2));
		assertEquals(80 * 20, GauntletRules.timeAttackSkipTicks(TaskDifficulty.HARD, 3));
		assertEquals(0, GauntletRules.skipCost(2));
		assertEquals(1, GauntletRules.skipCost(3));
	}

	@Test
	void hardStreakBonus() {
		assertEquals(0, GauntletRules.streakBonus(1));
		assertEquals(1, GauntletRules.streakBonus(2));
		assertEquals(2, GauntletRules.streakBonus(3));
		assertEquals(2, GauntletRules.streakBonus(7));
	}
}
