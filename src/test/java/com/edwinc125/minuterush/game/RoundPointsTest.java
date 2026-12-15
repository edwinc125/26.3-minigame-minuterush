package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.edwinc125.minuterush.task.TaskDifficulty;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RoundPointsTest {
	@Test
	void simpleTasksAreNeverDoublePointRounds() {
		Random random = new Random(1);
		for (int i = 0; i < 1000; i++) {
			assertFalse(RoundPoints.rollDoubleRound(random, TaskDifficulty.SIMPLE));
		}
		assertFalse(RoundPoints.rollDoubleRound(random, null));
	}

	@Test
	void otherTasksAreSometimesDoublePointRounds() {
		Random random = new Random(2);
		for (TaskDifficulty difficulty : new TaskDifficulty[] {TaskDifficulty.EASY, TaskDifficulty.MEDIUM,
				TaskDifficulty.HARD}) {
			int doubles = 0;
			for (int i = 0; i < 10_000; i++) {
				if (RoundPoints.rollDoubleRound(random, difficulty)) doubles++;
			}
			assertTrue(doubles > 1200 && doubles < 1800, difficulty + ": " + doubles);
		}
	}

	@Test
	void doublePointsDontStack() {
		assertEquals(1, RoundPoints.points(false, false));
		assertEquals(2, RoundPoints.points(true, false));
		assertEquals(2, RoundPoints.points(false, true));
		assertEquals(2, RoundPoints.points(true, true));
	}
}
