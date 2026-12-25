package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TaskHistoryTest {
	private final TaskHistory history = new TaskHistory();

	private List<String> eligible(String... candidates) {
		return TaskSelection.eligible(List.of(candidates), TaskVariety::key, history.completed(), history.shown());
	}

	@Test
	void skippedTasksDoNotComeBackWhileOthersAreLeft() {
		history.selected("a");
		for (String id : List.of("b", "c", "d", "e", "f", "g")) history.selected(id);
		assertEquals(List.of("h"), eligible("a", "h"));
	}

	@Test
	void anotherVersionOfAShownTaskDoesNotComeUp() {
		history.selected("press-button");
		assertEquals(List.of("pull-lever"), eligible("press-button-use", "pull-lever"));
	}

	@Test
	void uncompletedTasksReturnBeforeCompletedOnes() {
		history.selected("a");
		history.completed("a");
		history.selected("b");
		assertEquals(List.of("b"), eligible("a", "b"));
		history.completed("b");
		assertEquals(List.of("a", "b"), eligible("a", "b"));
		assertTrue(history.clash("b") > history.clash("c"));
	}

	@Test
	void clearResetsEverything() {
		history.selected("a");
		history.completed("a");
		history.clear();
		assertEquals(Set.of(), history.shown());
		assertEquals(Set.of(), history.completed());
		assertEquals(0, history.clash("a"));
	}
}
