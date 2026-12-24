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
 * that count first) wins. Time Attack runs here too: the same in-order list, but it keeps growing, tasks score 1, 2 or
 * 3 points by difficulty, a stuck player can skip a task for no points, and the most points when time runs out wins. {@link MinuteRushGame} runs the arena, the countdown and the match end, and hands the active
 * part of the match to this class.
 */
final class GauntletRun {
	/** What the run needs from the game around it. */
	interface Host {
		Collection<ServerPlayer> activePlayers();

		String name(UUID player);

		void title(ServerPlayer player, Component title, Component subtitle);

		/** A title that stays up for {@code stayTicks}, for the Bonus Awards reveal. */
		void title(ServerPlayer player, Component title, Component subtitle, int stayTicks);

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
	private final Map<Integer, SkipVote> replaceVotes = new HashMap<>();
	/** The tasks each player has begun (a rejoining player begins a task again only if they never did). */
	private final Map<UUID, Set<Integer>> begun = new HashMap<>();
	/** All tasks shown at once, done in any order; false: one at a time, in order. */
	private final boolean anyOrder;
	/** Time Attack rather than a Gauntlet. */
	private final boolean timeAttack;
	/** Time Attack: no more tasks could be found, so the list stopped growing. */
	private boolean growFailed;
	/** Players getting comeback help (Time Attack). */
	private final Set<UUID> comebackGiven = new HashSet<>();
	/** Time Attack: each player's skips in a row; every finished task takes 1 off. */
	private final Map<UUID, Integer> skipsInARow = new HashMap<>();
	/** Time Attack: Hard tasks finished in a row without skipping a Hard task. */
	private final Map<UUID, Integer> hardStreak = new HashMap<>();
	/** Time Attack: what the Bonus Awards are judged on. */
	private final AwardTracker awardTracker = new AwardTracker();
	private final Map<UUID, Long> longestOnTask = new HashMap<>();
	private final Map<UUID, Long> fastestTask = new HashMap<>();
	private final Map<UUID, Integer> hardDone = new HashMap<>();
	private final Map<UUID, Integer> skipsTaken = new HashMap<>();
	private final Map<UUID, Integer> chatAnswers = new HashMap<>();
	private final Map<UUID, Set<String>> kindsDone = new HashMap<>();
	/** Points with 3 minutes left, and places with 5 minutes left (Late Bloomer, Rising Star); null until then. */
	private Map<UUID, Integer> pointsAtLateMark;
	private Map<UUID, Integer> placesAtRiseMark;
	private net.minecraft.world.Difficulty gameDifficulty = net.minecraft.world.Difficulty.EASY;
	private final long limitTicks;
	private long startTick;
	private int warningsGiven;
	private boolean warmUpOver;

	/** Picks a task for a list slot, avoiding the ids given. */
	interface Picker {
		TaskFactory.Selection pick(int slot, Set<String> avoid);

		/** As {@link #pick}, but only from one difficulty tier; throws IllegalArgumentException when none fits. */
		TaskFactory.Selection pickTier(int slot, Set<String> avoid, com.edwinc125.minuterush.task.DifficultyMix.Tier tier);
	}

	private GauntletRun(Host host, MinuteRushConfig config, List<TaskFactory.Selection> tasks, Picker picker) {
		this.host = host;
		this.config = config;
		this.difficulty = config.effectiveDifficulty();
		this.tasks = new ArrayList<>(tasks);
		this.picker = picker;
		this.progress = new GauntletProgress(tasks.size());
		this.limitTicks = config.runMinutes() * 60L * 20L;
		this.timeAttack = config.mode() == com.edwinc125.minuterush.config.GameMode.TIME_ATTACK;
		this.anyOrder = !timeAttack && config.gauntletAnyOrder();
	}

	/**
	 * Picks the list: the first {@link GauntletRules#EASY_START_TASKS} Simple or Easy, the rest by the match difficulty,
	 * with no task twice. {@code possible} says whether a task can be done in this arena.
	 */
	static GauntletRun create(Host host, ServerLevel level, Random random, MinuteRushConfig config,
			Predicate<String> possible) {
		boolean timeAttack = config.mode() == com.edwinc125.minuterush.config.GameMode.TIME_ATTACK;
		int count = timeAttack ? GauntletRules.TIME_ATTACK_START_TASKS : config.gauntletTasks();
		MatchDifficulty difficulty = config.effectiveDifficulty();
		Picker picker = new Picker() {
			@Override
			public TaskFactory.Selection pick(int slot, Set<String> avoid) {
				return pickWith(slot, avoid, null);
			}

			@Override
			public TaskFactory.Selection pickTier(int slot, Set<String> avoid,
					com.edwinc125.minuterush.task.DifficultyMix.Tier tier) {
				return pickWith(slot, avoid, tier);
			}

			private TaskFactory.Selection pickWith(int slot, Set<String> avoid,
					com.edwinc125.minuterush.task.DifficultyMix.Tier tier) {
				Predicate<TaskFactory.Selection> fits = selection -> !avoid.contains(selection.id())
					&& possible.test(selection.id())
					&& GauntletRules.fitsClock(selection.id(), slot, timeAttack, !timeAttack && config.gauntletAnyOrder(),
						config.runMinutes(), count, MatchWorld.DAY_TIME)
					&& (timeAttack
						? GauntletRules.allowedFrom(selection.id(), selection.difficulty(), slot,
							GauntletRules.TIME_ATTACK_LATE_FROM)
						: GauntletRules.allowedAt(selection.id(), selection.difficulty(), slot, count));
				if (tier != null) {
					return TaskFactory.nextMatching(level, random, Set.of(), avoid, false,
						fits.and(selection -> com.edwinc125.minuterush.task.DifficultyMix.Tier.of(selection.difficulty()) == tier),
						null);
				}
				try {
					return TaskFactory.nextMatching(level, random, Set.of(), avoid, false, fits,
						timeAttack ? GauntletRules.timeAttackMix(slot, difficulty) : GauntletRules.mix(slot, difficulty));
				} catch (IllegalArgumentException empty) {
					// Nothing fits the slot's rules: take any task that is possible and not already in the list.
					return TaskFactory.nextMatching(level, random, Set.of(), avoid, false,
						selection -> possible.test(selection.id()) && !GauntletRules.timeSensitive(selection.id()), null);
				}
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

	boolean timeAttack() {
		return timeAttack;
	}

	/** What a task is worth: 1 in a Gauntlet, 1, 2 or 3 by difficulty in Time Attack. */
	private int points(int task) {
		return timeAttack ? GauntletRules.points(tasks.get(task).difficulty()) : 1;
	}

	private int easyStart() {
		return timeAttack ? GauntletRules.TIME_ATTACK_EASY_START_TASKS : GauntletRules.EASY_START_TASKS;
	}

	private String modeTitle() {
		return timeAttack ? "TIME ATTACK" : "GAUNTLET";
	}

	/** "Task 4/10" in a Gauntlet; "Task 7" in Time Attack, whose list has no end. */
	private String taskLabel(UUID player) {
		return timeAttack ? "Task " + (progress.passed(player) + 1)
			: "Task " + progress.position(player) + "/" + tasks.size();
	}

	private static String pointsText(int points) {
		return points + (points == 1 ? " point" : " points");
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
		if (timeAttack) {
			for (ServerPlayer player : host.activePlayers()) {
				awardTracker.begin(player);
			}
		}
		if (timeAttack) {
			host.broadcast(Component.literal("Time Attack has begun! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal("Score as many points as you can in " + config.timeAttackMinutes()
					+ " minutes: Simple and Easy tasks are worth 1, Medium 2 and Hard 3. Stuck? Skip a task after "
					+ "20 to 40 seconds (longer for harder tasks), for no points. Hard tasks in a row score a streak bonus. ")
					.withStyle(ChatFormatting.WHITE))
				.append(taskListButton()));
		} else {
			host.broadcast(Component.literal("The Gauntlet has begun! ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal("Finish all " + tasks.size() + " tasks" + (anyOrder ? ", in any order," : "")
					+ " first to win. You have " + config.gauntletMinutes() + " minutes. ").withStyle(ChatFormatting.WHITE))
				.append(taskListButton()));
		}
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
			if (progress.finished(id) && !timeAttack) {
				finishers.add(id);
			}
		}
		if (!finishers.isEmpty()) {
			return new Result(finishers, false);
		}
		checkReplaceVotes(now);
		growIfNeeded();
		comebackHelp(now);
		long left = ticksLeft(now);
		if (timeAttack) {
			trackAwards(left);
		}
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
		int worth = points(task);
		int bonus = 0;
		int streak = 0;
		if (timeAttack) {
			skipsInARow.computeIfPresent(id, (ignored, count) -> count > 1 ? count - 1 : null);
			if (tasks.get(task).difficulty() == TaskDifficulty.HARD) {
				streak = hardStreak.merge(id, 1, Integer::sum);
				bonus = GauntletRules.streakBonus(streak);
			}
		}
		if (timeAttack) {
			recordFinished(id, task, progress.ticksOnCurrent(id, now));
		}
		progress.complete(id, task, now, worth + bonus);
		skipOffered.remove(id);
		int done = progress.done(id);
		if (timeAttack) {
			MutableComponent message = Component.literal(host.name(id) + " has finished task " + (task + 1) + "! ")
				.withStyle(ChatFormatting.AQUA)
				.append(Component.literal("+" + worth).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			if (bonus > 0) {
				message.append(Component.literal(" +" + bonus + " Hard streak x" + streak)
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			}
			host.broadcast(message.append(Component.literal(" (" + pointsText(progress.points(id)) + ")")
				.withStyle(ChatFormatting.GRAY)));
		} else {
			host.broadcast(Component.literal(host.name(id) + " has finished task " + done + "/" + tasks.size() + "!")
				.withStyle(ChatFormatting.AQUA));
		}
		host.sound(player, SoundEvents.PLAYER_LEVELUP, 1.0f, 1.2f);
		for (ServerPlayer other : host.activePlayers()) {
			if (other != player) {
				host.sound(other, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.6f, 0.8f);
			}
		}
		if (!warmUpOver && done >= easyStart()) {
			warmUpOver = true;
		}
		updateGameDifficulty();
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

	/**
	 * Once the first player has done the easy start, mobs move from Easy to the match difficulty. In a progressive Time
	 * Attack they keep stepping up (Easy, Normal, Hard) as the furthest player reaches harder parts of the list.
	 */
	private void updateGameDifficulty() {
		if (!warmUpOver) {
			return;
		}
		MatchDifficulty phase = difficulty;
		if (timeAttack) {
			int furthest = 0;
			for (UUID player : progress.players()) {
				furthest = Math.max(furthest, progress.passed(player));
			}
			phase = GauntletRules.phase(furthest, difficulty);
		}
		net.minecraft.world.Difficulty game = phase.gameDifficulty();
		if (game == null || game == gameDifficulty) {
			return;
		}
		gameDifficulty = game;
		host.setGameDifficulty(game);
		host.broadcast(Component.literal(difficulty == MatchDifficulty.PROGRESSIVE
				? "Tasks are getting harder: mobs are now on " : "The warm-up is over: mobs are now on ")
			.withStyle(ChatFormatting.GRAY)
			.append(MatchAnnouncements.modeTitle(phase))
			.append(Component.literal(".").withStyle(ChatFormatting.GRAY)));
	}

	/** Time Attack: adds tasks once anyone gets near the end of the list, so nobody runs out. */
	private void growIfNeeded() {
		if (!timeAttack || growFailed) {
			return;
		}
		for (UUID player : progress.players()) {
			if (progress.remaining(player).size() <= GauntletRules.TIME_ATTACK_GROW_WITHIN) {
				grow();
				return;
			}
		}
	}

	private void grow() {
		Set<String> avoid = new HashSet<>();
		for (TaskFactory.Selection selection : tasks) {
			avoid.add(selection.id());
		}
		int target = tasks.size() + GauntletRules.TIME_ATTACK_GROW_BY;
		try {
			while (tasks.size() < target) {
				TaskFactory.Selection selection = picker.pick(tasks.size(), avoid);
				tasks.add(selection);
				avoid.add(selection.id());
			}
		} catch (IllegalArgumentException noneLeft) {
			growFailed = true;
		}
		progress.extend(tasks.size());
	}

	/**
	 * Time Attack comeback help: players {@link GauntletRules#TIME_ATTACK_COMEBACK_GAP} or more points behind the leader
	 * get Speed and Haste until they catch up. There are no double points in Time Attack.
	 */
	private void comebackHelp(long now) {
		if (!timeAttack || !config.comeback() || now % 20 != 0) {
			return;
		}
		List<UUID> leaders = progress.leaders();
		int top = leaders.isEmpty() ? 0 : progress.points(leaders.get(0));
		for (ServerPlayer player : host.activePlayers()) {
			UUID id = player.getUUID();
			if (top - progress.points(id) >= GauntletRules.TIME_ATTACK_COMEBACK_GAP) {
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.SPEED, 60, 0, true, false, true));
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
					net.minecraft.world.effect.MobEffects.HASTE, 60, 0, true, false, true));
				if (comebackGiven.add(id)) {
					player.sendSystemMessage(Component.literal("Comeback help: you're " + (top - progress.points(id))
						+ " points behind the leader, so you get Speed and Haste until you're within "
						+ (GauntletRules.TIME_ATTACK_COMEBACK_GAP - 1) + ".").withStyle(ChatFormatting.LIGHT_PURPLE));
				}
			} else if (comebackGiven.remove(id)) {
				player.sendSystemMessage(Component.literal("You've caught up: comeback help is off.")
					.withStyle(ChatFormatting.GRAY));
			}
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
		player.sendSystemMessage(taskLine(id, current));
		Component title = Component.literal(first ? modeTitle() : taskLabel(id))
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		MutableComponent subtitle = Component.literal(selection.task().description())
			.withStyle(MinuteRushGame.taskColor(selection.difficulty()));
		if (timeAttack) {
			subtitle.append(Component.literal(" +" + points(current)).withStyle(ChatFormatting.GREEN));
		}
		host.title(player, title, subtitle);
		host.sound(player, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.2f);
	}

	private Component taskLine(UUID player, int task) {
		TaskFactory.Selection selection = tasks.get(task);
		return Component.literal(taskLabel(player) + (timeAttack ? " (+" + points(task) + "): " : ": "))
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
			.append(Component.literal(selection.task().description())
				.withStyle(style -> style.withBold(false).withColor(MinuteRushGame.taskColor(selection.difficulty()))));
	}

	private void offerSkip(ServerPlayer player, long now) {
		UUID id = player.getUUID();
		if (progress.ticksOnCurrent(id, now) < skipAfterTicks(id) || !skipOffered.add(id)) {
			return;
		}
		MutableComponent message = Component.literal("Stuck? ").withStyle(ChatFormatting.GRAY);
		if (timeAttack) {
			int cost = GauntletRules.skipCost(skipsInARow.getOrDefault(id, 0));
			boolean hard = tasks.get(progress.current(id)).difficulty() == TaskDifficulty.HARD;
			String note = cost > 0 ? " (no points, and costs " + cost + " point: too many skips in a row)"
				: hard && hardStreak.getOrDefault(id, 0) > 0 ? " (no points, and ends your Hard streak)" : " (no points)";
			player.sendSystemMessage(message.append(button("[Skip task]", "/skiptask",
				"Move on to the next task. You get no points for this one."))
				.append(Component.literal(note).withStyle(cost > 0 ? ChatFormatting.RED : ChatFormatting.GRAY)));
			return;
		}
		if (tasks.size() - progress.done(id) > 1) {
			message.append(button("[Skip task]", "/skiptask",
				"Move this task to the end of your list. You still have to do it."))
				.append(Component.literal(" or ").withStyle(ChatFormatting.GRAY));
		}
		message.append(button("[Vote to replace]", "/voteskip",
			"Vote to swap this task for a new one, for everyone who hasn't done it yet."));
		player.sendSystemMessage(message);
	}

	/** How long the player must be on their current task before skipping it. */
	private int skipAfterTicks(UUID player) {
		if (!timeAttack) {
			return GauntletRules.SKIP_AFTER_TICKS;
		}
		int current = progress.current(player);
		TaskDifficulty difficulty = current < 0 ? TaskDifficulty.EASY : tasks.get(current).difficulty();
		return GauntletRules.timeAttackSkipTicks(difficulty, skipsInARow.getOrDefault(player, 0));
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
		long wait = skipAfterTicks(id) - progress.ticksOnCurrent(id, now);
		if (wait > 0) {
			return "You can skip this task in " + GauntletRules.clock(wait) + ". Give it a go first!";
		}
		if (timeAttack) {
			if (progress.remaining(id).size() < 2) {
				grow();
			}
			boolean hard = tasks.get(progress.current(id)).difficulty() == TaskDifficulty.HARD;
			long onTask = progress.ticksOnCurrent(id, now);
			if (!progress.drop(id, now)) {
				return "There's no other task to move on to.";
			}
			skipOffered.remove(id);
			int inARow = skipsInARow.getOrDefault(id, 0);
			int cost = GauntletRules.skipCost(inARow);
			skipsInARow.put(id, inARow + 1);
			skipsTaken.merge(id, 1, Integer::sum);
			longestOnTask.merge(id, onTask, Math::max);
			if (cost > 0) {
				progress.addPoints(id, -cost);
			}
			boolean streakLost = hard && hardStreak.remove(id) != null;
			String text = "Task skipped, no points for that one." + (cost > 0 ? " -" + cost + " point for skipping "
				+ (inARow + 1) + " in a row." : "") + (streakLost ? " Your Hard streak is over." : "");
			player.sendSystemMessage(Component.literal(text)
				.withStyle(cost > 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
			int next = GauntletRules.timeAttackSkipTicks(TaskDifficulty.EASY, inARow + 1)
				- GauntletRules.timeAttackSkipTicks(TaskDifficulty.EASY, 0);
			if (next > 0) {
				player.sendSystemMessage(Component.literal("Skipping again straight away waits " + next / 20
					+ " s longer" + (GauntletRules.skipCost(inARow + 1) > 0 ? " and costs 1 point" : "")
					+ ". Each task you finish takes one skip off the count.").withStyle(ChatFormatting.GRAY));
			}
			beginCurrent(player, now, false);
			updatePresentation(now);
			return "Task skipped.";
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
		if (timeAttack) {
			return "In Time Attack you can skip a task yourself after " + skipAfterTicks(id) / 20
				+ " seconds on it: use /skiptask.";
		}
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
		List<UUID> eligible = replaceVoters(current);
		SkipVote vote = replaceVotes.computeIfAbsent(current, ignored -> new SkipVote());
		int needed = SkipVote.required(eligible.size());
		return switch (vote.vote(id, eligible)) {
			case NOT_ELIGIBLE -> "Only players who haven't done this task can vote to replace it.";
			case ALREADY_VOTED -> "You already voted to replace this task (" + vote.count() + "/" + needed + ").";
			case ACCEPTED -> {
				host.broadcast(Component.literal(host.name(id) + " voted to replace task \"" + tasks.get(current).task()
					.description() + "\" (" + vote.count() + "/" + needed + ").").withStyle(ChatFormatting.YELLOW));
				yield MinuteRushGame.VOTE_RECORDED;
			}
			case PASSED -> {
				replace(current, now, "Vote passed");
				yield MinuteRushGame.VOTE_RECORDED;
			}
		};
	}

	/** Who may vote to replace a task: online players who haven't done it. */
	private List<UUID> replaceVoters(int task) {
		return host.activePlayers().stream().map(ServerPlayer::getUUID)
			.filter(player -> !progress.hasDone(player, task)).toList();
	}

	/**
	 * Passes votes that now have a majority because someone who hadn't voted did the task or left. Everyone who can
	 * still vote may have voted already, so nobody could push such a vote through by voting again.
	 */
	private void checkReplaceVotes(long now) {
		for (int task : List.copyOf(replaceVotes.keySet())) {
			if (replaceVotes.get(task).passes(replaceVoters(task))) {
				replace(task, now, "Vote passed");
			}
		}
	}

	/** Swaps task {@code index} for a new one; players who already did it keep the credit. */
	String replace(int index, long now, String reason) {
		Set<String> avoid = new HashSet<>();
		for (TaskFactory.Selection selection : tasks) {
			avoid.add(selection.id());
		}
		String old = tasks.get(index).task().description();
		// Same difficulty tier as the old task, so a Hard task isn't swapped for an Easy one; one tier lower if none fits.
		com.edwinc125.minuterush.task.DifficultyMix.Tier tier =
			com.edwinc125.minuterush.task.DifficultyMix.Tier.of(tasks.get(index).difficulty());
		TaskFactory.Selection replacement = null;
		for (com.edwinc125.minuterush.task.DifficultyMix.Tier tryTier : GauntletRules.replacementTiers(tier)) {
			try {
				replacement = picker.pickTier(index, avoid, tryTier);
				break;
			} catch (IllegalArgumentException none) {
				// Try the next tier down.
			}
		}
		if (replacement == null) {
			replacement = picker.pick(index, avoid);
		}
		tasks.set(index, replacement);
		replaceVotes.remove(index);
		boolean easier = com.edwinc125.minuterush.task.DifficultyMix.Tier.of(replacement.difficulty()).ordinal() < tier.ordinal();
		host.broadcast(Component.literal(reason + ": \"" + old + "\" is replaced with \""
			+ replacement.task().description() + "\" for everyone who hasn't done it"
			+ (easier ? " (no other task as hard fits this arena)." : ".")).withStyle(ChatFormatting.YELLOW));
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
		if (timeAttack) {
			awardTracker.begin(player);
			awardTracker.resetGround(player.getUUID());
		}
		progress.join(player.getUUID(), now);
		int current = progress.current(player.getUUID());
		if (anyOrder) {
			beginAll(player, false);
			player.sendSystemMessage(Component.literal("You have done " + progress.done(player.getUUID()) + "/"
				+ tasks.size() + " tasks. ").withStyle(ChatFormatting.GOLD).append(taskListButton()));
		} else if (current >= 0) {
			if (hasBegun(player.getUUID(), current)) {
				player.sendSystemMessage(taskLine(player.getUUID(), current));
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
			sidebar.show(player, sidebarTitle(), playerLines(player.getUUID(), standings, now));
		}
	}

	/** Spectators and other non-participants see the standings only. */
	void showSpectator(ServerPlayer player) {
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal("Standings:").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.addAll(standingsLines(false));
		sidebar.show(player, sidebarTitle(), lines);
	}

	private Component sidebarTitle() {
		return Component.literal(modeTitle()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	private List<Component> playerLines(UUID player, List<Component> standings, long now) {
		if (anyOrder) {
			return checklistLines(player);
		}
		List<Component> lines = new ArrayList<>();
		int current = progress.current(player);
		if (timeAttack) {
			lines.add(Component.literal("Points: ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
				.append(Component.literal(String.valueOf(progress.points(player))).withStyle(ChatFormatting.WHITE)));
			long left = Math.max(0, ticksLeft(now));
			lines.add(Component.literal("Time left: ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(GauntletRules.clock(left)).withStyle(clockColor(left))));
			int streak = hardStreak.getOrDefault(player, 0);
			if (streak > 0) {
				lines.add(Component.literal("Hard streak: ").withStyle(ChatFormatting.LIGHT_PURPLE)
					.append(Component.literal(String.valueOf(streak)).withStyle(ChatFormatting.WHITE)));
			}
			lines.add(Component.literal("  "));
		}
		if (current < 0) {
			lines.add(Component.literal("Finished!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			lines.add(Component.literal("Time: " + GauntletRules.clock(progress.lastCompletionTick(player) - startTick))
				.withStyle(ChatFormatting.WHITE));
		} else {
			TaskFactory.Selection selection = tasks.get(current);
			lines.add(Component.literal(taskLabel(player) + (timeAttack ? " (+" + points(current) + "):" : ":"))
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
			MutableComponent line = Component.literal(done ? "✔ " : "✘ ")
				.withStyle(done ? ChatFormatting.GREEN : ChatFormatting.RED)
				.append(Component.literal(labels.get(i)).withStyle(done ? ChatFormatting.DARK_GRAY
					: MinuteRushGame.taskColor(tasks.get(i).difficulty())));
			com.edwinc125.minuterush.task.TaskProgress counted = done ? null : progressOn(player, i);
			if (counted != null && counted.done() > 0) {
				line.append(Component.literal(" " + counted.count()).withStyle(ChatFormatting.GREEN));
			}
			lines.add(line);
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
				.append(Component.literal(scoreText(player))
					.withStyle(progress.finished(player) && !timeAttack ? ChatFormatting.GREEN : ChatFormatting.AQUA));
			if (withTimes && timeAttack) {
				int done = progress.done(player);
				line.append(Component.literal(" (" + done + (done == 1 ? " task)" : " tasks)")).withStyle(ChatFormatting.GRAY));
			} else if (withTimes && progress.done(player) > 0) {
				line.append(Component.literal(" (" + GauntletRules.clock(progress.lastCompletionTick(player) - startTick)
					+ ")").withStyle(ChatFormatting.GRAY));
			}
			lines.add(line);
		}
		return lines;
	}

	/** "4/10" in a Gauntlet, "12 pts" in Time Attack. */
	String scoreText(UUID player) {
		return timeAttack ? progress.points(player) + " pts" : progress.done(player) + "/" + tasks.size();
	}

	private static ChatFormatting clockColor(long left) {
		return left <= 60 * 20 ? ChatFormatting.RED : left <= 5 * 60 * 20 ? ChatFormatting.YELLOW : ChatFormatting.WHITE;
	}

	private void updateBossbar(ServerPlayer player, long now) {
		ServerBossEvent bar = bossbars.computeIfAbsent(player.getUUID(), id -> new ServerBossEvent(UUID.randomUUID(),
			Component.empty(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS));
		bar.addPlayer(player);
		bar.setVisible(true);
		long left = Math.max(0, ticksLeft(now));
		Component separator = Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY);
		Component clock = Component.literal(GauntletRules.clock(left)).withStyle(clockColor(left), ChatFormatting.BOLD);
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
			MutableComponent name = Component.literal(taskLabel(player.getUUID()) + ": ")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(Component.literal(selection.task().description())
					.withStyle(MinuteRushGame.taskColor(selection.difficulty()), ChatFormatting.BOLD));
			if (timeAttack) {
				name.append(Component.literal(" +" + points(current)).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
			}
			bar.setName(name.append(separator).append(clock));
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

	/** Progress on the one task the player is on; in any order the sidebar shows it beside each task instead. */
	private com.edwinc125.minuterush.task.TaskProgress currentProgress(UUID id) {
		int current = progress.current(id);
		return anyOrder || current < 0 || !hasBegun(id, current) ? null : progressOn(id, current);
	}

	private com.edwinc125.minuterush.task.TaskProgress progressOn(UUID id, int task) {
		for (ServerPlayer player : host.activePlayers()) {
			if (player.getUUID().equals(id)) {
				return tasks.get(task).task().progress(player);
			}
		}
		return null;
	}

	/** The action bar for players who can't see the sidebar: the leader, your tasks done and your place. */
	Component actionBar(UUID player) {
		Component separator = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
		List<UUID> leaders = progress.leaders();
		String leader = leaders.isEmpty() ? "-" : leaders.size() > Standings.MAX_LEADER_NAMES
			? leaders.size() + " players" : WinnerNames.join(leaders.stream().map(host::name).toList());
		String top = leaders.isEmpty() ? (timeAttack ? "0 pts" : "0/" + tasks.size()) : scoreText(leaders.get(0));
		int place = progress.place(player);
		int players = progress.players().size();
		ChatFormatting placeColor = place == 1 ? ChatFormatting.GOLD
			: players > 1 && place == players ? ChatFormatting.RED : ChatFormatting.WHITE;
		return MinuteRushGame.progressPrefix(currentProgress(player))
			.append(Component.literal("Leader: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(leader).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(top).withStyle(ChatFormatting.YELLOW))
			.append(separator)
			.append(Component.literal("You: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(scoreText(player))
				.withStyle(place == 1 ? ChatFormatting.GREEN : ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(Standings.ordinal(place) + "/" + players).withStyle(placeColor));
	}

	// ------------------------------------------------------------------ bonus awards

	private void trackAwards(long left) {
		for (ServerPlayer player : host.activePlayers()) {
			awardTracker.tick(player);
		}
		if (placesAtRiseMark == null && left <= 5 * 60 * 20 && limitTicks > 5 * 60 * 20) {
			placesAtRiseMark = new HashMap<>();
			for (UUID player : progress.players()) {
				placesAtRiseMark.put(player, progress.place(player));
			}
		}
		if (pointsAtLateMark == null && left <= 3 * 60 * 20) {
			pointsAtLateMark = new HashMap<>();
			for (UUID player : progress.players()) {
				pointsAtLateMark.put(player, progress.points(player));
			}
		}
	}

	private void recordFinished(UUID player, int task, long ticks) {
		TaskFactory.Selection selection = tasks.get(task);
		longestOnTask.merge(player, ticks, Math::max);
		if (selection.difficulty() != TaskDifficulty.SIMPLE) {
			fastestTask.merge(player, Math.max(1, ticks), Math::min);
		}
		if (selection.difficulty() == TaskDifficulty.HARD) {
			hardDone.merge(player, 1, Integer::sum);
		}
		if (selection.task() instanceof ChatTask) {
			chatAnswers.merge(player, 1, Integer::sum);
		}
		kindsDone.computeIfAbsent(player, ignored -> new HashSet<>()).add(selection.actionType());
	}

	/** Every award's value for every online player, at the end of the match. */
	private Map<BonusAwards.Award, Map<UUID, Long>> awardValues(long now) {
		Map<BonusAwards.Award, Map<UUID, Long>> values = new java.util.EnumMap<>(BonusAwards.Award.class);
		for (ServerPlayer player : host.activePlayers()) {
			UUID id = player.getUUID();
			Map<BonusAwards.Award, Long> stats = awardTracker.values(player);
			for (BonusAwards.Award award : AwardTracker.statAwards()) {
				values.computeIfAbsent(award, ignored -> new HashMap<>()).put(id, stats.getOrDefault(award, 0L));
			}
			long onCurrent = progress.current(id) < 0 ? 0 : progress.ticksOnCurrent(id, now);
			put(values, BonusAwards.Award.STUBBORN, id, Math.max(onCurrent, longestOnTask.getOrDefault(id, 0L)));
			if (fastestTask.containsKey(id)) {
				put(values, BonusAwards.Award.LIGHTNING, id, fastestTask.get(id));
			}
			put(values, BonusAwards.Award.HARD_WORKER, id, hardDone.getOrDefault(id, 0));
			put(values, BonusAwards.Award.NEVER_GIVE_UP, id, skipsTaken.getOrDefault(id, 0));
			put(values, BonusAwards.Award.BRAINIAC, id, chatAnswers.getOrDefault(id, 0));
			put(values, BonusAwards.Award.ALL_ROUNDER, id, kindsDone.getOrDefault(id, Set.of()).size());
			if (pointsAtLateMark != null) {
				put(values, BonusAwards.Award.LATE_BLOOMER, id,
					progress.points(id) - pointsAtLateMark.getOrDefault(id, 0));
			}
			if (placesAtRiseMark != null && progress.players().size() > 1) {
				put(values, BonusAwards.Award.RISING_STAR, id,
					placesAtRiseMark.getOrDefault(id, progress.players().size()) - progress.place(id));
			}
		}
		return values;
	}

	private static void put(Map<BonusAwards.Award, Map<UUID, Long>> values, BonusAwards.Award award, UUID player,
			long value) {
		values.computeIfAbsent(award, ignored -> new HashMap<>()).put(player, value);
	}

	/** Picks the Bonus Awards for the end of a Time Attack; null when nobody won any. */
	Reveal bonusReveal(Random random, long now) {
		Map<UUID, Integer> tasksDone = new HashMap<>();
		for (UUID player : progress.players()) {
			tasksDone.put(player, progress.done(player));
		}
		List<BonusAwards.Result> awards = BonusAwards.pick(awardValues(now), tasksDone, config.timeAttackMinutes(),
			random);
		return awards.isEmpty() ? null : new Reveal(awards);
	}

	/**
	 * The Bonus Awards reveal, Mario Party style. For each award: "The first award is...", the award's name with what
	 * it's for, "And it goes to..." with a drumroll, then the winner with their number; the points are added then.
	 */
	final class Reveal {
		static final int INTRO_TICKS = 60;
		static final int OPENING_TICKS = 40;
		static final int NAME_TICKS = 60;
		static final int DRUMROLL_TICKS = 50;
		static final int WINNER_TICKS = 60;
		static final int AWARD_TICKS = OPENING_TICKS + NAME_TICKS + DRUMROLL_TICKS + WINNER_TICKS;

		private final List<BonusAwards.Result> awards;
		private int tick;

		private Reveal(List<BonusAwards.Result> awards) {
			this.awards = awards;
		}

		int lengthTicks() {
			return INTRO_TICKS + awards.size() * AWARD_TICKS;
		}

		boolean done() {
			return tick >= lengthTicks();
		}

		/** Advances the reveal by a tick. */
		void tick() {
			if (tick == 0) {
				titleAll(Component.literal("Time's up!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					Component.literal("And now... the Bonus Awards!").withStyle(ChatFormatting.LIGHT_PURPLE),
					INTRO_TICKS);
				// A bell for "time's up", so it doesn't sound like the win fanfare that ends the reveal.
				soundAll(SoundEvents.BELL_BLOCK, 1.0f, 1.0f);
				host.broadcast(Component.literal("Time's up! And now... the Bonus Awards!")
					.withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
				showStandings("Before the awards:", false);
			}
			int at = tick - INTRO_TICKS;
			if (at >= 0 && at < awards.size() * AWARD_TICKS) {
				int index = at / AWARD_TICKS;
				step(index, awards.get(index), at % AWARD_TICKS);
			}
			tick++;
		}

		private void step(int index, BonusAwards.Result result, int at) {
			BonusAwards.Award award = result.award();
			if (at == 0) {
				titleAll(Component.literal(BonusAwards.opening(index, awards.size())).withStyle(ChatFormatting.GOLD,
					ChatFormatting.BOLD), Component.empty(), OPENING_TICKS);
				soundAll(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 1.0f);
			} else if (at == OPENING_TICKS) {
				titleAll(Component.literal(award.title + "!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
					Component.literal(award.description).withStyle(ChatFormatting.WHITE), NAME_TICKS);
				soundAll(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0f, 1.2f);
			} else if (at == OPENING_TICKS + NAME_TICKS) {
				titleAll(Component.literal("And it goes to...").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					Component.empty(), DRUMROLL_TICKS + 5);
			} else if (at > OPENING_TICKS + NAME_TICKS && at < OPENING_TICKS + NAME_TICKS + DRUMROLL_TICKS
					&& at % 2 == 0) {
				// Drumroll: fast snare ticks, getting a little louder.
				float loud = (at - OPENING_TICKS - NAME_TICKS) / (float) DRUMROLL_TICKS;
				soundAll(SoundEvents.NOTE_BLOCK_SNARE.value(), 0.5f + 0.5f * loud, 1.0f);
			} else if (at == OPENING_TICKS + NAME_TICKS + DRUMROLL_TICKS) {
				announceWinner(result);
			}
		}

		private void announceWinner(BonusAwards.Result result) {
			List<String> names = result.winners().stream().map(host::name).toList();
			for (UUID winner : result.winners()) {
				progress.addPoints(winner, result.points());
			}
			String points = "+" + result.points() + (result.points() == 1 ? " point" : " points");
			titleAll(Component.literal(WinnerNames.join(names) + "!").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
				Component.literal(result.award().valueText(result.value()) + " (" + points + ")")
					.withStyle(ChatFormatting.WHITE), WINNER_TICKS);
			soundAll(SoundEvents.PLAYER_LEVELUP, 1.0f, 1.6f);
			host.broadcast(Component.literal("Bonus Award: ").withStyle(ChatFormatting.LIGHT_PURPLE)
				.append(Component.literal(result.award().title).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
				.append(Component.literal(" (" + result.award().description.toLowerCase(java.util.Locale.ROOT) + ") goes to ")
					.withStyle(ChatFormatting.GRAY))
				.append(Component.literal(WinnerNames.join(names)).withStyle(ChatFormatting.GOLD))
				.append(Component.literal(" " + result.award().valueText(result.value()) + ": " + points + "!")
					.withStyle(ChatFormatting.GRAY)));
			showStandings("Standings:", false);
		}

		private void titleAll(Component title, Component subtitle, int stay) {
			for (ServerPlayer player : host.activePlayers()) {
				host.title(player, title, subtitle, stay);
			}
		}

		private void soundAll(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
			for (ServerPlayer player : host.activePlayers()) {
				host.sound(player, sound, volume, pitch);
			}
		}
	}

	/** Everyone sharing first place now (after any Bonus Awards). */
	List<UUID> leaders() {
		return progress.leaders();
	}

	/** Shows the standings on everyone's sidebar under {@code heading}, with the personal bossbars gone. */
	void showStandings(String heading, boolean withTimes) {
		for (ServerBossEvent bar : bossbars.values()) {
			bar.removeAllPlayers();
			bar.setVisible(false);
		}
		List<Component> lines = new ArrayList<>();
		lines.add(Component.literal(heading).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		lines.addAll(standingsLines(withTimes));
		for (ServerPlayer player : host.activePlayers()) {
			sidebar.show(player, sidebarTitle(), lines);
		}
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
		// Time Attack shows the tasks reached so far, not what's coming.
		int shown = timeAttack ? Math.min(tasks.size(), progress.passed(player) + 1) : tasks.size();
		String heading = timeAttack ? "Time Attack: " + pointsText(progress.points(player))
			: "Gauntlet tasks " + progress.done(player) + "/" + tasks.size();
		for (int i = 0; i < shown; i++) {
			if (page == null || onPage == 4) {
				page = Component.empty().append(Component.literal(heading + "\n\n").withStyle(ChatFormatting.BOLD));
				pages.add(page);
				onPage = 0;
			}
			boolean done = progress.hasDone(player, i);
			TaskFactory.Selection selection = tasks.get(i);
			boolean dropped = progress.hasDropped(player, i);
			String mark = done ? "✔ " : !anyOrder && i == current ? "▶ " : "✘ ";
			ChatFormatting markColor = done ? ChatFormatting.DARK_GREEN : !anyOrder && i == current
				? ChatFormatting.GOLD : ChatFormatting.DARK_RED;
			page.append(Component.literal(mark).withStyle(markColor))
				.append(Component.literal((i + 1) + ". " + selection.task().description())
					.withStyle(style -> style.withColor(done ? ChatFormatting.DARK_GRAY : ChatFormatting.BLACK)
						.withHoverEvent(new HoverEvent.ShowText(Component.literal(capitalize(selection.difficulty().name()))
							.withStyle(MinuteRushGame.taskColor(selection.difficulty()))))));
			if (timeAttack) {
				page.append(Component.literal(done ? " +" + points(i) : dropped ? " skipped" : " (+" + points(i) + ")")
					.withStyle(done ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_GRAY));
				if (i == current) {
					page.append(Component.literal(" [skip]").withStyle(style -> style
						.withColor(ChatFormatting.DARK_BLUE)
						.withClickEvent(new ClickEvent.RunCommand("/skiptask"))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal(
							"Move on to the next task, for no points")))));
				}
			} else if (!done && (anyOrder || i == current)) {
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
		return GauntletRules.clock(finishTicks(player));
	}

	long finishTicks(UUID player) {
		return progress.lastCompletionTick(player) - startTick;
	}

	int place(UUID player) {
		return progress.place(player);
	}

	int done(UUID player) {
		return progress.done(player);
	}

	int points(UUID player) {
		return progress.points(player);
	}
}
