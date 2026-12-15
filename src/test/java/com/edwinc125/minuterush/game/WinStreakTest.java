package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WinStreakTest {
	private final UUID a = UUID.randomUUID();
	private final UUID b = UUID.randomUUID();
	private final WinStreak streak = new WinStreak();

	@Test
	void becomesNotableAtThreeWinsInARow() {
		assertFalse(streak.roundWon(List.of(a)).notable());
		assertFalse(streak.roundWon(List.of(a)).notable());
		WinStreak.Update third = streak.roundWon(List.of(a));
		assertTrue(third.notable());
		assertEquals(3, third.count());
		assertTrue(streak.isNotable(a));
		assertFalse(streak.isNotable(b));
	}

	@Test
	void anotherWinnerBreaksANotableStreak() {
		streak.roundWon(List.of(a));
		streak.roundWon(List.of(a));
		streak.roundWon(List.of(a));
		streak.roundWon(List.of(a));
		WinStreak.Update update = streak.roundWon(List.of(b));
		assertEquals(a, update.broken());
		assertEquals(4, update.brokenCount());
		assertEquals(b, update.holder());
		assertEquals(1, update.count());
	}

	@Test
	void shortStreaksEndQuietly() {
		streak.roundWon(List.of(a));
		streak.roundWon(List.of(a));
		assertNull(streak.roundWon(List.of(b)).broken());
	}

	@Test
	void aTieKeepsTheHoldersStreakGoing() {
		streak.roundWon(List.of(a));
		streak.roundWon(List.of(a));
		assertEquals(3, streak.roundWon(List.of(b, a)).count());
	}

	@Test
	void aTieWithoutTheHolderLeavesNobodyOnAStreak() {
		streak.roundWon(List.of(a));
		WinStreak.Update update = streak.roundWon(List.of(b, UUID.randomUUID()));
		assertNull(update.holder());
		assertEquals(0, update.count());
	}

	@Test
	void clearEndsTheStreak() {
		streak.roundWon(List.of(a));
		streak.clear();
		assertNull(streak.holder());
		assertEquals(1, streak.roundWon(List.of(a)).count());
	}
}
