package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StandingsTest {
	private final UUID alex = UUID.randomUUID();
	private final UUID sam = UUID.randomUUID();
	private final UUID kai = UUID.randomUUID();
	private final UUID jo = UUID.randomUUID();
	private final Map<UUID, String> names = Map.of(alex, "Alex", sam, "Sam", kai, "Kai", jo, "Jo");

	@Test
	void showsTheLeaderAndTheViewersScoreAndPlace() {
		Map<UUID, Integer> scores = Map.of(alex, 7, sam, 3, kai, 5, jo, 1);
		assertEquals("Leader: Alex - 7 | Your score: 3 - 3rd/4", Standings.actionBar(scores, names, sam, null));
		assertEquals("Leader: Alex - 7 | Your score: 7 - 1st/4", Standings.actionBar(scores, names, alex, null));
	}

	@Test
	void tiedPlayersShareAPlace() {
		Map<UUID, Integer> scores = Map.of(alex, 4, sam, 4, kai, 2);
		assertEquals("Leader: Alex and Sam - 4 | Your score: 4 - 1st/3", Standings.actionBar(scores, names, sam, null));
		assertEquals("Leader: Alex and Sam - 4 | Your score: 2 - 3rd/3", Standings.actionBar(scores, names, kai, null));
	}

	@Test
	void manyTiedLeadersAreCounted() {
		Map<UUID, Integer> scores = Map.of(alex, 0, sam, 0, kai, 0, jo, 0);
		assertEquals("Leader: 4 players - 0 | Your score: 0 - 1st/4", Standings.actionBar(scores, names, jo, null));
	}

	@Test
	void addsTheStreak() {
		Map<UUID, Integer> scores = Map.of(alex, 3, sam, 0);
		assertEquals("Leader: Alex - 3 | Your score: 0 - 2nd/2 | Alex on a 3-win streak",
			Standings.actionBar(scores, names, sam, "Alex on a 3-win streak"));
	}

	@Test
	void ordinals() {
		assertEquals("1st", Standings.ordinal(1));
		assertEquals("2nd", Standings.ordinal(2));
		assertEquals("3rd", Standings.ordinal(3));
		assertEquals("4th", Standings.ordinal(4));
		assertEquals("11th", Standings.ordinal(11));
		assertEquals("12th", Standings.ordinal(12));
		assertEquals("13th", Standings.ordinal(13));
		assertEquals("21st", Standings.ordinal(21));
		assertEquals("22nd", Standings.ordinal(22));
	}

	@Test
	void lineHasThePartsOfTheActionBar() {
		java.util.UUID a = java.util.UUID.randomUUID();
		java.util.UUID b = java.util.UUID.randomUUID();
		Standings.Line line = Standings.line(java.util.Map.of(a, 5, b, 2), java.util.Map.of(a, "Alex", b, "Sam"), b);
		org.junit.jupiter.api.Assertions.assertEquals(new Standings.Line("Alex", 5, 2, 2, 2), line);
	}
}
