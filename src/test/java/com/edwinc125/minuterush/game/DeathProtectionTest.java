package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class DeathProtectionTest {
	private final UUID a = UUID.randomUUID();
	private final UUID b = UUID.randomUUID();

	@AfterEach
	void clear() {
		DeathProtection.clear();
	}

	@Test
	void onlyTheProtectedPlayerKeepsTheirInventory() {
		DeathProtection.record(a, new DeathProtection.Death(true, true, 0, 64, 0));
		DeathProtection.record(b, new DeathProtection.Death(false, true, 0, 64, 0));
		assertTrue(DeathProtection.keepsInventory(a));
		assertFalse(DeathProtection.keepsInventory(b));
		assertFalse(DeathProtection.keepsInventory(UUID.randomUUID()));
	}

	@Test
	void respawningUsesUpTheProtection() {
		DeathProtection.record(a, new DeathProtection.Death(true, true, 0, 64, 0));
		assertTrue(DeathProtection.take(a).kept());
		assertFalse(DeathProtection.keepsInventory(a));
		assertNull(DeathProtection.take(a));
	}

	@Test
	void aLaterDeathReplacesTheEarlierDecision() {
		DeathProtection.record(a, new DeathProtection.Death(true, true, 0, 64, 0));
		DeathProtection.record(a, new DeathProtection.Death(false, true, 0, 64, 0));
		assertFalse(DeathProtection.keepsInventory(a));
	}

	@Test
	void messagesSayWhetherItemsWereKeptAndWhereTheyDropped() {
		assertEquals("Your items were kept: keep-inventory is on for this task.",
			DeathProtection.message(new DeathProtection.Death(true, true, 1, 2, 3)));
		assertEquals("Your items were dropped at 10, -5, 300.",
			DeathProtection.message(new DeathProtection.Death(false, true, 10, -5, 300)));
	}

	@Test
	void noMessageForAnEmptyInventoryOrNoRecordedDeath() {
		assertNull(DeathProtection.message(new DeathProtection.Death(false, false, 0, 0, 0)));
		assertNull(DeathProtection.message(null));
	}
}
