package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RiseTaskTest {
	@Test
	void countsHeightGainedFromTheStart() {
		assertFalse(RiseTask.risen(64.0, 71.9, 8));
		assertTrue(RiseTask.risen(64.0, 72.0, 8));
		assertFalse(RiseTask.risen(64.0, 50.0, 8));
	}

	@Test
	void descriptionSaysAnyWayCounts() {
		assertEquals("Go up 8 blocks from where you start (any way)", new RiseTask(8).description());
	}
}
