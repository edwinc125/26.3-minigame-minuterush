package com.edwinc125.minuterush.config;

import com.edwinc125.minuterush.task.MatchDifficulty;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * The settings players can change, kept in {@code config/minuterush/settings.properties} so they survive a restart. A
 * missing, unreadable or out-of-range value falls back to its default; the others still load.
 */
public final class ConfigFile {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("minuterush");

	private final Path file;

	public ConfigFile(Path file) {
		this.file = file;
	}

	public MinuteRushConfig load() {
		if (!Files.exists(file)) {
			return MinuteRushConfig.DEFAULT;
		}
		Properties values = new Properties();
		try (Reader reader = Files.newBufferedReader(file)) {
			values.load(reader);
		} catch (IOException | IllegalArgumentException e) {
			LOGGER.warn("Could not read {}: {}", file, e.getMessage());
			return MinuteRushConfig.DEFAULT;
		}
		MinuteRushConfig config = MinuteRushConfig.DEFAULT;
		config = read(values, "mode", config, GameMode::parse, MinuteRushConfig::withMode);
		config = read(values, "difficulty", config, MatchDifficulty::parse, MinuteRushConfig::withDifficulty);
		config = read(values, "pvp", config, ConfigFile::onOff, MinuteRushConfig::withPvp);
		config = read(values, "points-to-win", config, Integer::valueOf, MinuteRushConfig::withTargetScore);
		config = read(values, "round-seconds", config, Integer::valueOf, MinuteRushConfig::withRoundDurationSeconds);
		config = read(values, "comeback", config, ConfigFile::onOff, MinuteRushConfig::withComeback);
		config = read(values, "double-points", config, ConfigFile::onOff, MinuteRushConfig::withDoublePoints);
		config = read(values, "gauntlet-tasks", config, Integer::valueOf, MinuteRushConfig::withGauntletTasks);
		config = read(values, "gauntlet-minutes", config, Integer::valueOf, MinuteRushConfig::withGauntletMinutes);
		config = read(values, "gauntlet-any-order", config, ConfigFile::onOff, MinuteRushConfig::withGauntletAnyOrder);
		config = read(values, "time-attack-minutes", config, Integer::valueOf, MinuteRushConfig::withTimeAttackMinutes);
		config = read(values, "bonus-awards", config, ConfigFile::onOff, MinuteRushConfig::withBonusAwards);
		return config;
	}

	public void save(MinuteRushConfig config) {
		Properties values = new Properties();
		values.setProperty("mode", config.mode().id());
		values.setProperty("difficulty", config.difficulty().id());
		values.setProperty("pvp", onOff(config.pvp()));
		values.setProperty("points-to-win", String.valueOf(config.targetScore()));
		values.setProperty("round-seconds", String.valueOf(config.roundDurationSeconds()));
		values.setProperty("comeback", onOff(config.comeback()));
		values.setProperty("double-points", onOff(config.doublePoints()));
		values.setProperty("gauntlet-tasks", String.valueOf(config.gauntletTasks()));
		values.setProperty("gauntlet-minutes", String.valueOf(config.gauntletMinutes()));
		values.setProperty("gauntlet-any-order", onOff(config.gauntletAnyOrder()));
		values.setProperty("time-attack-minutes", String.valueOf(config.timeAttackMinutes()));
		values.setProperty("bonus-awards", onOff(config.bonusAwards()));
		// Written beside the real file and moved over it, so a crash can't leave half a file.
		Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(temporary)) {
				values.store(writer, "Minute Rush settings, saved whenever one is changed in game");
			}
			Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Could not save {}: {}", file, e.getMessage());
		}
	}

	private static <T> MinuteRushConfig read(Properties values, String key, MinuteRushConfig config,
			Function<String, T> parser, BiFunction<MinuteRushConfig, T, MinuteRushConfig> apply) {
		String text = values.getProperty(key);
		if (text == null) {
			return config;
		}
		try {
			T value = parser.apply(text.trim());
			if (value != null) {
				return apply.apply(config, value);
			}
		} catch (IllegalArgumentException outOfRange) {
			// Falls through to the warning: not a number, or a value the config refuses.
		}
		LOGGER.warn("Ignoring {}={} in the settings file", key, text);
		return config;
	}

	private static Boolean onOff(String text) {
		return switch (text) {
			case "on" -> true;
			case "off" -> false;
			default -> null;
		};
	}

	private static String onOff(boolean on) {
		return on ? "on" : "off";
	}
}
