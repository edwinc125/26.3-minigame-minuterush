package com.edwinc125.minuterush.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.MatchDifficulty;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.CommandTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ConfigBookTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void offersEveryChoiceFromTheProposal() {
		List<String> commands = runCommands(ConfigBook.pages(MinuteRushConfig.DEFAULT, false));
		for (String args : List.of("difficulty easy", "difficulty medium", "difficulty hard", "pvp off",
				"comeback off", "double-points off", "score 6", "score 8", "score 12", "score 15", "duration 30", "duration 45", "duration 90")) {
			assertTrue(commands.contains(ConfigBook.command(args)), args + " missing from " + commands);
		}
	}

	@Test
	void currentValuesAreMarkedAndNotClickable() {
		// Defaults: progressive, PvP on, comeback help on, 10 points, 60 seconds.
		List<String> commands = runCommands(ConfigBook.pages(MinuteRushConfig.DEFAULT, false));
		for (String args : List.of("difficulty progressive", "pvp on", "comeback on", "double-points on", "score 10",
				"duration 60")) {
			assertFalse(commands.contains(ConfigBook.command(args)), args + " is already selected");
		}
		String text = text(ConfigBook.pages(MinuteRushConfig.DEFAULT, false));
		assertTrue(text.contains("● Progressive"), text);
		assertTrue(text.contains("● 10"), text);
	}

	@Test
	void customValuesAreShownAndCanBeTyped() {
		MinuteRushConfig config = MinuteRushConfig.DEFAULT.withTargetScore(7).withRoundDurationSeconds(75);
		List<Component> pages = ConfigBook.pages(config, false);
		String text = text(pages);
		assertTrue(text.contains("● 7 (custom)"), text);
		assertTrue(text.contains("● 75s (custom)"), text);
		assertEquals(List.of("/minute-rush config score 20 book", "/minute-rush config duration 20 book",
			"/minute-rush config tasks 20 book", "/minute-rush config time-limit 20 book"),
			dialogCommands(pages, "20"));
	}

	@Test
	void summarizesTheBonuses() {
		assertEquals("All on", ConfigBook.bonusesSummary(MinuteRushConfig.DEFAULT));
		assertEquals("Comeback", ConfigBook.bonusesSummary(MinuteRushConfig.DEFAULT.withDoublePoints(false)));
		assertEquals("Double points", ConfigBook.bonusesSummary(MinuteRushConfig.DEFAULT.withComeback(false)));
		assertEquals("Off", ConfigBook.bonusesSummary(MinuteRushConfig.DEFAULT.withComeback(false)
			.withDoublePoints(false)));
	}

	@Test
	void lockedBookHasNoSettingButtons() {
		List<Component> pages = ConfigBook.pages(MinuteRushConfig.DEFAULT.withDifficulty(MatchDifficulty.HARD), true);
		assertEquals(List.of(), runCommands(pages));
		assertEquals(List.of(), dialogCommands(pages, "20"));
		assertTrue(text(pages).contains("Locked during a match."));
	}

	@Test
	void everyButtonRunsARealCommandAnyoneCanUse() {
		CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
		MinuteRushCommands.register(dispatcher, () -> null);
		MinuteRushConfig config = MinuteRushConfig.DEFAULT.withPvp(false).withComeback(false)
			.withDoublePoints(false).withDifficulty(MatchDifficulty.EASY);
		List<Component> pages = ConfigBook.pages(config, false);
		List<String> commands = new ArrayList<>(runCommands(pages));
		commands.addAll(dialogCommands(pages, "25"));
		commands.add("/minute-rush config");
		commands.add("/minute-rush status");
		for (String command : commands) {
			// A null source only passes nodes without a permission requirement, i.e. ones non-operators can use.
			ParseResults<CommandSourceStack> parse = dispatcher.parse(command.substring(1), null);
			assertFalse(parse.getReader().canRead(), command + " did not parse fully");
			assertNotNull(parse.getContext().getCommand(), command + " has no command");
		}
	}

	@Test
	void timeAttackBookShowsItsOwnSettingsAndRealCommands() {
		CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
		MinuteRushCommands.register(dispatcher, () -> null);
		MinuteRushConfig config = MinuteRushConfig.DEFAULT.withMode(com.edwinc125.minuterush.config.GameMode.TIME_ATTACK);
		List<Component> pages = ConfigBook.pages(config, false);
		String text = text(pages);
		assertTrue(text.contains("Time Attack"), text);
		assertTrue(text.contains("● 15 min"), text);
		assertTrue(text.contains("Easy tasks 1 point, Medium 2, Hard 3"), text);
		assertTrue(text.contains("Bonus Awards"), text);
		List<String> commands = new ArrayList<>(runCommands(pages));
		assertTrue(commands.contains(ConfigBook.command("time-limit 5")), commands.toString());
		assertTrue(commands.contains(ConfigBook.command("mode minute-rush")), commands.toString());
		commands.addAll(dialogCommands(pages, "25"));
		for (String command : commands) {
			ParseResults<CommandSourceStack> parse = dispatcher.parse(command.substring(1), null);
			assertFalse(parse.getReader().canRead(), command + " did not parse fully");
			assertNotNull(parse.getContext().getCommand(), command + " has no command");
		}
	}

	@Test
	void gauntletBookHasNoProgressiveAndShowsMedium() {
		MinuteRushConfig config = MinuteRushConfig.DEFAULT.withMode(com.edwinc125.minuterush.config.GameMode.GAUNTLET);
		String text = text(ConfigBook.pages(config, false));
		assertFalse(text.contains("Progressive"), text);
		assertTrue(text.contains("● Medium"), text);
		assertEquals("Medium", ConfigBook.difficultySummary(config));
	}

	private static List<String> runCommands(List<Component> pages) {
		return clicks(pages).stream()
			.filter(click -> click instanceof ClickEvent.RunCommand)
			.map(click -> ((ClickEvent.RunCommand) click).command())
			.toList();
	}

	/** The commands the "Custom..." dialogs run when the player types {@code typed} and presses the button. */
	private static List<String> dialogCommands(List<Component> pages, String typed) {
		return clicks(pages).stream()
			.filter(click -> click instanceof ClickEvent.ShowDialog)
			.map(click -> (NoticeDialog) ((ClickEvent.ShowDialog) click).dialog().value())
			.map(dialog -> ((CommandTemplate) dialog.action().action().orElseThrow()).template()
				.instantiate(Map.of(ConfigBook.CUSTOM_KEY, typed)))
			.toList();
	}

	private static List<ClickEvent> clicks(List<Component> pages) {
		List<ClickEvent> clicks = new ArrayList<>();
		for (Component page : pages) {
			collect(page, clicks);
		}
		return clicks;
	}

	private static void collect(Component component, List<ClickEvent> clicks) {
		if (component.getStyle().getClickEvent() != null) {
			clicks.add(component.getStyle().getClickEvent());
		}
		for (Component sibling : component.getSiblings()) {
			collect(sibling, clicks);
		}
	}

	private static String text(List<Component> pages) {
		StringBuilder text = new StringBuilder();
		for (Component page : pages) {
			text.append(page.getString()).append('\n');
		}
		return text.toString();
	}

	@Test
	void settingLinesFollowTheMode() {
		MinuteRushConfig rush = MinuteRushConfig.DEFAULT;
		List<String> lines = ConfigBook.settingLines(rush);
		assertEquals(5, lines.size());
		assertTrue(lines.contains("Points to win: " + rush.targetScore()));
		assertTrue(lines.contains("Time per round: " + rush.roundDurationSeconds() + "s"));

		MinuteRushConfig gauntlet = rush.withMode(com.edwinc125.minuterush.config.GameMode.GAUNTLET);
		assertTrue(ConfigBook.settingLines(gauntlet).contains("Tasks: " + gauntlet.gauntletTasks()));
		assertTrue(ConfigBook.settingLines(gauntlet).contains("Difficulty: " + ConfigBook.difficultySummary(gauntlet)));

		MinuteRushConfig timeAttack = rush.withMode(com.edwinc125.minuterush.config.GameMode.TIME_ATTACK)
			.withBonusAwards(false);
		assertTrue(ConfigBook.settingLines(timeAttack).contains("Bonus Awards: Off"));
	}
}
