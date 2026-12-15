package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ComebackTest {
	private final UUID a = UUID.randomUUID();
	private final UUID b = UUID.randomUUID();
	private final UUID c = UUID.randomUUID();
	private final UUID d = UUID.randomUUID();

	@Test
	void helpsTheLastPlayerOnceTheyAreThreeBehindTheSecondLast() {
		assertEquals(Set.of(), Comeback.trailing(Map.of(a, 6, b, 4, c, 2)));
		assertEquals(Set.of(c), Comeback.trailing(Map.of(a, 6, b, 4, c, 1)));
	}

	@Test
	void comparesWithTheSecondLastNotTheLeader() {
		// Far behind the leader, but close to the player above: no help.
		assertEquals(Set.of(), Comeback.trailing(Map.of(a, 9, b, 1, c, 0)));
	}

	@Test
	void helpsEveryoneTiedForLast() {
		assertEquals(Set.of(c, d), Comeback.trailing(Map.of(a, 5, b, 4, c, 1, d, 1)));
	}

	@Test
	void worksWithTwoPlayers() {
		assertEquals(Set.of(b), Comeback.trailing(Map.of(a, 3, b, 0)));
		assertEquals(Set.of(), Comeback.trailing(Map.of(a, 2, b, 0)));
	}

	@Test
	void nobodyWhenEveryoneIsTiedOrPlayingAlone() {
		assertEquals(Set.of(), Comeback.trailing(Map.of(a, 0, b, 0, c, 0)));
		assertEquals(Set.of(), Comeback.trailing(Map.of(a, 0)));
		assertEquals(Set.of(), Comeback.trailing(Map.of()));
	}
}
