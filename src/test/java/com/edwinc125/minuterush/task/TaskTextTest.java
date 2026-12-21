package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class TaskTextTest {
	@Test
	void keepsAcronymsInCapitals() {
		assertEquals("TNT", TaskText.lower("TNT"));
		assertEquals("minecart with TNT", TaskText.lower("Minecart with TNT"));
		assertEquals("spruce trapdoor", TaskText.lower("Spruce Trapdoor"));
		assertEquals("TNT", TaskText.withArticle("TNT"));
	}

	@Test
	void pluralNamesTakeNoArticle() {
		assertEquals("copper boots", TaskText.withArticle("copper boots"));
		assertEquals("shears", TaskText.withArticle("shears"));
		assertEquals("pink petals", TaskText.withArticle("pink petals"));
		assertEquals("an oak log", TaskText.withArticle("oak log"));
	}

	@Test
	void pluralizesCollectedItems() {
		assertEquals("dandelions", TaskText.plural("dandelion", 10));
		assertEquals("torches", TaskText.plural("torch", 5));
		assertEquals("poppies", TaskText.plural("poppy", 3));
		assertEquals("oxeye daisies", TaskText.plural("oxeye daisy", 6));
		assertEquals("lilies of the valley", TaskText.plural("lily of the valley", 5));
		assertEquals("blocks of stripped bamboo", TaskText.plural("block of stripped bamboo", 2));
		assertEquals("coal", TaskText.plural("coal", 12));
		assertEquals("oak planks", TaskText.plural("oak planks", 5));
		assertEquals("raw beef", TaskText.plural("raw beef", 4));
		assertEquals("pink petals", TaskText.plural("pink petals", 16));
		assertEquals("stripped crimson hyphae", TaskText.plural("stripped crimson hyphae", 10));
		assertEquals("stripped crimson stems", TaskText.plural("stripped crimson stem", 10));
		assertEquals("apple", TaskText.plural("apple", 1));
	}
}
