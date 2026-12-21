package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.edwinc125.minuterush.game.BonusAwards.Award;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BonusAwardsTest {
	private final UUID a = UUID.randomUUID();
	private final UUID b = UUID.randomUUID();

	@Test
	void pointsScaleWithTheMatchAndStandaloneAwardsGetHalf() {
		assertEquals(3, BonusAwards.points(Award.EXPLORER, 15));
		assertEquals(2, BonusAwards.points(Award.EXPLORER, 5));
		assertEquals(6, BonusAwards.points(Award.EXPLORER, 60));
		assertEquals(2, BonusAwards.points(Award.CRAFTER, 15));
		assertEquals(1, BonusAwards.points(Award.CRAFTER, 5));
		assertEquals(3, BonusAwards.points(Award.CRAFTER, 30));
	}

	@Test
	void tiesShareTheAwardAndTheMinimumMustBeReached() {
		BonusAwards.Result result = BonusAwards.winners(Award.DAREDEVIL, Map.of(a, 3L, b, 3L), Map.of(), 15);
		assertEquals(Set.of(a, b), new HashSet<>(result.winners()));
		assertEquals(3, result.value());
		assertNull(BonusAwards.winners(Award.EXPLORER, Map.of(a, 100L * 100), Map.of(), 15));
	}

	@Test
	void fewestAwardsNeedEnoughTasks() {
		assertNull(BonusAwards.winners(Award.SURVIVOR, Map.of(a, 0L), Map.of(a, 4), 15));
		BonusAwards.Result result = BonusAwards.winners(Award.SURVIVOR, Map.of(a, 0L, b, 2L), Map.of(a, 5, b, 9), 15);
		assertEquals(List.of(a), result.winners());
		BonusAwards.Result fastest = BonusAwards.winners(Award.LIGHTNING, Map.of(a, 300L, b, 200L), Map.of(), 15);
		assertEquals(List.of(b), fastest.winners());
	}

	@Test
	void picksAtMostOneAwardPerFamily() {
		Map<Award, Map<UUID, Long>> values = new EnumMap<>(Award.class);
		for (Award award : Award.values()) {
			values.put(award, Map.of(a, 1_000_000L));
		}
		for (int seed = 0; seed < 50; seed++) {
			List<BonusAwards.Result> picked = BonusAwards.pick(values, Map.of(a, 10), 15, new Random(seed));
			assertTrue(picked.size() <= BonusAwards.PER_MATCH);
			Set<String> families = new HashSet<>();
			for (BonusAwards.Result result : picked) {
				if (result.award().family != null) {
					assertTrue(families.add(result.award().family), "two " + result.award().family + " awards");
				}
			}
		}
	}

	@Test
	void describesValuesAndOpenings() {
		assertEquals("with 4,812 blocks", Award.EXPLORER.valueText(481_200));
		assertEquals("with 1 death", Award.DAREDEVIL.valueText(1));
		assertEquals("in 0:14", Award.LIGHTNING.valueText(14 * 20));
		assertEquals("The first award is...", BonusAwards.opening(0, 3));
		assertEquals("The second award is...", BonusAwards.opening(1, 3));
		assertEquals("The last award is...", BonusAwards.opening(2, 3));
	}
}
