package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class CollectCountTest {
	private static int[] histogram(TaskDifficulty difficulty, int samples) {
		Random random = new Random(42);
		int[] counts = new int[64];
		for (int i = 0; i < samples; i++) {
			counts[CollectCount.roll(random, difficulty)]++;
		}
		return counts;
	}

	private static int mode(int[] counts) {
		int best = 0;
		for (int i = 1; i < counts.length; i++) {
			if (counts[i] > counts[best]) best = i;
		}
		return best;
	}

	@Test
	void staysInsideEachTiersRange() {
		for (TaskDifficulty difficulty : new TaskDifficulty[] {TaskDifficulty.EASY, TaskDifficulty.MEDIUM,
				TaskDifficulty.HARD}) {
			CollectCount.Range range = CollectCount.range(difficulty);
			int[] counts = histogram(difficulty, 20_000);
			for (int i = 0; i < counts.length; i++) {
				if (counts[i] > 0) {
					assertTrue(i >= range.min() && i <= range.max(), difficulty + " rolled " + i);
				}
			}
		}
	}

	@Test
	void mostLikelyAmountsMatchTheTiers() {
		int easy = mode(histogram(TaskDifficulty.EASY, 50_000));
		assertTrue(easy == 7 || easy == 8, "easy mode " + easy);
		assertEquals(4, mode(histogram(TaskDifficulty.MEDIUM, 50_000)));
		assertEquals(2, mode(histogram(TaskDifficulty.HARD, 50_000)));
	}

	private static TaskDifficulty collect(String subject, int count) {
		return CollectCount.difficulty("basic:" + subject + ":collect", count);
	}

	@Test
	void theAmountAndTheItemSetTheDifficulty() {
		assertEquals(TaskDifficulty.MEDIUM, collect("apple", 2));
		assertEquals(TaskDifficulty.HARD, collect("apple", 7));
		assertEquals(TaskDifficulty.EASY, collect("dirt", 32));
		assertEquals(TaskDifficulty.EASY, collect("cobblestone", 32));
		assertEquals(TaskDifficulty.MEDIUM, collect("cobbled-deepslate", 16));
		assertEquals(TaskDifficulty.EASY, collect("oak-log", 8));
		assertEquals(TaskDifficulty.MEDIUM, collect("oak-log", 20));
		assertEquals(TaskDifficulty.MEDIUM, collect("oak-sapling", 4));
		assertEquals(TaskDifficulty.HARD, collect("oak-sapling", 8));
		assertEquals(TaskDifficulty.HARD, collect("leather", 8));
		assertEquals(TaskDifficulty.HARD, collect("diamond", 2));
	}

	@Test
	void everyCollectableItemHasAComfortableAmount() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		for (BasicTaskCatalog.Entry entry : BasicTaskCatalog.entries()) {
			if (entry.collect()) {
				assertTrue(CollectCount.comfortable(entry.id()) != null, entry.id());
			}
		}
	}

	@Test
	void easyRoundsSometimesAskForMore() {
		int[] counts = histogram(TaskDifficulty.EASY, 50_000);
		int sixteenOrMore = 0;
		for (int i = 16; i < counts.length; i++) sixteenOrMore += counts[i];
		assertTrue(sixteenOrMore > 0 && sixteenOrMore < 50_000 / 20, "16+ rolled " + sixteenOrMore + " times");
	}
}
