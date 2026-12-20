package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GauntletProgressTest {
	private final UUID a = UUID.randomUUID();
	private final UUID b = UUID.randomUUID();
	private final UUID c = UUID.randomUUID();

	@Test
	void everyoneStartsAtTheFirstTaskAndWorksInOrder() {
		GauntletProgress progress = new GauntletProgress(3);
		progress.join(a, 0);
		assertEquals(0, progress.current(a));
		assertEquals(1, progress.position(a));
		assertTrue(progress.completeCurrent(a, 100));
		assertEquals(1, progress.current(a));
		assertEquals(2, progress.position(a));
		assertTrue(progress.hasDone(a, 0));
	}

	@Test
	void finishingTheLastTaskFinishesTheRun() {
		GauntletProgress progress = new GauntletProgress(2);
		progress.join(a, 0);
		progress.completeCurrent(a, 10);
		assertFalse(progress.finished(a));
		progress.completeCurrent(a, 20);
		assertTrue(progress.finished(a));
		assertEquals(-1, progress.current(a));
		assertFalse(progress.completeCurrent(a, 30));
	}

	@Test
	void aSkippedTaskMovesToTheEndAndMustStillBeDone() {
		GauntletProgress progress = new GauntletProgress(3);
		progress.join(a, 0);
		assertTrue(progress.skip(a, 50));
		assertEquals(1, progress.current(a));
		assertEquals(0, progress.ticksOnCurrent(a, 50));
		progress.completeCurrent(a, 60);
		progress.completeCurrent(a, 70);
		assertEquals(0, progress.current(a));
		assertFalse(progress.skip(a, 80), "the last task can't be moved");
	}

	@Test
	void rankingIsByTasksDoneThenWhoGotThereFirst() {
		GauntletProgress progress = new GauntletProgress(5);
		progress.join(a, 0);
		progress.join(b, 0);
		progress.join(c, 0);
		progress.completeCurrent(b, 100);
		progress.completeCurrent(a, 200);
		progress.completeCurrent(a, 300);
		assertEquals(List.of(a, b, c), progress.ranking());
		assertEquals(1, progress.place(a));
		assertEquals(2, progress.place(b));
		assertEquals(3, progress.place(c));
		assertEquals(List.of(a), progress.leaders());
	}

	@Test
	void playersLevelOnTasksAndTimeShareAPlace() {
		GauntletProgress progress = new GauntletProgress(5);
		progress.join(a, 0);
		progress.join(b, 0);
		progress.completeCurrent(a, 100);
		progress.completeCurrent(b, 100);
		assertEquals(1, progress.place(a));
		assertEquals(1, progress.place(b));
		assertEquals(2, progress.leaders().size());
	}

	@Test
	void nobodyLeadsBeforeATaskIsDone() {
		GauntletProgress progress = new GauntletProgress(5);
		progress.join(a, 0);
		progress.join(b, 0);
		assertEquals(List.of(), progress.leaders());
		assertEquals(1, progress.place(a));
		assertEquals(1, progress.place(b));
	}

	@Test
	void joiningAgainKeepsProgress() {
		GauntletProgress progress = new GauntletProgress(3);
		progress.join(a, 0);
		progress.completeCurrent(a, 10);
		progress.join(a, 500);
		assertEquals(1, progress.done(a));
	}

	@Test
	void anyOrderCompletesAnyRemainingTask() {
		GauntletProgress progress = new GauntletProgress(3);
		progress.join(a, 0);
		assertTrue(progress.complete(a, 2, 10));
		assertEquals(List.of(0, 1), progress.remaining(a));
		assertFalse(progress.complete(a, 2, 20), "already done");
		assertTrue(progress.complete(a, 0, 30));
		assertTrue(progress.complete(a, 1, 40));
		assertTrue(progress.finished(a));
		assertEquals(40, progress.lastCompletionTick(a));
	}
}
