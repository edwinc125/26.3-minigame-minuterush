package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TickPacerTest {
	private static final long MS = 1_000_000L;

	@Test
	void normalTicksAreOnPaceAndCountAsSteady() {
		TickPacer pacer = new TickPacer();
		long now = 0;
		pacer.tick(now);
		for (int i = 0; i < 20; i++) {
			now += 50 * MS;
			pacer.tick(now);
			assertTrue(pacer.onPace());
		}
		assertEquals(20, pacer.steadyTicks());
	}

	@Test
	void catchUpTicksAfterALagSpikeAreNotOnPace() {
		TickPacer pacer = new TickPacer();
		long now = 0;
		pacer.tick(now);
		now += 50 * MS;
		pacer.tick(now);
		// A four second freeze, then the missed ticks run back to back.
		now += 4_000 * MS;
		pacer.tick(now);
		assertTrue(pacer.onPace(), "the tick that ends the freeze still counts once");
		assertEquals(0, pacer.steadyTicks());
		for (int i = 0; i < 40; i++) {
			now += 2 * MS;
			pacer.tick(now);
			assertFalse(pacer.onPace());
			assertEquals(0, pacer.steadyTicks());
		}
		now += 50 * MS;
		pacer.tick(now);
		assertTrue(pacer.onPace());
		assertEquals(1, pacer.steadyTicks());
	}

	@Test
	void aSteadilySlowServerStillCountsAsSteady() {
		TickPacer pacer = new TickPacer();
		long now = 0;
		pacer.tick(now);
		for (int i = 0; i < 10; i++) {
			now += 70 * MS;
			pacer.tick(now);
		}
		assertTrue(pacer.onPace());
		assertEquals(10, pacer.steadyTicks());
	}
}
