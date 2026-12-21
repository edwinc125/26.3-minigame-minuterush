package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.MatchDifficulty;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Text for the settings shown while the arena is prepared, and for progressive difficulty changes. */
final class MatchAnnouncements {
	/** Each setting stays on screen this long while the arena is prepared. */
	static final int SETTING_TITLE_TICKS = 50;

	private MatchAnnouncements() {}

	/** One setting: the title (its name) and subtitle (its value). */
	record Setting(Component title, Component subtitle) {}

	/** The match settings in the order the settings book lists them, after an opening "Match settings" card. */
	static List<Setting> settings(MinuteRushConfig config) {
		if (config.mode() == com.edwinc125.minuterush.config.GameMode.GAUNTLET) {
			return List.of(
				setting("Gauntlet", Component.literal("Match settings").withStyle(ChatFormatting.WHITE)),
				setting("Difficulty", difficultyValue(config.effectiveDifficulty())),
				setting("PvP", onOff(config.pvp())),
				setting("Tasks", Component.literal(String.valueOf(config.gauntletTasks()))
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
				setting("Layout", Component.literal(config.gauntletAnyOrder() ? "Any order" : "In order")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
				setting("Time limit", Component.literal(config.gauntletMinutes() + " minutes")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)));
		}
		if (config.mode() == com.edwinc125.minuterush.config.GameMode.TIME_ATTACK) {
			return List.of(
				setting("Time Attack", Component.literal("Match settings").withStyle(ChatFormatting.WHITE)),
				setting("Difficulty", difficultyValue(config.difficulty())),
				setting("PvP", onOff(config.pvp())),
				setting("Time limit", Component.literal(config.timeAttackMinutes() + " minutes")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
				setting("Scoring", Component.literal("Easy 1  Medium 2  Hard 3")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
				setting("Comeback help", onOff(config.comeback())),
				setting("Bonus Awards", onOff(config.bonusAwards())));
		}
		return List.of(
			setting("Minute Rush", Component.literal("Match settings").withStyle(ChatFormatting.WHITE)),
			setting("Difficulty", difficultyValue(config.difficulty())),
			setting("PvP", onOff(config.pvp())),
			setting("Points to win", Component.literal(String.valueOf(config.targetScore()))
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
			setting("Time per round", Component.literal(config.roundDurationSeconds() + " seconds")
				.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)),
			setting("Comeback help", onOff(config.comeback())),
			setting("Double point rounds", onOff(config.doublePoints())));
	}

	private static Setting setting(String name, Component value) {
		return new Setting(Component.literal(name).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), value);
	}

	private static Component onOff(boolean on) {
		return Component.literal(on ? "On" : "Off").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED,
			ChatFormatting.BOLD);
	}

	private static Component difficultyValue(MatchDifficulty difficulty) {
		String name = capitalize(difficulty.id());
		return difficulty == MatchDifficulty.PROGRESSIVE
			? Component.literal(name).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
			: Component.literal(name).withStyle(color(difficulty), ChatFormatting.BOLD);
	}

	/** Green for Easy, yellow for Medium, red for Hard. */
	static ChatFormatting color(MatchDifficulty phase) {
		return switch (phase) {
			case EASY -> ChatFormatting.GREEN;
			case MEDIUM -> ChatFormatting.YELLOW;
			case HARD -> ChatFormatting.RED;
			case PROGRESSIVE -> ChatFormatting.LIGHT_PURPLE;
		};
	}

	/** "EASY MODE" in the phase's colour, for the title. */
	static MutableComponent modeTitle(MatchDifficulty phase) {
		return Component.literal(phase.name() + " MODE").withStyle(color(phase), ChatFormatting.BOLD);
	}

	/** The chat line for a progressive phase, at the start of the match or when it changes. */
	static Component modeChat(MatchDifficulty phase, boolean start) {
		String detail = switch (phase) {
			case EASY -> start ? " Tasks get harder as the match goes on." : "";
			case MEDIUM -> " Tasks get harder and mobs hit harder (Normal).";
			case HARD -> " The hardest tasks, and mobs on Hard.";
			case PROGRESSIVE -> "";
		};
		return Component.literal(start ? "Progressive difficulty: " : "Difficulty is now ")
			.withStyle(ChatFormatting.GRAY)
			.append(modeTitle(phase))
			.append(Component.literal(detail).withStyle(ChatFormatting.GRAY));
	}

	private static String capitalize(String id) {
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}
}
