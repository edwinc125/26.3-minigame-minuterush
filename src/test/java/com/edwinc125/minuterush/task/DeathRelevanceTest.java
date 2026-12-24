package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;
import org.junit.jupiter.api.Test;

class DeathRelevanceTest {
	@Test
	void theTasksOwnCauseIsProtected() {
		assertTrue(DeathRelevance.protects("death-easy-fall", List.of("death:fall", "death:any-fall")));
		assertTrue(DeathRelevance.protects("death-easy-breeze".replace("easy", "hard"),
			List.of("death:mob:breeze", "death:by-mob")));
	}

	@Test
	void aSimilarCauseIsProtected() {
		assertTrue(DeathRelevance.protects("death-medium-fire", List.of("death:lava")));
		assertTrue(DeathRelevance.protects("death-medium-lava", List.of("death:fire")));
		assertTrue(DeathRelevance.protects("death-easy-drown", List.of("death:suffocation")));
		assertTrue(DeathRelevance.protects("death-hard-breeze", List.of("death:mob:zombie", "death:by-mob")));
		assertTrue(DeathRelevance.protects("death-easy-fall", List.of("death:any-fall")));
	}

	@Test
	void anUnrelatedDeathIsNot() {
		assertFalse(DeathRelevance.protects("death-hard-breeze", List.of("death:fall", "death:any-fall")));
		assertFalse(DeathRelevance.protects("death-medium-fire", List.of("death:fall", "death:any-fall")));
		assertFalse(DeathRelevance.protects("death-easy-fall", List.of("death:mob:zombie", "death:by-mob")));
		assertFalse(DeathRelevance.protects("death-easy-zombie", List.of()));
	}

	@Test
	void killDamageAndPlayerTasksCountRelatedDeaths() {
		assertTrue(DeathRelevance.protects("kill-zombie", List.of("death:mob:zombie", "death:by-mob")));
		assertFalse(DeathRelevance.protects("kill-zombie", List.of("death:lava")));
		assertTrue(DeathRelevance.protects("fall-damage", List.of("death:fall")));
		assertTrue(DeathRelevance.protects("lava-damage", List.of("death:lava")));
		assertTrue(DeathRelevance.protects("projectile-damage", List.of("death:projectile")));
		assertTrue(DeathRelevance.protects("kill-player", List.of("death:by-player")));
		assertFalse(DeathRelevance.protects("kill-player", List.of("death:by-mob")));
	}

	@Test
	void otherTasksNeverProtect() {
		assertFalse(DeathRelevance.protects("craft-ladder", List.of("death:fall")));
		assertFalse(DeathRelevance.protects(null, List.of("death:fall")));
	}
}
