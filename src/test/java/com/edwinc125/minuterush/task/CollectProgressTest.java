package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class CollectProgressTest {
	@Test
	void countsOnlyItemsOverTheBaseline() {
		assertEquals(0, CollectProgress.gained(3, 3));
		assertEquals(5, CollectProgress.gained(3, 8));
	}

	@Test
	void throwingItemsAndPickingThemUpGainsNothing() {
		int baseline = 3;
		assertEquals(0, CollectProgress.gained(baseline, 0));
		assertEquals(0, CollectProgress.gained(baseline, 3));
	}
}
