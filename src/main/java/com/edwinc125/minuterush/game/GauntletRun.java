package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.ChatTask;
import com.edwinc125.minuterush.task.MatchDifficulty;
import com.edwinc125.minuterush.task.MinuteRushTask;
import com.edwinc125.minuterush.task.TaskDifficulty;
import com.edwinc125.minuterush.task.TaskFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;

/**
 * One Gauntlet match (discussion #49): everyone gets the same list of tasks and works through it in order, at their own
 * pace. The first player to finish every task wins; when the time limit runs out, whoever has done the most (reaching
 * that count first) wins. {@link MinuteRushGame} runs the arena, the countdown and the match end, and hands the active
 * part of the match to this class.
 */
final class GauntletRun {
	/** What the run needs from the game around it. */
	interface Host {
		Collection<ServerPlayer> activePlayers();

		String name(UUID player);

		void title(ServerPlayer player, Component title, Component subtitle);

		void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch);

		void broadcast(Component message);

		void setGameDifficulty(net.minecraft.world.Difficulty difficulty);
	}

	/** How the run ended: the winners, and whether it was the time limit (rather than someone finishing). */
	record Result(List<UUID> winners, boolean timeUp) {}

	private static final int PRESENTATION_INTERVAL_TICKS = 10;

	private final Host host;
	private final MinuteRushConfig config;
	private final MatchDifficulty difficulty;
	private final List<TaskFactory.Selection> tasks;
	private final Picker picker;
	private final GauntletProgress progress;
	private final Map<UUID, ServerBossEvent> bossbars = new HashMap<>();
	private final PersonalSidebar sidebar = new PersonalSidebar();
	/** Players already told they can skip their current task. */
	private final Set<UUID> skipOffered = new HashSet<>();
	/** Votes to replace a task for everyone, by task number. */
	private final Map<Integer, Set<UUID>> replaceVotes = new HashMap<>();
	/** The tasks each player has begun (a rejoining player begins a task again only if they never did). */
	private final Map<UUID, Set<Integer>> begun = new HashMap<>();
	/** All tasks shown at once, done in any order; false: one at a time, in order. */
	private final boolean anyOrder;
	private final long limitTicks;
	private long startTick;
	private int warningsGiven;
	private boolean warmUpOver;

	/** Picks a task for a list slot, avoiding the ids given. */
	interface Picker {
		TaskFactory.Selection pick(int slot, Set<String> avoid);
	}

	private GauntletRun(Host host, MinuteRushConfig config, List<TaskFactory.Selection> tasks, Picker picker) {
		this.host = host;
		this.config = config;
		this.difficulty = config.effectiveDifficulty();
		this.tasks = new ArrayList<>(tasks);
		this.picker = picker;
		this.progress = new GauntletProgress(tasks.size());
		this.limitTicks = config.gauntletMinutes() * 60L * 20L;
		this.anyOrder = config.gauntletAnyOrder();
	}

	/**
	 * Picks the list: the first {@link GauntletRules#EASY_START_TASKS} Simple or Easy, the rest by the match difficulty,
	 * with no task twice. {@code possible} says whether a task can be done in this arena.
	 */
	static GauntletRun create(Host host, ServerLevel level, Random random, MinuteRushConfig config,
			Predicate<String> possible) {
		int count = config.gauntletTasks();
		MatchDifficulty difficulty = config.effectiveDifficulty();
		Picker picker = (slot, avoid) -> {
			Predicate<TaskFactory.Selection> fits = selection -> !avoid.contains(selection.id())
				&& possible.test(selection.id())
				&& GauntletRules.allowedAt(selection.id(), selection.difficulty(), slot, count);
			try {
				return TaskFactory.nextMatching(level, random, Set.of(), avoid, false, fits,
					GauntletRules.mix(slot, difficulty));
			} catch (IllegalArgumentException empty) {
				// Nothing fits the slot's rules: take any task that is possible and not already in the list.
				return TaskFactory.nextMatching(level, random, Set.of(), avoid, false,
					selection -> possible.test(selection.id()) && !GauntletRules.timeSensitive(selection.id()), null);
			}
		};
		List<TaskFactory.Selection> tasks = new ArrayList<>();
		Set<String> picked = new HashSet<>();
		for (int slot = 0; slot < count; slot++) {
			TaskFactory.Selection selection = picker.pick(slot, picked);
			tasks.add(selection);
			picked.add(selection.id());
		}
		return new GauntletRun(host, config, tasks, picker);
	}

	List<TaskFactory.Selection> tasks() {
		return tasks;
	}

	boolean anyOrder() {
		return anyOrder;
	}

	int taskCount() {
		return tasks.size();
	}

	/** Starts the clock and gives everyone in the match their first task. */
	void start(Collection<UUID> participants, long now) {
		startTick = now;
		for (UUID player : participants) {
			progress.join(player, now);
		}
		host.broadcast(Component.literal("The Gauntlet has begun! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
			.append(Component.literal("Finish all " + tasks.size() + " tasks" + (anyOrder ? ", in any order," : "")
				+ " first to win. You have " + config.gauntletMinutes() + " minutes. ").withStyle(ChatFormatting.WHITE))
			.append(taskListButton()));
		for (ServerPlayer player : host.activePlayers()) {
			if (anyOrder) {
				beginAll(player, true);
			} else {
				beginCurrent(player, now, true);
			}
		}
	}

	/** Any order: begins every task the player hasn't begun, quietly, then lists their tasks in chat. */
	private void beginAll(ServerPlayer player, boolean first) {
		UUID id = player.getUUID();
		com.edwinc125.minuterush.task.TaskMessages.quietly(() -> {
			for (int task : progress.remaining(id)) {
				if (!hasBegun(id, task)) {
					tasks.get(task).task().begin(player);
					markBegun(id, task);
				}
			}
		});
		if (first) {
			player.sendSystemMessage(Component.literal("Your tasks, in any order:").withStyle(ChatFormatting.GOLD,
				ChatFormatting.BOLD));
			for (int i = 0; i < tasks.size(); i++) {
				player.sendSystemMessage(numberedLine(i));
			}
			player.sendSystemMessage(Component.literal("Right click the Task List in your last hotbar slot to see "
				+ "what you have done and to replace a task.").withStyle(ChatFormatting.GRAY));
			host.title(player, Component.literal("GAUNTLET").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.literal(tasks.size() + " tasks, any order").withStyle(ChatFormatting.WHITE));
			host.sound(player, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.2f);
		}
	}

	private Component numberedLine(int task) {
		TaskFactory.Selection selection = tasks.get(task);
		return Component.literal((task + 1) + ". ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal(selection.task().description())
				.withStyle(MinuteRushGame.taskColor(selection.difficulty())));
	}

	private static Component taskListButton() {
		return button("[Task list]", "/minute-rush tasks", "Open the full list, with what you have done");
	}

	private boolean hasBegun(UUID player, int task) {
		return begun.getOrDefault(player, Set.of()).contains(task);
	}

	private void markBegun(UUID player, int task) {
		begun.computeIfAbsent(player, ignored -> new HashSet<>()).add(task);
	}

	// ------------------------------------------------------------------ ticking

	/** Advances the run; returns how it ended, or null while it goes on. */
	Result tick(long now) {
		List<UUID> finishers = new ArrayList<>();
		for (ServerPlayer player : host.activePlayers()) {
			UUID id = player.getUUID();
			if (progress.finished(id)) {
				continue;
			}
			if (anyOrder) {
				beginAll(player, false);
				for (int task : progress.remaining(id)) {
					if (tasks.get(task).task().isComplete(player)) {
						complete(player, task, now);
					}
				}
			} else {
				int current = progress.current(id);
				if (!hasBegun(id, current)) {
					beginCurrent(player, now, false);
				}
				if (tasks.get(current).task().isComplete(player)) {
					complete(player, current, now);
				} else {
					offerSkip(player, now);
				}
			}
			if (progress.finished(id)) {
				finishers.add(id);
			}
		}
		if (!finishers.isEmpty()) {
			return new Result(finishers, false);
		}
		long left = ticksLeft(now);
		warnTimeLeft(left);
		if (left <= 0) {
			return new Result(progress.leaders(), true);
		}
		if (now % PRESENTATION_INTERVAL_TICKS == 0) {
			updatePresentation(now);
		}
		return null;
	}

	long ticksLeft(long now) {
		return limitTicks - (now - startTick);
	}

	private void complete(ServerPlayer player, int task, long now) {
		UUID id = player.getUUID();
		progress.complete(id, task, now);
		skipOffered.remove(id);
		int done = progress.done(id);
		host.broadcast(Component.literal(host.name(id) + " has finished task " + done + "/" + tasks.size() + "!")
			.withStyle(ChatFormatting.AQUA));
		host.sound(player, SoundEvents.PLAYER_LEVELUP, 1.0f, 1.2f);
		for (ServerPlayer other : host.activePlayers()) {
			if (other != player) {
				host.sound(other, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 0.8f);
			}
		}
		if (!warmUpOver && done >= GauntletRules.EASY_START_TASKS) {
			endWarmUp();
		}
		if (anyOrder) {
			if (!progress.finished(id)) {
				host.title(player, Component.literal("Task done!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
					Component.literal(done + "/" + tasks.size() + " - " + tasks.get(task).task().description())
						.withStyle(ChatFormatting.WHITE));
			}
		} else if (!progress.finished(id)) {
			beginCurrent(player, now, false);
		}
		updatePresentation(now);
	}

	/** Once the first player has done the easy start, mobs move from Easy to the match difficulty. */
	private void endWarmUp() {
		warmUpOver = true;
		net.minecraft.world.Difficulty game = difficulty.gameDifficulty();
		host.setGameDifficulty(game);
		if (game != net.minecraft.world.Difficulty.EASY) {
			host.broadcast(Component.literal("The warm-up is over: mobs are now on ")
				.withStyle(ChatFormatting.GRAY)
				.append(MatchAnnouncements.modeTitle(difficulty))
				.append(Component.literal(".").withStyle(ChatFormatting.GRAY)));
		}
	}

	/** Starts the player's current task: baselines, chat and title. */
	private void beginCurrent(ServerPlayer player, long now, boolean first) {
		UUID id = player.getUUID();
		int current = progress.current(id);
		if (current < 0) {
			return;
		}
		TaskFactory.Selection selection = tasks.get(current);
		selection.task().begin(player);
		markBegun(id, current);
		int position = progress.position(id);
		player.sendSystemMessage(taskLine(position, selection));
		Component title = Component.literal(first ? "GAUNTLET" : "Task " + position + "/" + tasks.size())
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		host.title(player, title, Component.literal(selection.task().description())
			.withStyle(MinuteRushGame.taskColor(selection.difficulty())));
		host.sound(player, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.2f);
	}

	private Component taskLine(int position, TaskFactory.Selection selection) {
		return Component.literal("Task " + position + "/" + tasks.size() + ": ")
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
			.append(Component.literal(selection.task().description())
				.withStyle(style -> style.withBold(false).withColor(MinuteRushGame.taskColor(selection.difficulty()))));
	}

	private void offerSkip(ServerPlayer player, long now) {
		UUID id = player.getUUID();
		if (progress.ticksOnCurrent(id, now) < GauntletRules.SKIP_AFTER_TICKS || !skipOffered.add(id)) {
			return;
		}
		MutableComponent message = Component.literal("Stuck? ").withStyle(ChatFormatting.GRAY);
		if (tasks.size() - progress.done(id) > 1) {
			message.append(button("[Skip task]", "/skiptask",
				"Move this task to the end of your list. You still have to do it."))
				.append(Component.literal(" or ").withStyle(ChatFormatting.GRAY));
		}
		message.append(button("[Vote to replace]", "/voteskip",
			"Vote to swap this task for a new one, for everyone who hasn't done it yet."));
		player.sendSystemMessage(message);
	}

	private static Component button(String label, String command, String hover) {
		return Component.literal(label).withStyle(style -> style
			.withColor(ChatFormatting.YELLOW)
			.withClickEvent(new ClickEvent.RunCommand(command))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	private void warnTimeLeft(long left) {
		while (warningsGiven < GauntletRules.TIME_WARNINGS.length
				&& left <= GauntletRules.TIME_WARNINGS[warningsGiven]) {
			long warning = GauntletRules.TIME_WARNINGS[warningsGiven++];
			if (warning >= limitTicks) {
				continue;
			}
			host.broadcast(Component.literal(GauntletRules.warningText(warning) + " left!")
				.withStyle(warning <= 60 * 20 ? ChatFormatting.RED : ChatFormatting.YELLOW, ChatFormatting.BOLD));
			for (ServerPlayer player : host.activePlayers()) {
				host.sound(player, SoundEvents.NOTE_BLOCK_BELL.value(), 1.0f, warning <= 60 * 20 ? 1.4f : 1.0f);
			}
		}
	}

	// ------------------------------------------------------------------ player actions

	/** The tasks the player is working on: their current one (in order), or every one left (any order). */
	List<MinuteRushTask> activeTasks(UUID player) {
		List<MinuteRushTask> active = new ArrayList<>();
		for (int task : activeIndices(player)) {
			if (hasBegun(player, task)) {
				active.add(tasks.get(task).task());
			}
		}
		return active;
	}

	private List<Integer> activeIndices(UUID player) {
		if (anyOrder) {
			return progress.remaining(player);
		}
		int current = progress.current(player);
		return current < 0 ? List.of() : List.of(current);
	}

	/** Lenient keep-inventory: the death fits one of the tasks the player is working on. */
	boolean protectsDeath(UUID player, List<String> causes) {
		for (int task : activeIndices(player)) {
			if (com.edwinc125.minuterush.task.DeathRelevance.protects(tasks.get(task).id(), causes)) {
				return true;
			}
		}
		return false;
	}

	boolean hasFinished(UUID player) {
		return progress.finished(player);
	}

	/** Moves the player's current task to the end of their list. */
	String skip(ServerPlayer player, long now) {
		UUID id = player.getUUID();
		if (progress.current(id) < 0) {
			return "You have finished every task.";
		}
		if (anyOrder) {
			return "In any order there's nothing to skip: just pick another task. To swap one out for everyone, use"
				+ " /voteskip <number>.";
		}
		long wait = GauntletRules.SKIP_AFTER_TICKS - progress.ticksOnCurrent(id, now);
		if (wait > 0) {
			return "You can skip this task in " + GauntletRules.clock(wait) + ". Give it a go first!";
		}
		if (!progress.skip(id, now)) {
			return "This is your last task, so it can't be moved. Use /voteskip to replace it instead.";
		}
		skipOffered.remove(id);
		player.sendSystemMessage(Component.literal("Task moved to the end of your list.")
			.withStyle(ChatFormatting.GRAY));
		beginCurrent(player, now, false);
		updatePresentation(now);
		return "Task skipped.";
	}

	/**
	 * A vote to replace the voter's current task with a new one, for everyone who hasn't done it. It passes with the
	 * same majority as a Minute Rush skip vote, counting online players who haven't done the task.
	 */
	String voteReplace(ServerPlayer player, Integer number, long now) {
		UUID id = player.getUUID();
		if (progress.finished(id)) {
			return "You have finished every task.";
		}
		int current;
		if (anyOrder) {
			if (number == null) {
				return "Which task? Use /voteskip <number>, e.g. /voteskip 3 (see /minute-rush tasks).";
			}
			current = number - 1;
			if (current < 0 || current >= tasks.size()) {
				return "There is no task " + number + ". The list has " + tasks.size() + " tasks.";
			}
			if (progress.hasDone(id, current)) {
				return "You have already done task " + number + ".";
			}
		} else {
			current = progress.current(id);
		}
		int cooldown = SkipVote.cooldownSecondsLeft((int) Math.min(Integer.MAX_VALUE, progress.ticksOnCurrent(id, now)));
		if (cooldown > 0) {
			return "Vote to replace opens in " + cooldown + (cooldown == 1 ? " second" : " seconds")
				+ ". Give the task a chance first!";
		}
		List<UUID> eligible = host.activePlayers().stream().map(ServerPlayer::getUUID)
			.filter(other -> !progress.hasDone(other, current)).toList();
		Set<UUID> votes = replaceVotes.computeIfAbsent(current, ignored -> new HashSet<>());
		if (!votes.add(id)) {
			return "You already voted to replace this task (" + votes.size() + "/" + SkipVote.required(eligible.size())
				+ ").";
		}
		votes.retainAll(eligible);
		int needed = SkipVote.required(eligible.size());
		if (votes.size() < needed) {
			host.broadcast(Component.literal(host.name(id) + " voted to replace task \"" + tasks.get(current).task()
				.description() + "\" (" + votes.size() + "/" + needed + ").").withStyle(ChatFormatting.YELLOW));
			return MinuteRushGame.VOTE_RECORDED;
		}
		replace(current, now, "Vote passed");
		return MinuteRushGame.VOTE_RECORDED;
	}

	/** Swaps task {@code index} for a new one; players who already did it keep the credit. */
	String replace(int index, long now, String reason) {
		Set<String> avoid = new HashSet<>();
		for (TaskFactory.Selection selection : tasks) {
			avoid.add(selection.id());
		}
		String old = tasks.get(index).task().description();
		TaskFactory.Selection replacement = picker.pick(index, avoid);
		tasks.set(index, replacement);
		replaceVotes.remove(index);
		host.broadcast(Component.literal(reason + ": \"" + old + "\" is replaced with \""
			+ replacement.task().description() + "\" for everyone who hasn't done it.").withStyle(ChatFormatting.YELLOW));
		for (Set<Integer> started : begun.values()) {
			started.remove(index);
		}
		for (ServerPlayer player : host.activePlayers()) {
			UUID id = player.getUUID();
			if (anyOrder) {
				if (!progress.hasDone(id, index)) {
					beginAll(player, false);
				}
			} else if (progress.current(id) == index) {
				progress.restartCurrent(id, now);
				skipOffered.remove(id);
				beginCurrent(player, now, false);
			}
		}
		updatePresentation(now);
		return "Task replaced.";
	}

	/** The task the player is on, for an operator replacing it. -1 if none. */
	int currentIndex(UUID player) {
		return progress.current(player);
	}

	void rejoin(ServerPlayer player, long now) {
		sidebar.forget(player.getUUID());
		progress.join(player.getUUID(), now);
		int current = progress.current(player.getUUID());
		if (anyOrder) {
			beginAll(player, false);
			player.sendSystemMessage(Component.literal("You have done " + progress.done(player.getUUID()) + "/"
				+ tasks.size() + " tasks. ").withStyle(ChatFormatting.GOLD).append(taskListButton()));
		} else if (current >= 0) {
			if (hasBegun(player.getUUID(), current)) {
				player.sendSystemMessage(taskLine(progress.position(player.getUUID()), tasks.get(current)));
			} else {
				beginCurrent(player, now, false);
			}
		}
		updatePresentation(now);
	}

	void left(ServerPlayer player) {
		sidebar.forget(player.getUUID());
		ServerBossEvent bar = bossbars.get(player.getUUID());
		if (bar != null) {
			bar.removePlayer(player);
		}
	}

	/** Whether the message answers any chat task in the list, so it should be kept out of chat. */
	boolean isAnswer(ServerPlayer player, String message) {
		for (TaskFactory.Selection selection : tasks) {
			if (selection.task() instanceof ChatTask chat && chat.answers(player, message)) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ presentation

	void updatePresentation(long now) {
		List<Component> standings = standingsLines(false);
		for (ServerPlayer player : host.activePlayers()) {
			updateBossbar(player, now);
			sidebar.show(player, sidebarTitle(), playerLines(player.getUUID(), standings));
		}
	}

	/** Spectators and other non-participants see the standings only. */
	void showSpectator(ServerPlayer player) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("Standings:").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.addAll(standingsLines(false));
		sidebar.show(player, sidebarTitle(), lines);
	}

	private static Component sidebarTitle() {
		return Component.literal("GAUNTLET").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	private List<Component> playerLines(UUID player, List<Component> standings) {
		if (anyOrder) {
			return checklistLines(player);
		}
		List<Component> lines = new ArrayList<>();
		int current = progress.current(player);
		if (current < 0) {
			lines.add(Component.literal("Finished!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			lines.add(Component.literal("Time: " + GauntletRules.clock(progress.lastCompletionTick(player) - startTick))
				.withStyle(ChatFormatting.WHITE));
		} else {
			TaskFactory.Selection selection = tasks.get(current);
			lines.add(Component.literal("Task " + progress.position(player) + "/" + tasks.size() + ":")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			for (String line : GauntletRules.wrap(selection.task().description(), GauntletRules.LINE_WIDTH,
					GauntletRules.TASK_LINES)) {
				lines.add(Component.literal(line).withStyle(MinuteRushGame.taskColor(selection.difficulty())));
			}
		}
		lines.add(Component.literal(" "));
		lines.add(Component.literal("Standings:").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		int room = GauntletRules.MAX_SIDEBAR_LINES - lines.size();
		if (standings.size() > room) {
			lines.addAll(standings.subList(0, room - 1));
			lines.add(Component.literal("+" + (standings.size() - room + 1) + " more").withStyle(ChatFormatting.GRAY));
		} else {
			lines.addAll(standings);
		}
		return lines;
	}

	/**
	 * Any order: a header with your count and the leader's, then every task with a green tick (done) or red cross.
	 * When the list doesn't fit, done tasks fold into one line.
	 */
	private List<Component> checklistLines(UUID player) {
		List<Component> lines = new ArrayList<>();
		List<UUID> leaders = progress.leaders();
		MutableComponent header = Component.literal(progress.done(player) + "/" + tasks.size() + " done")
			.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
		if (!leaders.isEmpty() && !leaders.contains(player)) {
			header.append(Component.literal("  " + host.name(leaders.get(0)) + " " + progress.done(leaders.get(0)) + "/"
				+ tasks.size()).withStyle(style -> style.withBold(false).withColor(ChatFormatting.GOLD)));
		} else if (!leaders.isEmpty()) {
			header.append(Component.literal("  Leading!").withStyle(style -> style.withBold(false)
				.withColor(ChatFormatting.GOLD)));
		}
		lines.add(header);
		boolean fold = tasks.size() + 1 > GauntletRules.MAX_SIDEBAR_LINES && progress.done(player) > 0;
		if (fold) {
			lines.add(Component.literal("✔ " + progress.done(player) + " done").withStyle(ChatFormatting.GREEN));
		}
		List<String> labels = shortLabels();
		for (int i = 0; i < tasks.size(); i++) {
			boolean done = progress.hasDone(player, i);
			if (done && fold) {
				continue;
			}
			lines.add(Component.literal(done ? "✔ " : "✘ ").withStyle(done ? ChatFormatting.GREEN : ChatFormatting.RED)
				.append(Component.literal(labels.get(i)).withStyle(done ? ChatFormatting.DARK_GRAY
					: MinuteRushGame.taskColor(tasks.get(i).difficulty()))));
		}
		return lines;
	}

	/** Short forms for the sidebar; trivia questions are numbered ("Trivia question 2"). */
	List<String> shortLabels() {
		List<String> labels = new ArrayList<>();
		int trivia = 0;
		for (TaskFactory.Selection selection : tasks) {
			String label = com.edwinc125.minuterush.task.ShortText.of(selection.task().description());
			if (label.equals(com.edwinc125.minuterush.task.ShortText.TRIVIA)) {
				label += " " + ++trivia;
			}
			labels.add(label);
		}
		return labels;
	}

	/** "1. Alex 4/10" for each player, best first; finished players show their time. */
	List<Component> standingsLines(boolean withTimes) {
		List<Component> lines = new ArrayList<>();
		for (UUID player : progress.ranking()) {
			int place = progress.place(player);
			ChatFormatting color = place == 1 ? ChatFormatting.GOLD : ChatFormatting.WHITE;
			MutableComponent line = Component.literal(place + ". ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(host.name(player) + " ").withStyle(color))
				.append(Component.literal(progress.done(player) + "/" + tasks.size())
					.withStyle(progress.finished(player) ? ChatFormatting.GREEN : ChatFormatting.AQUA));
			if (withTimes && progress.done(player) > 0) {
				line.append(Component.literal(" (" + GauntletRules.clock(progress.lastCompletionTick(player) - startTick)
					+ ")").withStyle(ChatFormatting.GRAY));
			}
			lines.add(line);
		}
		return lines;
	}

	private void updateBossbar(ServerPlayer player, long now) {
		ServerBossEvent bar = bossbars.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(),
			Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
		bar.addPlayer(player);
		bar.setVisible(true);
		long left = Math.max(0, ticksLeft(now));
		Component separator = Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY);
		Component clock = Component.literal(GauntletRules.clock(left))
			.withStyle(left <= 60 * 20 ? ChatFormatting.RED : left <= 5 * 60 * 20 ? ChatFormatting.YELLOW
				: ChatFormatting.WHITE, ChatFormatting.BOLD);
		int current = progress.current(player.getUUID());
		if (current < 0) {
			bar.setName(Component.literal("Finished! ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
				.append(Component.literal(Standings.ordinal(progress.place(player.getUUID())) + " place")
					.withStyle(ChatFormatting.WHITE)).append(separator).append(clock));
			bar.setColor(BossEvent.BossBarColor.PURPLE);
		} else if (anyOrder) {
			bar.setName(Component.literal("Gauntlet: ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(progress.done(player.getUUID()) + "/" + tasks.size() + " done")
					.withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
				.append(separator).append(clock));
			bar.setColor(BossEvent.BossBarColor.BLUE);
		} else {
			TaskFactory.Selection selection = tasks.get(current);
			bar.setName(Component.literal("Task " + progress.position(player.getUUID()) + "/" + tasks.size() + ": ")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(selection.task().description())
					.withStyle(MinuteRushGame.taskColor(selection.difficulty()), ChatFormatting.BOLD))
				.append(separator).append(clock));
			bar.setColor(barColor(selection.difficulty()));
		}
		bar.setProgress(Math.max(0.0f, Math.min(1.0f, left / (float) limitTicks)));
	}

	private static BossEvent.BossBarColor barColor(TaskDifficulty difficulty) {
		return switch (difficulty) {
			case SIMPLE -> BossEvent.BossBarColor.BLUE;
			case EASY -> BossEvent.BossBarColor.GREEN;
			case MEDIUM -> BossEvent.BossBarColor.YELLOW;
			case HARD -> BossEvent.BossBarColor.RED;
		};
	}

	/** The action bar for players who can't see the sidebar: the leader, your tasks done and your place. */
	Component actionBar(UUID player) {
		Component separator = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
		List<UUID> leaders = progress.leaders();
		String leader = leaders.isEmpty() ? "-" : leaders.size() > Standings.MAX_LEADER_NAMES
			? leaders.size() + " players" : WinnerNames.join(leaders.stream().map(host::name).toList());
		int top = leaders.isEmpty() ? 0 : progress.done(leaders.get(0));
		int place = progress.place(player);
		int players = progress.players().size();
		ChatFormatting placeColor = place == 1 ? ChatFormatting.GOLD
			: players > 1 && place == players ? ChatFormatting.RED : ChatFormatting.WHITE;
		return Component.empty()
			.append(Component.literal("Leader: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(leader).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(top + "/" + tasks.size()).withStyle(ChatFormatting.YELLOW))
			.append(separator)
			.append(Component.literal("You: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(progress.done(player) + "/" + tasks.size())
				.withStyle(place == 1 ? ChatFormatting.GREEN : ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(Standings.ordinal(place) + "/" + players).withStyle(placeColor));
	}

	/** At the match end: personal bossbars go (the game's own shows the return countdown) and the sidebars show the
	 * final standings. */
	void showFinalStandings(Collection<ServerPlayer> viewers) {
		for (ServerBossEvent bar : bossbars.values()) {
			bar.removeAllPlayers();
			bar.setVisible(false);
		}
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("Final standings:").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.addAll(standingsLines(true));
		for (ServerPlayer player : viewers) {
			sidebar.show(player, sidebarTitle(), lines);
		}
	}

	/** Removes everything this run put on players' screens. */
	void clear(Collection<ServerPlayer> online) {
		for (ServerBossEvent bar : bossbars.values()) {
			bar.removeAllPlayers();
			bar.setVisible(false);
		}
		bossbars.clear();
		for (ServerPlayer player : online) {
			sidebar.hide(player);
		}
	}

	/**
	 * The task list book: every task in full, with a green tick (done) or red cross, the one you're on marked (in
	 * order), and a button to vote to replace each task you haven't done.
	 */
	List<Component> bookPages(UUID player) {
		List<Component> pages = new ArrayList<>();
		MutableComponent page = null;
		int onPage = 0;
		int current = progress.current(player);
		for (int i = 0; i < tasks.size(); i++) {
			if (page == null || onPage == 4) {
				page = Component.empty().append(Component.literal("Gauntlet tasks " + progress.done(player) + "/"
					+ tasks.size() + "\n\n").withStyle(ChatFormatting.BOLD));
				pages.add(page);
				onPage = 0;
			}
			boolean done = progress.hasDone(player, i);
			TaskFactory.Selection selection = tasks.get(i);
			String mark = done ? "✔ " : !anyOrder && i == current ? "▶ " : "✘ ";
			ChatFormatting markColor = done ? ChatFormatting.DARK_GREEN : !anyOrder && i == current
				? ChatFormatting.GOLD : ChatFormatting.DARK_RED;
			page.append(Component.literal(mark).withStyle(markColor))
				.append(Component.literal((i + 1) + ". " + selection.task().description())
					.withStyle(style -> style.withColor(done ? ChatFormatting.DARK_GRAY : ChatFormatting.BLACK)
						.withHoverEvent(new HoverEvent.ShowText(Component.literal(capitalize(selection.difficulty().name()))
							.withStyle(MinuteRushGame.taskColor(selection.difficulty()))))));
			if (!done && (anyOrder || i == current)) {
				int number = i + 1;
				page.append(Component.literal(" [replace]").withStyle(style -> style
					.withColor(ChatFormatting.DARK_BLUE)
					.withClickEvent(new ClickEvent.RunCommand(anyOrder ? "/voteskip " + number : "/voteskip"))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal(
						"Vote to swap this task for a new one, for everyone who hasn't done it")))));
			}
			page.append(Component.literal("\n\n"));
			onPage++;
		}
		return pages;
	}

	private static String capitalize(String name) {
		return name.charAt(0) + name.substring(1).toLowerCase(java.util.Locale.ROOT);
	}

	/** Time from the start to the player's last completed task. */
	String finishTime(UUID player) {
		return GauntletRules.clock(progress.lastCompletionTick(player) - startTick);
	}

	int done(UUID player) {
		return progress.done(player);
	}
}
