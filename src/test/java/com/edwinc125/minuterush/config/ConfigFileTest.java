package com.edwinc125.minuterush.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.edwinc125.minuterush.task.MatchDifficulty;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigFileTest {
	@TempDir
	Path folder;

	@Test
	void everySettingSurvivesARestart() {
		// Every value differs from its default, so a setting that isn't saved fails the comparison.
		MinuteRushConfig changed = MinuteRushConfig.DEFAULT.withMode(GameMode.TIME_ATTACK)
			.withDifficulty(MatchDifficulty.HARD).withPvp(false).withTargetScore(7).withRoundDurationSeconds(75)
			.withComeback(false).withDoublePoints(false).withGauntletTasks(12).withGauntletMinutes(45)
			.withGauntletAnyOrder(true).withTimeAttackMinutes(20).withBonusAwards(false);
		Path file = folder.resolve("minuterush").resolve("settings.properties");
		new ConfigFile(file).save(changed);
		assertEquals(changed, new ConfigFile(file).load());
	}

	@Test
	void noFileMeansTheDefaults() {
		assertEquals(MinuteRushConfig.DEFAULT, new ConfigFile(folder.resolve("missing.properties")).load());
	}

	@Test
	void badValuesAreIgnoredAndTheRestStillLoad() throws IOException {
		Path file = folder.resolve("settings.properties");
		Files.writeString(file, "mode=bingo\npvp=maybe\npoints-to-win=lots\ngauntlet-tasks=99\n"
			+ "round-seconds=0\ndifficulty= hard \n");
		assertEquals(MinuteRushConfig.DEFAULT.withDifficulty(MatchDifficulty.HARD), new ConfigFile(file).load());
	}

	@Test
	void anUnreadableFileMeansTheDefaults() throws IOException {
		Path file = folder.resolve("settings.properties");
		Files.writeString(file, "pvp=\\u00zz");
		assertEquals(MinuteRushConfig.DEFAULT, new ConfigFile(file).load());
	}
}
