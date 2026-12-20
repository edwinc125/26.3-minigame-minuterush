package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class ShortTextTest {
	@Test
	void shortDescriptionsStayAsTheyAre() {
		assertEquals("Craft 4 ladders", ShortText.of("Craft 4 ladders"));
	}

	@Test
	void longDescriptionsAreCompacted() {
		assertEquals("Face north for 5 seconds", ShortText.of("Face north and hold it for 5 seconds"));
		assertEquals("Go 30 blocks south", ShortText.of("Go 30 blocks south of where you start"));
		assertEquals("Enter Sunflower Plains", ShortText.of("Enter a Sunflower Plains biome"));
		assertEquals("Place purple carpet", ShortText.of("Place a purple carpet anywhere"));
		assertEquals("Craft any wooden fence", ShortText.of("Craft a wooden fence of any type"));
		assertEquals("Spin 2 times clockwise", ShortText.of("Spin around 2 times clockwise (turn right)"));
		assertEquals("Solve (13 * 4) - 20", ShortText.of("Type the answer in chat: (13 * 4) - 20"));
	}

	@Test
	void triviaGetsALabel() {
		assertEquals(ShortText.TRIVIA, ShortText.of("Trivia: Which dimension do blazes live in? (answer in chat)"));
	}

	@Test
	void anythingStillTooLongIsCut() {
		String text = ShortText.of("Climb 5 blocks up a ladder, vines or scaffolding");
		assertTrue(text.length() <= ShortText.MAX_LENGTH, text);
		assertTrue(text.endsWith("..."), text);
	}
}
