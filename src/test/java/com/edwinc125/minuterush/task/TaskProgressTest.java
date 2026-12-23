package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class TaskProgressTest {
	@Test
	void roundsDownSoItNeverClaimsMoreThanIsDone() {
		assertEquals("49/50 blocks", TaskProgress.of(49.9, 50, "blocks").text());
		assertEquals("3/8", TaskProgress.of(3, 8, "oak logs").count());
	}

	@Test
	void staysBetweenZeroAndTheTarget() {
		assertEquals("0/30 blocks", TaskProgress.of(-12.5, 30, "blocks").text());
		assertEquals("8/8 oak logs", TaskProgress.of(11, 8, "oak logs").text());
	}

	@Test
	void tasksDoneInOneGoShowNothing() {
		assertNull(TaskProgress.of(0, 1, "blocks"));
		assertNull(TaskProgress.of(0, 0, "blocks"));
	}
}
