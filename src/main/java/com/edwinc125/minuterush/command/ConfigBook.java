package com.edwinc125.minuterush.command;

import com.edwinc125.minuterush.config.GameMode;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.game.Comeback;
import com.edwinc125.minuterush.task.MatchDifficulty;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundOpenBookPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.CommandTemplate;
import net.minecraft.server.dialog.action.ParsedTemplate;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.TextInput;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The settings book opened by {@code /minute-rush config} (discussion #27). Each option runs the matching
 * {@code /minute-rush config <setting> <value> book} command, which applies it and reopens the book.
 */
public final class ConfigBook {
	static final int[] POINT_OPTIONS = {6, 8, 10, 12, 15};
	static final int[] SECOND_OPTIONS = {30, 45, 60, 90};
	static final String COMMAND = "/minute-rush config";
	/** The key of the number field in a "Custom..." dialog; its text replaces {@code $(value)} in the command. */
	static final String CUSTOM_KEY = "value";

	static final int[] TASK_OPTIONS = {5, 8, 10, 12, 15};
	static final int[] MINUTE_OPTIONS = {15, 20, 30, 45, 60};
	static final int[] TIME_ATTACK_MINUTE_OPTIONS = {5, 10, 15, 20, 30};

	private static final int MODE_PAGE = 2;
	private static final int DIFFICULTY_PAGE = 3;
	private static final int PVP_PAGE = 4;
	private static final int POINTS_PAGE = 5;
	private static final int TIME_PAGE = 6;
	private static final int BONUSES_PAGE = 7;
	private static final int TASKS_PAGE = 8;
	private static final int TIME_LIMIT_PAGE = 9;
	private static final int LAYOUT_PAGE = 10;
	private static final int COMEBACK_PAGE = 11;
	private static final int BONUS_AWARDS_PAGE = 12;

	private ConfigBook() {}

	/**
	 * Opens the book without touching the player's inventory: the client is told it holds the book, opens it, and
	 * is then sent its real held item back. Nothing changes on the server.
	 */
	public static void open(ServerPlayer player, MinuteRushConfig config, boolean locked) {
		openPages(player, "Minute Rush", pages(config, locked));
	}

	/** Opens any book of pages the same way, e.g. the Gauntlet task list. */
	public static void openPages(ServerPlayer player, String title, List<Component> content) {
		ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		List<Filterable<Component>> pages = content.stream().map(Filterable::passThrough).toList();
		book.set(DataComponents.WRITTEN_BOOK_CONTENT,
			new WrittenBookContent(Filterable.passThrough(title), "Minute Rush", 0, pages, true));
		int slot = player.getInventory().getSelectedSlot();
		player.connection.send(new ClientboundSetPlayerInventoryPacket(slot, book));
		player.connection.send(new ClientboundOpenBookPacket(InteractionHand.MAIN_HAND));
		player.connection.send(new ClientboundSetPlayerInventoryPacket(slot, player.getInventory().getSelectedItem().copy()));
	}

	/**
	 * A ding for a button in the book (or its "Custom..." dialog) that ran a setting command, played to the clicking
	 * player only. A low note instead when the change was refused. Page turns are handled by the client and already
	 * make the book's own sound.
	 */
	public static void clickSound(ServerPlayer player, boolean accepted) {
		net.minecraft.sounds.SoundEvent sound = accepted
			? net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP
			: net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.value();
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
			net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
			net.minecraft.sounds.SoundSource.MASTER, player.getX(), player.getY(), player.getZ(),
			0.8f, accepted ? 1.0f : 0.7f, player.getRandom().nextLong()));
	}

	/** @param locked the viewer cannot change settings right now (a match is running) */
	static List<Component> pages(MinuteRushConfig config, boolean locked) {
		return List.of(overview(config, locked), modePage(config, locked), difficultyPage(config, locked),
			pvpPage(config, locked), pointsPage(config, locked), timePage(config, locked), bonusesPage(config, locked),
			tasksPage(config, locked), timeLimitPage(config, locked), layoutPage(config, locked),
			comebackPage(config, locked), bonusAwardsPage(config, locked));
	}

	/**
	 * The first page: the game mode as the heading (click it to change mode), then that mode's settings. A page holds
	 * 14 lines: with five settings there is no room for a subtitle or a gap above the hint.
	 */
	private static Component overview(MinuteRushConfig config, boolean locked) {
		MutableComponent page = Component.empty()
			.append(Component.literal(config.mode().displayName() + " ›\n\n").withStyle(style -> style
				.withBold(true)
				.withColor(ChatFormatting.DARK_BLUE)
				.withClickEvent(new ClickEvent.ChangePage(MODE_PAGE))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Change game mode")))));
		for (Setting setting : settings(config)) {
			page.append(summary(setting.label(), setting.value(), setting.page()));
		}
		if (locked) {
			page.append(Component.literal("Locked during a match.").withStyle(ChatFormatting.DARK_RED));
		} else {
			page.append(Component.literal("Click a setting to change it.").withStyle(ChatFormatting.DARK_GRAY));
		}
		return page;
	}

	/** One line of the overview: a setting's name, its value, and the page that changes it. */
	private record Setting(String label, String value, int page) {}

	/** The current mode's settings, in the order the overview lists them. */
	private static List<Setting> settings(MinuteRushConfig config) {
		String pvp = config.pvp() ? "On" : "Off";
		if (config.mode() == GameMode.GAUNTLET) {
			return List.of(new Setting("Difficulty", difficultySummary(config), DIFFICULTY_PAGE),
				new Setting("PvP", pvp, PVP_PAGE),
				new Setting("Tasks", String.valueOf(config.gauntletTasks()), TASKS_PAGE),
				new Setting("Layout", config.gauntletAnyOrder() ? "Any order" : "In order", LAYOUT_PAGE),
				new Setting("Time limit", config.gauntletMinutes() + " min", TIME_LIMIT_PAGE));
		}
		if (config.mode() == GameMode.TIME_ATTACK) {
			return List.of(new Setting("Difficulty", capitalize(config.difficulty().id()), DIFFICULTY_PAGE),
				new Setting("PvP", pvp, PVP_PAGE),
				new Setting("Time limit", config.timeAttackMinutes() + " min", TIME_LIMIT_PAGE),
				new Setting("Comeback help", config.comeback() ? "On" : "Off", COMEBACK_PAGE),
				new Setting("Bonus Awards", config.bonusAwards() ? "On" : "Off", BONUS_AWARDS_PAGE));
		}
		return List.of(new Setting("Difficulty", capitalize(config.difficulty().id()), DIFFICULTY_PAGE),
			new Setting("PvP", pvp, PVP_PAGE),
			new Setting("Points to win", String.valueOf(config.targetScore()), POINTS_PAGE),
			new Setting("Time per round", config.roundDurationSeconds() + "s", TIME_PAGE),
			new Setting("Bonuses", bonusesSummary(config), BONUSES_PAGE));
	}

	/** The current mode's settings as "Name: Value" lines, e.g. for the lobby sidebar. */
	public static List<String> settingLines(MinuteRushConfig config) {
		return settings(config).stream().map(setting -> setting.label() + ": " + setting.value()).toList();
	}

	/** The difficulty as played: Gauntlet has no progressive, so it shows Medium there. */
	static String difficultySummary(MinuteRushConfig config) {
		return capitalize(config.effectiveDifficulty().id());
	}

	private static Component modePage(MinuteRushConfig config, boolean locked) {
		return heading("Game mode")
			.append(option(GameMode.MINUTE_RUSH.displayName(), config.mode() == GameMode.MINUTE_RUSH, locked,
				"mode " + GameMode.MINUTE_RUSH.id(), "Everyone races the same task each round. First to the points"
					+ " target wins."))
			.append(option(GameMode.GAUNTLET.displayName(), config.mode() == GameMode.GAUNTLET, locked,
				"mode " + GameMode.GAUNTLET.id(), "Everyone gets the same list of tasks, done in order at their own"
					+ " pace. First to finish them all wins."))
			.append(option(GameMode.TIME_ATTACK.displayName(), config.mode() == GameMode.TIME_ATTACK, locked,
				"mode " + GameMode.TIME_ATTACK.id(), "Do as many tasks as you can before time runs out. Easy tasks"
					+ " score 1 point, Medium 2, Hard 3. Most points wins."))
			.append(footer());
	}

	private static Component tasksPage(MinuteRushConfig config, boolean locked) {
		MutableComponent page = heading("Gauntlet tasks");
		for (int tasks : TASK_OPTIONS) {
			page.append(option(String.valueOf(tasks), tasks == config.gauntletTasks(), locked, "tasks " + tasks,
				"Finish " + tasks + " tasks to win."));
		}
		boolean custom = java.util.Arrays.stream(TASK_OPTIONS).noneMatch(tasks -> tasks == config.gauntletTasks());
		if (custom) {
			page.append(option(config.gauntletTasks() + " (custom)", true, locked, null, null));
		}
		page.append(customOption(locked, "Gauntlet tasks", "Tasks", config.gauntletTasks(), "tasks",
			"How many tasks are in the list, " + MinuteRushConfig.MIN_GAUNTLET_TASKS + " to "
				+ MinuteRushConfig.MAX_GAUNTLET_TASKS + "."));
		return page.append(footer());
	}

	private static Component layoutPage(MinuteRushConfig config, boolean locked) {
		return heading("Layout")
			.append(option("In order", !config.gauntletAnyOrder(), locked, "layout in-order",
				"One task at a time. Finish it to see the next."))
			.append(option("Any order", config.gauntletAnyOrder(), locked, "layout any-order",
				"See every task at once and do them in whatever order suits you."))
			.append(footer());
	}

	private static Component timeLimitPage(MinuteRushConfig config, boolean locked) {
		if (config.mode() == GameMode.TIME_ATTACK) {
			return timeAttackLimitPage(config, locked);
		}
		MutableComponent page = heading("Time limit");
		for (int minutes : MINUTE_OPTIONS) {
			page.append(option(minutes + " min", minutes == config.gauntletMinutes(), locked, "time-limit " + minutes,
				"The Gauntlet ends after " + minutes + " minutes. Whoever has done the most tasks wins."));
		}
		boolean custom = java.util.Arrays.stream(MINUTE_OPTIONS).noneMatch(minutes -> minutes == config.gauntletMinutes());
		if (custom) {
			page.append(option(config.gauntletMinutes() + " min (custom)", true, locked, null, null));
		}
		page.append(customOption(locked, "Time limit", "Minutes", config.gauntletMinutes(), "time-limit",
			"How long the Gauntlet lasts, in minutes (up to " + MinuteRushConfig.MAX_GAUNTLET_MINUTES + ")."));
		return page.append(footer());
	}

	private static Component timeAttackLimitPage(MinuteRushConfig config, boolean locked) {
		MutableComponent page = heading("Time limit");
		for (int minutes : TIME_ATTACK_MINUTE_OPTIONS) {
			page.append(option(minutes + " min", minutes == config.timeAttackMinutes(), locked,
				"time-limit " + minutes, "Time Attack lasts " + minutes + " minutes. Most points wins."));
		}
		boolean custom = java.util.Arrays.stream(TIME_ATTACK_MINUTE_OPTIONS)
			.noneMatch(minutes -> minutes == config.timeAttackMinutes());
		if (custom) {
			page.append(option(config.timeAttackMinutes() + " min (custom)", true, locked, null, null));
		}
		page.append(customOption(locked, "Time limit", "Minutes", config.timeAttackMinutes(), "time-limit",
			"How long Time Attack lasts, in minutes (" + MinuteRushConfig.MIN_TIME_ATTACK_MINUTES + " to "
				+ MinuteRushConfig.MAX_TIME_ATTACK_MINUTES + ")."));
		return page.append(footer());
	}

	/** Time Attack's comeback help; it has no double points, so it doesn't share the Bonuses page. */
	private static Component comebackPage(MinuteRushConfig config, boolean locked) {
		return heading("Comeback help")
			.append(option("On", config.comeback(), locked, "comeback on",
				"Players 5+ points behind the leader get Speed and Haste until they catch up."))
			.append(option("Off", !config.comeback(), locked, "comeback off", "No help for players who fall behind."))
			.append(footer());
	}

	private static Component bonusAwardsPage(MinuteRushConfig config, boolean locked) {
		return heading("Bonus Awards")
			.append(option("On", config.bonusAwards(), locked, "bonus-awards on",
				"When time runs out, 3 secret awards (like Explorer or Daredevil) are revealed, each worth bonus"
					+ " points. They can change the winner!"))
			.append(option("Off", !config.bonusAwards(), locked, "bonus-awards off", "The match ends on the points scored."))
			.append(Component.literal("\nScoring: Easy tasks 1 point, Medium 2, Hard 3.").withStyle(ChatFormatting.DARK_GRAY))
			.append(footer());
	}

	private static Component summary(String label, String value, int page) {
		return Component.literal(label + ":\n")
			.append(Component.literal(" " + value + " ›\n").withStyle(style -> style
				.withColor(ChatFormatting.DARK_BLUE)
				.withClickEvent(new ClickEvent.ChangePage(page))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Change " + label.toLowerCase())))));
	}

	private static Component difficultyPage(MinuteRushConfig config, boolean locked) {
		MutableComponent page = heading("Difficulty");
		for (MatchDifficulty difficulty : MatchDifficulty.values()) {
			// A Gauntlet's list is picked once at the start, so it has no progressive option.
			if (config.mode() == GameMode.GAUNTLET && difficulty == MatchDifficulty.PROGRESSIVE) {
				continue;
			}
			page.append(option(capitalize(difficulty.id()), difficulty == config.effectiveDifficulty(), locked,
				"difficulty " + difficulty.id(), describe(difficulty)));
		}
		return page.append(footer());
	}

	private static Component pvpPage(MinuteRushConfig config, boolean locked) {
		return heading("PvP")
			.append(option("On", config.pvp(), locked, "pvp on", "Players can hurt each other all match."))
			.append(option("Off", !config.pvp(), locked, "pvp off",
				"Players can only hurt each other during tasks that target a player."))
			.append(footer());
	}

	private static Component pointsPage(MinuteRushConfig config, boolean locked) {
		MutableComponent page = heading("Points to win");
		boolean custom = true;
		for (int points : POINT_OPTIONS) {
			custom &= points != config.targetScore();
			page.append(option(String.valueOf(points), points == config.targetScore(), locked,
				"score " + points, "First to " + points + " points wins."));
		}
		if (custom) {
			page.append(option(config.targetScore() + " (custom)", true, locked, null, null));
		}
		page.append(customOption(locked, "Points to win", "Points", config.targetScore(), "score",
			"First player to reach this many points wins the match."));
		return page.append(footer());
	}

	private static Component timePage(MinuteRushConfig config, boolean locked) {
		MutableComponent page = heading("Time per round");
		boolean custom = true;
		for (int seconds : SECOND_OPTIONS) {
			custom &= seconds != config.roundDurationSeconds();
			page.append(option(seconds + "s", seconds == config.roundDurationSeconds(), locked,
				"duration " + seconds, "Each round lasts " + seconds + " seconds."));
		}
		if (custom) {
			page.append(option(config.roundDurationSeconds() + "s (custom)", true, locked, null, null));
		}
		page.append(customOption(locked, "Time per round", "Seconds", config.roundDurationSeconds(), "duration",
			"How long each round lasts, in seconds."));
		return page.append(footer());
	}

	/** Comeback help and double point rounds share a page, so the overview still fits on one page. */
	private static Component bonusesPage(MinuteRushConfig config, boolean locked) {
		return heading("Bonuses")
			.append(Component.literal("Comeback help\n").withStyle(ChatFormatting.UNDERLINE))
			.append(option("On", config.comeback(), locked, "comeback on",
				"Players in last place, " + Comeback.GAP + "+ points behind the next player, get Speed, Haste and"
					+ " double points."))
			.append(option("Off", !config.comeback(), locked, "comeback off", "No help for players who fall behind."))
			.append(Component.literal("\nDouble point rounds\n").withStyle(ChatFormatting.UNDERLINE))
			.append(option("On", config.doublePoints(), locked, "double-points on",
				"Some rounds with an Easy, Medium or Hard task are worth 2 points, announced before they start."))
			.append(option("Off", !config.doublePoints(), locked, "double-points off", "Every round is worth 1 point."))
			.append(footer());
	}

	static String bonusesSummary(MinuteRushConfig config) {
		if (config.comeback() && config.doublePoints()) {
			return "All on";
		}
		if (config.comeback()) {
			return "Comeback";
		}
		return config.doublePoints() ? "Double points" : "Off";
	}

	private static MutableComponent heading(String title) {
		return Component.empty().append(Component.literal(title + "\n\n").withStyle(ChatFormatting.BOLD));
	}

	/**
	 * One choice. The current value is marked and not clickable; others run their command unless locked.
	 *
	 * @param args command arguments after "/minute-rush config", or null for a value with no button
	 */
	private static Component option(String label, boolean selected, boolean locked, String args, String hover) {
		if (selected) {
			return Component.literal("● " + label + "\n").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
		}
		if (locked) {
			return Component.literal("○ " + label + "\n").withStyle(style -> style
				.withColor(ChatFormatting.GRAY)
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Settings are locked during a match."))));
		}
		return Component.literal("○ " + label + "\n").withStyle(style -> style
			.withColor(ChatFormatting.DARK_BLUE)
			.withClickEvent(new ClickEvent.RunCommand(command(args)))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	/**
	 * A "Custom..." entry that opens a dialog with a number field. A book cannot take typed input and ignores
	 * suggest-command clicks, but it does open dialogs; the dialog's button runs the same command as the other
	 * options with the typed number filled in, so the command does all validation.
	 *
	 * @param setting the command word after "/minute-rush config", e.g. "score"
	 */
	private static Component customOption(boolean locked, String title, String field, int current, String setting,
			String help) {
		if (locked) {
			return Component.literal("○ Custom...\n").withStyle(ChatFormatting.GRAY);
		}
		return Component.literal("○ Custom...\n").withStyle(style -> style
			.withColor(ChatFormatting.DARK_BLUE)
			.withClickEvent(new ClickEvent.ShowDialog(Holder.direct(customDialog(title, field, current, setting, help))))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal("Enter any number."))));
	}

	static Dialog customDialog(String title, String field, int current, String setting, String help) {
		Input input = new Input(CUSTOM_KEY, new TextInput(100, Component.literal(field), true, String.valueOf(current),
			4, Optional.empty()));
		CommonDialogData common = new CommonDialogData(Component.literal(title), Optional.empty(), true, false,
			DialogAction.CLOSE, List.of(new PlainMessage(Component.literal(help), 200)), List.of(input));
		ParsedTemplate template = ParsedTemplate.CODEC
			.parse(JsonOps.INSTANCE, new JsonPrimitive(customCommand(setting)))
			.getOrThrow();
		return new NoticeDialog(common, new ActionButton(new CommonButtonData(Component.literal("Set"), 100),
			Optional.of(new CommandTemplate(template))));
	}

	/** The command template a "Custom..." dialog runs, e.g. "/minute-rush config score $(value) book". */
	static String customCommand(String setting) {
		return command(setting + " $(" + CUSTOM_KEY + ")");
	}

	private static Component footer() {
		return Component.literal("\n‹ Back").withStyle(style -> style
			.withColor(ChatFormatting.DARK_GRAY)
			.withClickEvent(new ClickEvent.ChangePage(1)));
	}

	/** The command an option runs; the trailing "book" reopens the book with the new value selected. */
	static String command(String args) {
		return COMMAND + " " + args + " book";
	}

	private static String describe(MatchDifficulty difficulty) {
		if (difficulty.mix() == null) {
			return "Starts easy, then medium, then hard. Plays as medium in Gauntlet.";
		}
		return Math.round(difficulty.mix().simpleOrEasy() * 100) + "% simple/easy, "
			+ Math.round(difficulty.mix().medium() * 100) + "% medium, "
			+ Math.round(difficulty.mix().hard() * 100) + "% hard tasks.";
	}

	private static String capitalize(String id) {
		return Character.toUpperCase(id.charAt(0)) + id.substring(1);
	}
}
