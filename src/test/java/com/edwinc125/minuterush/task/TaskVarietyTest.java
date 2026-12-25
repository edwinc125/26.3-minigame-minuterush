package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TaskVarietyTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void tasksWithTheSameWordingShareAKey() {
		Map<String, String> keys = new HashMap<>();
		for (TaskFactory.Selection selection : TaskFactory.all(null)) {
			// Item names (collect, craft and eat tasks) need a loaded world, so only the other wordings are checked.
			String text;
			try {
				text = selection.task().description();
			} catch (NullPointerException componentsNotBound) {
				continue;
			}
			String key = TaskVariety.key(selection.id());
			String other = keys.putIfAbsent(text, key);
			assertTrue(other == null || other.equals(key), text + ": " + other + " and " + key);
		}
	}

	@Test
	void otherVersionsOfATaskAreTheSameTask() {
		assertEquals(TaskVariety.key("biome-near:plains"), TaskVariety.key("biome-far:plains"));
		assertEquals(TaskVariety.key("basic:stone:collect"), TaskVariety.key("basic:cobblestone:collect"));
		assertEquals(TaskVariety.key("walk-25"), TaskVariety.key("walk-50"));
		assertNotEquals(TaskVariety.key("basic:stone:mine"), TaskVariety.key("basic:cobblestone:mine"));
		assertNotEquals(TaskVariety.key("reach-y-0"), TaskVariety.key("reach-y-100"));
	}

	@Test
	void scoresNeighboursOnBothSides() {
		List<String> list = List.of("craft-iron-pickaxe", "hit-cow", "quickfire-look-up");
		assertEquals(0, TaskVariety.clash("eat-bread", list, 3));
		assertTrue(TaskVariety.clash("craft-iron-axe", list, 3) > 0, "iron again");
		assertTrue(TaskVariety.clash("kill-cow", list, 0) > 0, "replacing the first task looks ahead");
		assertTrue(TaskVariety.clash("craft-cake", List.of("craft-iron-axe", "craft-wooden-fence"), 2)
			> TaskVariety.clash("craft-cake", List.of("hit-cow", "craft-wooden-fence"), 2), "a third craft in a row");
	}

	@Test
	void gamesHaveNoRepeatsAndNoRuns() {
		Random random = new Random(7);
		for (MatchDifficulty difficulty : List.of(MatchDifficulty.EASY, MatchDifficulty.MEDIUM)) {
			for (int game = 0; game < 10; game++) {
				List<String> list = new ArrayList<>();
				Set<String> used = new HashSet<>();
				for (int slot = 0; slot < 40; slot++) {
					String id = TaskFactory.nextMatching(null, random, Set.of(), used, true, selection -> true,
						difficulty.mix(), candidate -> TaskVariety.clash(candidate, list, list.size())).id();
					assertTrue(used.add(TaskVariety.key(id)), id);
					list.add(id);
					if (slot >= 2) {
						String group = TaskVariety.kind(id).group();
						assertFalse(group.equals(TaskVariety.kind(list.get(slot - 1)).group())
							&& group.equals(TaskVariety.kind(list.get(slot - 2)).group()), () -> list.toString());
					}
				}
			}
		}
	}
}
