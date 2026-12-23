package com.edwinc125.minuterush.command;

import com.edwinc125.minuterush.config.GameMode;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.game.MinuteRushGame;
import com.edwinc125.minuterush.task.MatchDifficulty;
import java.util.function.Supplier;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;

public final class MinuteRushCommands {
	private MinuteRushCommands() {}

	public static void register(com.mojang.brigadier.CommandDispatcher<CommandSourceStack> dispatcher,
			Supplier<MinuteRushGame> gameSupplier) {
		// Anyone can use config, status and reset; other match controls need an operator.
		dispatcher.register(Commands.literal("minute-rush")
			.then(Commands.literal("start").requires(MinuteRushCommands::isOperator)
				.executes(context -> execute(context.getSource(), gameSupplier, "start")))
			.then(Commands.literal("solo-start").requires(MinuteRushCommands::isOperator)
				.executes(context -> soloStart(context.getSource(), gameSupplier)))
			.then(Commands.literal("solo-exit").requires(MinuteRushCommands::isOperator)
				.executes(context -> execute(context.getSource(), gameSupplier, "solo-exit")))
			.then(Commands.literal("skip").requires(MinuteRushCommands::isOperator)
				.executes(context -> execute(context.getSource(), gameSupplier, "skip")))
			.then(Commands.literal("test").requires(MinuteRushCommands::isOperator)
				.then(Commands.literal("skip")
					.executes(context -> testSkip(context.getSource(), gameSupplier)))
				.then(Commands.argument("category", StringArgumentType.word())
					.suggests((context, builder) -> SharedSuggestionProvider.suggest(
						java.util.List.of("movement", "crafting", "combat", "basic", "interactive",
							"death", "quickfire", "maths", "survival", "biomes"), builder))
					.executes(context -> testStart(context.getSource(), gameSupplier,
						StringArgumentType.getString(context, "category")))))
			.then(Commands.literal("reset")
				.executes(context -> reset(context.getSource(), gameSupplier)))
			.then(Commands.literal("config")
				.executes(context -> openBook(context.getSource(), gameSupplier))
				.then(Commands.literal("score")
					.then(withBook(Commands.argument("value", IntegerArgumentType.integer(1)), (context, book) -> {
						int value = IntegerArgumentType.getInteger(context, "value");
						return change(context.getSource(), gameSupplier, book, "points to win", String.valueOf(value),
							game -> game.setTargetScore(value));
					})))
				.then(Commands.literal("duration")
					.then(withBook(Commands.argument("seconds", IntegerArgumentType.integer(1)), (context, book) -> {
						int seconds = IntegerArgumentType.getInteger(context, "seconds");
						return change(context.getSource(), gameSupplier, book, "time per round", seconds + "s",
							game -> game.setRoundDurationSeconds(seconds));
					})))
				.then(Commands.literal("difficulty")
					.then(withBook(Commands.argument("mode", StringArgumentType.word())
						.suggests((context, builder) -> SharedSuggestionProvider.suggest(
							java.util.Arrays.stream(MatchDifficulty.values()).map(MatchDifficulty::id), builder)),
						(context, book) -> {
							String mode = StringArgumentType.getString(context, "mode");
							MatchDifficulty difficulty = MatchDifficulty.parse(mode);
							if (difficulty == null) {
								context.getSource().sendFailure(Component.literal("Unknown difficulty \"" + mode
									+ "\". Use easy, medium, hard or progressive."));
								return 0;
							}
							return change(context.getSource(), gameSupplier, book, "difficulty", difficulty.id(),
								game -> game.setDifficulty(difficulty));
						})))
				.then(Commands.literal("mode")
					.then(withBook(Commands.argument("mode", StringArgumentType.word())
						.suggests((context, builder) -> SharedSuggestionProvider.suggest(
							java.util.Arrays.stream(GameMode.values()).map(GameMode::id), builder)),
						(context, book) -> {
							String id = StringArgumentType.getString(context, "mode");
							GameMode mode = GameMode.parse(id);
							if (mode == null) {
								context.getSource().sendFailure(Component.literal("Unknown game mode \"" + id
									+ "\". Use minute-rush, gauntlet or time-attack."));
								return 0;
							}
							return change(context.getSource(), gameSupplier, book, "the game mode", mode.displayName(),
								game -> game.setMode(mode));
						})))
				.then(Commands.literal("tasks")
					.then(withBook(Commands.argument("count", IntegerArgumentType.integer(1)),
						(context, book) -> {
							int count = IntegerArgumentType.getInteger(context, "count");
							if (count < MinuteRushConfig.MIN_GAUNTLET_TASKS || count > MinuteRushConfig.MAX_GAUNTLET_TASKS) {
								return refuse(context.getSource(), book, "A Gauntlet has "
									+ MinuteRushConfig.MIN_GAUNTLET_TASKS + " to " + MinuteRushConfig.MAX_GAUNTLET_TASKS
									+ " tasks, so the list fits the sidebar.");
							}
							return change(context.getSource(), gameSupplier, book, "Gauntlet tasks",
								String.valueOf(count), game -> game.setGauntletTasks(count));
						})))
				.then(Commands.literal("layout")
					.then(withBook(Commands.literal("in-order"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "the Gauntlet layout", "in order", game -> game.setGauntletAnyOrder(false))))
					.then(withBook(Commands.literal("any-order"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "the Gauntlet layout", "any order", game -> game.setGauntletAnyOrder(true)))))
				.then(Commands.literal("time-limit")
					.then(withBook(Commands.argument("minutes", IntegerArgumentType.integer(1)),
						(context, book) -> {
							int minutes = IntegerArgumentType.getInteger(context, "minutes");
							MinuteRushGame current = gameSupplier.get();
							if (current != null && current.config().mode() == GameMode.TIME_ATTACK) {
								if (minutes < MinuteRushConfig.MIN_TIME_ATTACK_MINUTES
										|| minutes > MinuteRushConfig.MAX_TIME_ATTACK_MINUTES) {
									return refuse(context.getSource(), book, "A Time Attack lasts "
										+ MinuteRushConfig.MIN_TIME_ATTACK_MINUTES + " to "
										+ MinuteRushConfig.MAX_TIME_ATTACK_MINUTES + " minutes.");
								}
								return change(context.getSource(), gameSupplier, book, "the Time Attack time limit",
									minutes + " minutes", game -> game.setTimeAttackMinutes(minutes));
							}
							if (minutes > MinuteRushConfig.MAX_GAUNTLET_MINUTES) {
								return refuse(context.getSource(), book, "The time limit can be at most "
									+ MinuteRushConfig.MAX_GAUNTLET_MINUTES + " minutes.");
							}
							return change(context.getSource(), gameSupplier, book, "the Gauntlet time limit",
								minutes + " minutes", game -> game.setGauntletMinutes(minutes));
						})))
				.then(Commands.literal("pvp")
					.then(withBook(Commands.literal("on"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "PvP", "on", game -> game.setPvp(true))))
					.then(withBook(Commands.literal("off"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "PvP", "off", game -> game.setPvp(false)))))
				.then(Commands.literal("comeback")
					.then(withBook(Commands.literal("on"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "comeback help", "on", game -> game.setComeback(true))))
					.then(withBook(Commands.literal("off"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "comeback help", "off", game -> game.setComeback(false)))))
				.then(Commands.literal("bonus-awards")
					.then(withBook(Commands.literal("on"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "Bonus Awards", "on", game -> game.setBonusAwards(true))))
					.then(withBook(Commands.literal("off"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "Bonus Awards", "off", game -> game.setBonusAwards(false)))))
				.then(Commands.literal("double-points")
					.then(withBook(Commands.literal("on"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "double point rounds", "on", game -> game.setDoublePoints(true))))
					.then(withBook(Commands.literal("off"), (context, book) -> change(context.getSource(),
						gameSupplier, book, "double point rounds", "off", game -> game.setDoublePoints(false))))))
			.then(Commands.literal("tasks")
				.executes(context -> taskList(context.getSource(), gameSupplier)))
			.then(Commands.literal("stats")
				.executes(context -> stats(context.getSource(), gameSupplier)))
			.then(Commands.literal("spectate")
				.executes(context -> spectate(context.getSource(), gameSupplier, null))
				.then(Commands.argument("player", StringArgumentType.word())
					.suggests((context, builder) -> SharedSuggestionProvider.suggest(gameSupplier.get() == null
						? java.util.List.<String>of() : gameSupplier.get().watchableNames(), builder))
					.executes(context -> spectate(context.getSource(), gameSupplier,
						StringArgumentType.getString(context, "player")))))
			.then(Commands.literal("status")
				.executes(context -> status(context.getSource(), gameSupplier))));
		dispatcher.register(Commands.literal("voteskip")
			.executes(context -> voteSkip(context.getSource(), gameSupplier, null))
			.then(Commands.argument("task", IntegerArgumentType.integer(1))
				.executes(context -> voteSkip(context.getSource(), gameSupplier,
					IntegerArgumentType.getInteger(context, "task")))));
		dispatcher.register(Commands.literal("skiptask")
			.executes(context -> skipTask(context.getSource(), gameSupplier)));
	}

	private static boolean isOperator(CommandSourceStack source) {
		return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	private interface SettingChange {
		int run(com.mojang.brigadier.context.CommandContext<CommandSourceStack> context, boolean reopenBook)
			throws com.mojang.brigadier.exceptions.CommandSyntaxException;
	}

	/** Makes the node run the change, and adds a trailing "book" (used by the book's buttons) that reopens the book. */
	private static <T extends com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, T>> T withBook(
			T node, SettingChange change) {
		return node.executes(context -> change.run(context, false))
			.then(Commands.literal("book").executes(context -> change.run(context, true)));
	}

	private static int openBook(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		ConfigBook.open(source.getPlayer(), game.config(), isLocked(game));
		return 1;
	}

	/** Nobody, operators included, can change settings while a match is running (issue #39). */
	private static boolean isLocked(MinuteRushGame game) {
		return game.isMatchInProgress();
	}

	private static int change(CommandSourceStack source, Supplier<MinuteRushGame> supplier, boolean reopenBook,
			String setting, String value, java.util.function.Consumer<MinuteRushGame> apply) {
		MinuteRushGame game = supplier.get();
		if (game == null) {
			source.sendFailure(Component.literal("The server is not ready."));
			return 0;
		}
		if (isLocked(game)) {
			source.sendFailure(Component.literal("Settings can't be changed during a match."));
			if (reopenBook && source.getPlayer() != null) {
				ConfigBook.clickSound(source.getPlayer(), false);
			}
			return 0;
		}
		apply.accept(game);
		// Tell everyone, since any player can change settings.
		source.getServer().getPlayerList().broadcastSystemMessage(
			Component.literal(source.getTextName() + " set " + setting + " to " + value + "."), false);
		if (reopenBook && source.getPlayer() != null) {
			ConfigBook.clickSound(source.getPlayer(), true);
			ConfigBook.open(source.getPlayer(), game.config(), isLocked(game));
		}
		return 1;
	}

	private static int execute(CommandSourceStack source, Supplier<MinuteRushGame> supplier, String action) {
		MinuteRushGame game = supplier.get();
		if (game == null) {
			source.sendFailure(Component.literal("The server is not ready."));
			return 0;
		}
		String message = switch (action) {
			case "start" -> game.start();
			case "solo-exit" -> game.reset("Singleplayer test mode stopped.");
			case "skip" -> source.getPlayer() != null && game.isCategoryTest(source.getPlayer())
				? game.skipTestTask(source.getPlayer())
				: source.getPlayer() != null && game.state() == com.edwinc125.minuterush.game.MatchState.RUN_ACTIVE
					? game.replaceOwnTask(source.getPlayer()) : game.skipRound();
			default -> "Unknown command action.";
		};
		source.sendSuccess(() -> Component.literal(message), true);
		return 1;
	}

	private static int testStart(CommandSourceStack source, Supplier<MinuteRushGame> supplier, String category) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as an operator player in a world."));
			return 0;
		}
		String message = game.startCategoryTest(source.getPlayer(), category);
		if (message.startsWith("Unknown") || message.startsWith("No tasks")) {
			source.sendFailure(Component.literal(message));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(message), true);
		return 1;
	}

	private static int testSkip(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as an operator player in a world."));
			return 0;
		}
		String message = game.skipTestTask(source.getPlayer());
		if (message.startsWith("No category")) {
			source.sendFailure(Component.literal(message));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(message), true);
		return 1;
	}

	/** Refuses a setting value, with the low note when it came from the book. */
	private static int refuse(CommandSourceStack source, boolean fromBook, String reason) {
		source.sendFailure(Component.literal(reason));
		if (fromBook && source.getPlayer() != null) {
			ConfigBook.clickSound(source.getPlayer(), false);
		}
		return 0;
	}

	private static int stats(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		ConfigBook.openPages(source.getPlayer(), "Stats and records", game.statsPages(source.getPlayer()));
		return 1;
	}

	/** Opens the spectator menu, or jumps to {@code target} when one is named. */
	private static int spectate(CommandSourceStack source, Supplier<MinuteRushGame> supplier, String target) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		String refusal = target == null ? game.openSpectatorMenu(source.getPlayer())
			: game.watch(source.getPlayer(), target);
		if (refusal != null) {
			source.sendFailure(Component.literal(refusal));
			return 0;
		}
		return 1;
	}

	private static int taskList(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		java.util.List<Component> pages = game.taskListPages(source.getPlayer());
		if (pages == null) {
			source.sendFailure(Component.literal("There is no task list to show right now: it is there during a Gauntlet or Time Attack."));
			return 0;
		}
		ConfigBook.openPages(source.getPlayer(), game.taskListTitle(), pages);
		return 1;
	}

	private static int skipTask(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		String message = game.skipTask(source.getPlayer());
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int voteSkip(CommandSourceStack source, Supplier<MinuteRushGame> supplier, Integer task) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}

		String message = game.voteSkip(source.getPlayer(), task);
		if (!message.equals(MinuteRushGame.VOTE_RECORDED)) {
			source.sendFailure(Component.literal(message));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int reset(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null) {
			source.sendFailure(Component.literal("The server is not ready."));
			return 0;
		}
		if (isOperator(source)) {
			String message = game.reset("Match reset.");
			source.sendSuccess(() -> Component.literal(message), true);
			return 1;
		}
		if (source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a match participant."));
			return 0;
		}
		String message = game.voteReset(source.getPlayer());
		if (!message.equals(MinuteRushGame.VOTE_RECORDED)) {
			source.sendFailure(Component.literal(message));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int soloStart(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null || source.getPlayer() == null) {
			source.sendFailure(Component.literal("Run this command as a player in a world."));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(game.startSolo(source.getPlayer())), true);
		return 1;
	}

	private static int status(CommandSourceStack source, Supplier<MinuteRushGame> supplier) {
		MinuteRushGame game = supplier.get();
		if (game == null) {
			source.sendFailure(Component.literal("The server is not ready."));
			return 0;
		}
		source.sendSuccess(() -> Component.literal(game.status()), false);
		return 1;
	}
}
