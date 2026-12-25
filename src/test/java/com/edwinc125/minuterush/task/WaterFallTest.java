package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WaterFallTest {
	@Test
	void countsFromTheTopOfTheFallNotFromWhereTheTaskBegan() {
		WaterFall fall = new WaterFall(64);
		// Climb a cliff above the starting height, then step off into a lake at the starting height.
		assertFalse(fall.landed(70, false, true));
		assertFalse(fall.landed(69, false, false));
		assertFalse(fall.landed(66, false, false));
		assertTrue(fall.landed(63.5, true, false));
	}

	@Test
	void walkingDownhillIntoWaterIsNotAFall() {
		WaterFall fall = new WaterFall(80);
		for (int y = 79; y >= 64; y--) {
			assertFalse(fall.landed(y, false, true));
		}
		assertFalse(fall.landed(63, true, false));
	}

	@Test
	void anEarlierFallOntoLandIsForgotten() {
		WaterFall fall = new WaterFall(80);
		assertFalse(fall.landed(72, false, false));
		assertFalse(fall.landed(70, false, true));
		assertFalse(fall.landed(69.5, true, false));
	}

	@Test
	void aShortDropDoesNotCountAndNeitherDoesSinking() {
		WaterFall fall = new WaterFall(66);
		assertFalse(fall.landed(63.9, true, false));
		for (double y = 63.5; y > 55; y -= 0.5) {
			assertFalse(fall.landed(y, true, false));
		}
		assertFalse(fall.landed(55, true, true));
	}

	@Test
	void landingOnTheBottomOfShallowWaterCounts() {
		WaterFall fall = new WaterFall(70);
		assertFalse(fall.landed(67, false, false));
		assertTrue(fall.landed(63, true, true));
	}

	@Test
	void theTopOfAJumpCounts() {
		WaterFall fall = new WaterFall(66);
		assertFalse(fall.landed(67.2, false, false));
		assertTrue(fall.landed(63.9, true, false));
	}
}
