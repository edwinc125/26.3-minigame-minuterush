package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.*;
import com.edwinc125.minuterush.config.GameMode;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.TaskFactory;
import com.edwinc125.minuterush.task.TaskVariety;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GauntletRunTasksTest {
	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void timeAttackNeverRepeatsATaskAsTheListGrows() {
		GauntletRun run = GauntletRun.create(null, null, new Random(5),
			MinuteRushConfig.DEFAULT.withMode(GameMode.TIME_ATTACK), id -> true);
		for (int i = 0; i < 6; i++) run.grow();
		assertEquals(GauntletRules.TIME_ATTACK_START_TASKS + 6 * GauntletRules.TIME_ATTACK_GROW_BY, run.tasks().size());
		assertNoRepeats(run);
	}

	@Test
	void gauntletListsHaveNoRepeats() {
		for (int seed = 0; seed < 20; seed++) {
			assertNoRepeats(GauntletRun.create(null, null, new Random(seed),
				MinuteRushConfig.DEFAULT.withMode(GameMode.GAUNTLET).withGauntletTasks(15), id -> true));
		}
	}

	private static void assertNoRepeats(GauntletRun run) {
		Set<String> keys = new HashSet<>();
		for (TaskFactory.Selection selection : run.tasks()) {
			assertTrue(keys.add(TaskVariety.key(selection.id())), selection.id());
		}
	}
}
