package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.ConfigFile;
import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.MinuteRushTask;
import com.edwinc125.minuterush.task.TaskFactory;
import com.edwinc125.minuterush.task.TaskDifficulty;
import com.edwinc125.minuterush.task.TaskHistory;
import com.edwinc125.minuterush.task.ChatTask;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.Set;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.core.registries.BuiltInRegistries;

public final class MinuteRushGame {
	private final MinecraftServer server;
	private MinuteRushConfig config;
	private final ConfigFile configFile;
	private final Map<UUID, Integer> scores = new HashMap<>();
	private final java.util.Set<UUID> participants = new java.util.HashSet<>();
	private final java.util.Set<UUID> lobbyReady = new java.util.HashSet<>();
	private final java.util.Set<UUID> lobbySpectators = new java.util.HashSet<>();
	private final TaskHistory taskHistory = new TaskHistory();
	private TriviaHistory triviaHistory;
	private final Set<UUID> taskStarted = new java.util.HashSet<>();
	/** Decides how likely each task difficulty is as the match goes on. */
	private final com.edwinc125.minuterush.task.DifficultyProgress difficultyProgress =
		new com.edwinc125.minuterush.task.DifficultyProgress();
	/** Ticks since the first round of the match started; drives progressive difficulty. */
	private long matchTicks;
	private final Random random = new Random();
	private final SkipVote skipVote = new SkipVote();
	private final ResetVote resetVote = new ResetVote();
	private final EmptyMatchPause emptyMatchPause = new EmptyMatchPause();
	private boolean checkResetVoteAfterDisconnect;
	/** Players whose glowing tag was turned on by a player task, so only those are turned off again. */
	private final Set<UUID> glowTagged = new java.util.HashSet<>();
	private final WinStreak winStreak = new WinStreak();
	/** The streak holder whose glowing tag this game set (PvP on only), or null. Not in {@link #glowTagged}. */
	private UUID streakGlowing;
	/** Names of this match's participants, for messages and standings about players who may be offline. */
	private final Map<UUID, String> playerNames = new HashMap<>();
	/** This round's win is worth double points. Never for Simple tasks. */
	private boolean doubleRound;
	/**
	 * The next round's task, chosen when the break before it starts so a double point round can be announced
	 * ahead of time. Null when none is chosen yet.
	 */
	private TaskFactory.Selection nextSelection;
	private boolean nextDouble;
	/** Ticks into the double point bell cue, or -1 when it isn't playing. */
	private int doubleCueTicks = -1;
	/** Five quick village bell rings, rising, for a double point round. */
	private static final float[] DOUBLE_CUE_PITCHES = {0.7f, 0.8f, 0.9f, 1.0f, 1.2f};
	private static final int DOUBLE_CUE_SPACING_TICKS = 4;
	/** Double point text swaps between gold and yellow this often, in ticks. */
	private static final int DOUBLE_FLASH_TICKS = 4;
	/** How often the standings in the action bar are resent; they fade after about 3 seconds. */
	private static final int ACTION_BAR_INTERVAL_TICKS = 10;
	/** The players getting comeback help (Speed, Haste and double points) this round. */
	private Set<UUID> comebackPlayers = Set.of();
	/** Comeback effects last at most this long past the round time, in case they are not removed at round end. */
	private static final int COMEBACK_EFFECT_EXTRA_TICKS = 20;
	public static final String VOTE_RECORDED = "Vote recorded.";
	private final ArenaManager arena;
	private MatchState state = MatchState.IDLE;
	private MinuteRushTask task;
	private ServerPlayer testPlayer;
	private String testCategory;
	private List<TaskFactory.Selection> testSelections = List.of();
	private int testIndex;
	private MinuteRushTask testTask;
	private int ticksRemaining;
	/** Ticks since the current task was announced; gates the vote-skip cooldown. */
	private int ticksSinceTaskAnnounced;
	private int countdownTicks;
	/** Tells real-paced ticks from the burst the server runs to catch up after a lag spike; see {@link TickPacer}. */
	private final TickPacer tickPacer = new TickPacer();
	/**
	 * True from the arena being ready until everyone has loaded in and the server has recovered from the arrival;
	 * the start countdown holds until then. See {@link #arrivalSettled()}.
	 */
	private boolean awaitingArrival;
	/** Ticks spent waiting for players to load into the arena, so a stuck client can't hold the match forever. */
	private int arrivalWaitTicks;
	/** Ticks in a row that everyone has been in the arena with the terrain around them sent. */
	private int arrivedTicks;
	/** The server must run this many steady ticks in a row after everyone arrives before the countdown starts. */
	private static final int ARRIVAL_STEADY_TICKS = 20;
	/** The start countdown begins after this long even if someone still hasn't loaded in. */
	private static final int MAX_ARRIVAL_WAIT_TICKS = 60 * 20;
	private int intermissionTicks;
	/** Seconds players stay in the arena after the match is won, before being sent back to the lobby. */
	private static final int MATCH_END_DELAY_SECONDS = 5;
	/** Everyone can use the Ready item; /minute-rush start is for operators only. */
	private static final String PLAY_AGAIN = "Back in the lobby, right click READY TO PLAY to play again.";
	private int matchOverTicks;
	/** Each player's own sidebar during a Minute Rush match; Gauntlet and Time Attack runs have their own. */
	private final PersonalSidebar matchSidebar = new PersonalSidebar();
	private final WinnerFireworks fireworks = new WinnerFireworks();
	/** New records and personal bests from the run that just ended, told to players with the result. */
	private final List<Runnable> recordNews = new java.util.ArrayList<>();
	/** How long the current match end lasts, for the return countdown: longer after a Gauntlet, with more to read. */
	private int matchEndSeconds = MATCH_END_DELAY_SECONDS;
	/** The Gauntlet being played, from its first task until the match returns to the lobby; null otherwise. */
	private GauntletRun run;
	/** The Bonus Awards reveal at the end of a Time Attack, while it runs; null otherwise. */
	private GauntletRun.Reveal reveal;
	private final GauntletRun.Host runHost = new GauntletRun.Host() {
		@Override
		public java.util.Collection<ServerPlayer> activePlayers() {
			return MinuteRushGame.this.activePlayers();
		}

		@Override
		public String name(UUID player) {
			return playerNames.getOrDefault(player, "?");
		}

		@Override
		public void title(ServerPlayer player, Component title, Component subtitle) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(
				TitleTimings.FADE_IN_TICKS, TitleTimings.STAY_TICKS, TitleTimings.FADE_OUT_TICKS));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
			player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		}

		@Override
		public void title(ServerPlayer player, Component title, Component subtitle, int stayTicks) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(5, stayTicks, 5));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
			player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		}

		@Override
		public void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
			player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
				SoundSource.MASTER, player.getX(), player.getY(), player.getZ(), volume, pitch, random.nextLong()));
		}

		@Override
		public void broadcast(Component message) {
			server.getPlayerList().broadcastSystemMessage(message, false);
		}

		@Override
		public void setGameDifficulty(net.minecraft.world.Difficulty difficulty) {
			arena.setGameDifficulty(difficulty);
		}
	};
	private int lobbyCountdownTicks;
	private int lastIntermissionSecond = -1;
	private String currentTaskId;
	/** The task whose deaths the keep-inventory window protects (see {@link #protectDeathsFor}). */
	private String protectedTaskId;
	private TaskDifficulty currentTaskDifficulty;
	private String intermissionMessage;
	/** The progressive phase players were last told about; null until the match's first task is chosen. */
	private com.edwinc125.minuterush.task.MatchDifficulty announcedPhase;
	/** A progressive phase change to show in the break before the next round, or null. */
	private com.edwinc125.minuterush.task.MatchDifficulty pendingPhaseTitle;
	/** The settings shown one by one in the title while the arena is prepared, and how far through them we are. */
	private List<MatchAnnouncements.Setting> settingTitles = List.of();
	private int settingTitleTicks;
	private boolean cleanupPending;
	private final ServerBossEvent bossbar = new ServerBossEvent(
		UUID.fromString("a0e1e2d3-c4b5-4678-9012-3456789abcde"),
		Component.literal("Minute Rush").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
		BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

	public MinuteRushGame(MinecraftServer server) {
		this.server = server;
		this.configFile = new ConfigFile(configFolder().resolve("settings.properties"));
		this.config = configFile.load();
		this.arena = new ArenaManager(server);
		arena.enterLobbyDifficulty();
	}

	public MinecraftServer server() {
		return server;
	}

	public MatchState state() {
		return state;
	}

	public boolean isParticipant(ServerPlayer player) {
		return participants.contains(player.getUUID());
	}

	public int score(UUID playerId) {
		return scores.getOrDefault(playerId, 0);
	}

	public int taskScore() {
		return task == null ? 0 : 1;
	}

	public int timeScore() {
		return Math.max(0, (ticksRemaining + 19) / 20);
	}

	public void setTargetScore(int targetScore) {
		changeConfig(config.withTargetScore(targetScore));
	}

	public void setRoundDurationSeconds(int roundDurationSeconds) {
		changeConfig(config.withRoundDurationSeconds(roundDurationSeconds));
	}

	public void setDifficulty(com.edwinc125.minuterush.task.MatchDifficulty difficulty) {
		changeConfig(config.withDifficulty(difficulty));
	}

	public void setPvp(boolean pvp) {
		changeConfig(config.withPvp(pvp));
	}

	public void setComeback(boolean comeback) {
		changeConfig(config.withComeback(comeback));
	}

	public void setDoublePoints(boolean doublePoints) {
		changeConfig(config.withDoublePoints(doublePoints));
	}

	public void setMode(com.edwinc125.minuterush.config.GameMode mode) {
		changeConfig(config.withMode(mode));
	}

	public void setGauntletTasks(int tasks) {
		changeConfig(config.withGauntletTasks(tasks));
	}

	public void setBonusAwards(boolean on) {
		changeConfig(config.withBonusAwards(on));
	}

	public void setTimeAttackMinutes(int minutes) {
		changeConfig(config.withTimeAttackMinutes(minutes));
	}

	public void setGauntletMinutes(int minutes) {
		changeConfig(config.withGauntletMinutes(minutes));
	}

	public void setGauntletAnyOrder(boolean anyOrder) {
		changeConfig(config.withGauntletAnyOrder(anyOrder));
	}

	private void changeConfig(MinuteRushConfig changed) {
		config = changed;
		configFile.save(changed);
	}

	/** Right click on the task list item opens the task list book. */
	public boolean handleTaskListUse(ServerPlayer player, net.minecraft.world.InteractionHand hand) {
		if (!TaskListItem.is(player.getItemInHand(hand))) {
			return false;
		}
		List<Component> pages = taskListPages(player);
		if (pages != null) {
			com.edwinc125.minuterush.command.ConfigBook.openPages(player, taskListTitle(), pages);
		}
		return true;
	}

	private void removeTaskListItems() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			TaskListItem.remove(player);
		}
		TaskListItem.discardDropped(server);
	}

	/** The task list book's pages for this player, or null when no Gauntlet is running. */
	public List<Component> taskListPages(ServerPlayer player) {
		if (run == null || !isParticipant(player)) {
			return null;
		}
		return run.bookPages(player.getUUID());
	}

	/** The task list book's title for the mode being played. */
	public String taskListTitle() {
		return run != null && run.timeAttack() ? "Time Attack tasks" : "Gauntlet tasks";
	}

	/** Gauntlet or Time Attack: players work through a list at their own pace, run by {@link GauntletRun}. */
	private boolean isGauntlet() {
		return config.isRunMode();
	}

	public MinuteRushConfig config() {
		return config;
	}

	/**
	 * Whether one match player may hurt another. With PvP off, players can only hurt each other while a task that
	 * targets a player (hit, kill, hook, ...) is active. Outside a match, and for anyone not in it, vanilla rules apply.
	 */
	public boolean allowsPlayerDamage(ServerPlayer target, ServerPlayer attacker) {
		if (config.pvp() || attacker == target || !isMatchInProgress()
				|| !participants.contains(target.getUUID()) || !participants.contains(attacker.getUUID())) {
			return true;
		}
		return state == MatchState.ROUND_ACTIVE && TaskFactory.isPlayerTask(currentTaskId);
	}

	public void playerJoined(ServerPlayer player) {
		// Before anything else, so a new match's spectator setup sees their lobby game mode, not the old arena's.
		arena.returnToLobbyIfPending(player);
		scores.putIfAbsent(player.getUUID(), 0);
		if (!com.edwinc125.minuterush.task.TaskFactory.isPlayerTask(currentTaskId) || state != MatchState.ROUND_ACTIVE) {
			// They logged out while glowing from a player task that has since ended.
			clearPlayerInteractionGlow();
		}
		if (state != MatchState.IDLE && state != MatchState.MATCH_OVER) {
			if (participants.contains(player.getUUID())) {
				resumeAfterEmptyMatch();
				rejoinMatch(player);
				return;
			}
			arena.addSpectator(player);
			ScoreboardDisplay.refresh(server, this);
			player.sendSystemMessage(Component.literal("A match is in progress; you are now a spectator."));
			if (state != MatchState.PREPARING_ARENA) {
				player.sendSystemMessage(SpectatorMenu.hint());
			}
			return;
		}
		lobbyReady.remove(player.getUUID());
		LobbyItems.apply(player, false, lobbySpectators.contains(player.getUUID()));
		ScoreboardDisplay.refresh(server, this);
		player.sendSystemMessage(Component.literal("Minute Rush: right click the green READY TO PLAY item when you're ready."));
	}

	public boolean isMatchInProgress() {
		return state == MatchState.ROUND_ACTIVE || state == MatchState.COUNTDOWN
			|| state == MatchState.PREPARING_ARENA || state == MatchState.PRE_GAME_COUNTDOWN
			|| state == MatchState.INTERMISSION || state == MatchState.RUN_ACTIVE;
	}

	/** A player who was in the match when it started reconnected: put them back in, not into spectator. */
	private void rejoinMatch(ServerPlayer player) {
		arena.rejoinParticipant(player);
		playerNames.put(player.getUUID(), player.getGameProfile().name());
		if (state == MatchState.ROUND_ACTIVE && task != null) {
			if (comebackPlayers.contains(player.getUUID())) {
				applyComebackEffects(player, ticksRemaining);
			}
			if (taskStarted.add(player.getUUID())) {
				task.begin(player);
			} else {
				player.sendSystemMessage(Component.literal(task.description()).withStyle(ChatFormatting.YELLOW));
			}
		}
		player.sendSystemMessage(Component.literal("Welcome back! You have rejoined the match."));
		if (state == MatchState.RUN_ACTIVE && run != null) {
			run.rejoin(player, matchTicks);
		}
		ScoreboardDisplay.refresh(server, this);
	}

	public void playerLeft(ServerPlayer player) {
		matchSidebar.forget(player.getUUID());
		if (isCategoryTest(player)) {
			clearCategoryTest();
		}
		if (run != null) {
			run.left(player);
		}
		List<UUID> remaining = eligibleVoters().stream().filter(id -> !id.equals(player.getUUID())).toList();
		resetVote.remove(player.getUUID());
		checkResetVoteAfterDisconnect = resetVote.count() > 0;
		if (isMatchInProgress() && participants.contains(player.getUUID()) && remaining.isEmpty()) {
			pauseForEmptyMatch();
		}
		skipVote.remove(player.getUUID());
		if (state == MatchState.ROUND_ACTIVE) {
			if (skipVote.passes(remaining)) skipCurrentRound("Vote passed: task skipped.");
		}

		if (state == MatchState.IDLE) {
			lobbyReady.remove(player.getUUID());
			lobbySpectators.remove(player.getUUID());
			recalculateLobbyCountdown(false);
			ScoreboardDisplay.refresh(server, this);
		}
	}

	private void pauseForEmptyMatch() {
		if (emptyMatchPause.pause(server.tickRateManager().isFrozen())) {
			server.tickRateManager().setFrozen(true);
		}
	}

	private void resumeAfterEmptyMatch() {
		if (emptyMatchPause.resume()) {
			server.tickRateManager().setFrozen(false);
		}
	}

	private void playSound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		Holder<net.minecraft.sounds.SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
		player.connection.send(new ClientboundSoundPacket(
			holder, SoundSource.PLAYERS, player.getX(), player.getY(), player.getZ(),
			volume, pitch, random.nextLong()));
	}

	public void tick() {
		tickPacer.tick(System.nanoTime());
		if (cleanupPending) {
			if (arena.tickCleanup()) {
				cleanupPending = false;
				bossbar.removeAllPlayers();
				bossbar.setVisible(false);
				ScoreboardDisplay.clear(server);
				lobbyReady.clear();
				lobbySpectators.clear();
				refreshLobbyPlayers();
			}
			return;
		}
		if (checkResetVoteAfterDisconnect) {
			checkResetVoteAfterDisconnect = false;
			if (resetVote.passes(eligibleVoters())) {
				reset("Vote passed: match reset.");
				return;
			}
		}
		if (emptyMatchPause.isPaused()) return;
		tickCategoryTest();
		arena.tickModifiers();
		tickDoubleCue();
		if (isMatchInProgress()) {
			refreshStreakGlow();
		}
		if (state != MatchState.IDLE && state != MatchState.PREPARING_ARENA
				&& server.getTickCount() % ACTION_BAR_INTERVAL_TICKS == 0) {
			sendStandings();
		}
		if (state == MatchState.MATCH_OVER) {
			tickMatchOver();
			return;
		}
		if (state == MatchState.IDLE) {
			tickLobby();
			return;
		}
		if (state == MatchState.PREPARING_ARENA) {
			arena.tickPreparation();
			if (arena.preparationFailure() != null) {
				reset(arena.preparationFailure());
				return;
			}
			updatePreparationPresentation();
			tickSettingTitles();
			if (arena.ready()) {
				arena.placeParticipants(config);
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (arena.isSpectator(player)) {
						player.sendSystemMessage(SpectatorMenu.hint());
					}
				}
				state = MatchState.PRE_GAME_COUNTDOWN;
				countdownTicks = config.preGameCountdownSeconds() * 20;
				awaitingArrival = true;
				arrivalWaitTicks = 0;
				arrivedTicks = 0;
				if (!isGauntlet()) {
					prepareNextRound();
				}
				updateArrivalPresentation();
			}
			return;
		}
		if (state == MatchState.PRE_GAME_COUNTDOWN && awaitingArrival) {
			arena.holdFrozen();
			if (arrivalSettled()) {
				awaitingArrival = false;
				if (config.difficulty() == com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE
						&& announcedPhase != null) {
					title(MatchAnnouncements.modeTitle(announcedPhase),
						Component.literal("Arena ready. Get ready!").withStyle(ChatFormatting.WHITE));
					server.getPlayerList().broadcastSystemMessage(MatchAnnouncements.modeChat(announcedPhase, true),
						false);
				} else {
					title("Arena ready", "Get ready!");
				}
				playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 0.8f);
				updatePresentation();
			} else {
				updateArrivalPresentation();
			}
			return;
		}
		if (state == MatchState.ROUND_ACTIVE || state == MatchState.INTERMISSION || state == MatchState.COUNTDOWN
				|| state == MatchState.RUN_ACTIVE) {
			matchTicks++;
		}
		if (state == MatchState.RUN_ACTIVE) {
			tickRun();
			return;
		}
		if (state == MatchState.PRE_GAME_COUNTDOWN || state == MatchState.COUNTDOWN) {
			arena.holdFrozen();
			// Ticks the server runs back to back to catch up after a lag spike don't count down, so the countdown
			// never races by while players are still frozen on the spike.
			if (!tickPacer.onPace()) {
				return;
			}
			playCountdownCue(countdownTicks);
			if (--countdownTicks <= 0) {
				arena.release();
				playSound(SoundEvents.BELL_BLOCK, 1.0f, 1.0f);
				if (isGauntlet()) {
					state = MatchState.RUN_ACTIVE;
					startRun();
				} else {
					state = MatchState.ROUND_ACTIVE;
					startRound();
				}
			} else {
				updatePresentation();
			}
			return;
		}
		if (state == MatchState.INTERMISSION) {
			if (--intermissionTicks <= 0) {
				state = MatchState.ROUND_ACTIVE;
				startRound();
			} else {
				updateIntermissionPresentation();
			}
			return;
		}
		if (state != MatchState.ROUND_ACTIVE) {
			return;
		}
		if (isDeathTask()) {
			protectDeathsFor(currentTaskId);
		}
		ticksSinceTaskAnnounced++;
		if (--ticksRemaining <= 0) {
			server.getPlayerList().broadcastSystemMessage(Component.literal("Time's up! The round is skipped."), false);
			beginIntermission("No one completed the task! Skipping...");
			playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.9f, 0.7f);
			return;
		}
		arena.expandBorder(config);
		updatePlayerInteractionGlow();
		updatePresentation();
		// Check everyone before awarding, so all players who finish on the same tick get a point.
		List<ServerPlayer> winners = new java.util.ArrayList<>();
		for (ServerPlayer player : activePlayers()) {
			trackStandingBlock(player);
			if (player.fishing != null && player.fishing.getHookedIn() instanceof ServerPlayer hooked && hooked != player) {
				com.edwinc125.minuterush.task.EntityTaskProgress.record(player.getUUID(), "hook:player");
			}
			if (task.isComplete(player)) {
				winners.add(player);
			}
		}
		if (!winners.isEmpty()) {
			winRound(winners);
		}
	}

	public String start() {
		clearCategoryTest();
		if (state == MatchState.MATCH_OVER) {
			return "The match is ending; try again once everyone is back in the lobby.";
		}
		if (state != MatchState.IDLE) {
			return "A match is already in progress.";
		}
		participants.clear();
		taskHistory.clear();
		for (ServerPlayer player : lobbyPlayers()) {
			participants.add(player.getUUID());
		}
		if (participants.isEmpty()) {
			return "No players are participating in this match.";
		}
		return beginMatch("Minute Rush started!");
	}

	public String startSolo(ServerPlayer player) {
		if (state == MatchState.MATCH_OVER) {
			return "The match is ending; try again once everyone is back in the lobby.";
		}
		if (state != MatchState.IDLE) {
			return "A match is already in progress.";
		}
		clearCategoryTest();
		lobbyReady.clear();
		lobbySpectators.clear();
		lobbyCountdownTicks = 0;
		participants.clear();
		participants.add(player.getUUID());
		return beginMatch("Singleplayer test mode started. Use /minute-rush solo-exit to stop.");
	}

	private String beginMatch(String message) {
		lobbyCountdownTicks = 0;
		scores.replaceAll((id, score) -> 0);
		taskHistory.clear();
		taskStarted.clear();
		resetVote.clear();
		checkResetVoteAfterDisconnect = false;
		difficultyProgress.reset();
		winStreak.clear();
		playerNames.clear();
		doubleRound = false;
		nextSelection = null;
		nextDouble = false;
		doubleCueTicks = -1;
		comebackPlayers = Set.of();
		matchTicks = 0;
		intermissionTicks = 0;
		currentTaskId = null;
		announcedPhase = null;
		pendingPhaseTitle = null;
		clearRun();
		matchEndSeconds = MATCH_END_DELAY_SECONDS;
		state = MatchState.PREPARING_ARENA;
		settingTitles = MatchAnnouncements.settings(config);
		settingTitleTicks = 0;
		showSettingTitle();
		server.getPlayerList().broadcastSystemMessage(Component.literal(config.matchStartSummary()), false);
		for (ServerPlayer player : activePlayers()) {
			playerNames.put(player.getUUID(), player.getGameProfile().name());
		}
		arena.beginPreparation(activePlayers().stream().toList(), lobbySpectatorPlayers(), config);
		// Easy from the start: the arena wait and the countdown are part of the warm-up.
		arena.setGameDifficulty(difficultyProgress.gameDifficulty());
		lobbyReady.clear();
		ScoreboardDisplay.refresh(server, this);
		updatePresentation();
		return message;
	}

	public String reset(String message) {
		resumeAfterEmptyMatch();
		clearCategoryTest();
		clearRun();
		fireworks.stop();
		clearPlayerInteractionGlow();
		arena.restoreLobbyState();
		cleanupPending = arena.cleanupActive();
		state = MatchState.IDLE;
		task = null;
		taskHistory.clear();
		taskStarted.clear();
		ticksRemaining = 0;
		countdownTicks = 0;
		awaitingArrival = false;
		arrivalWaitTicks = 0;
		intermissionTicks = 0;
		currentTaskId = null;
		currentTaskDifficulty = null;
		clearComebackEffects();
		doubleRound = false;
		nextSelection = null;
		nextDouble = false;
		doubleCueTicks = -1;
		winStreak.clear();
		playerNames.clear();
		refreshStreakGlow();
		skipVote.clear();
		resetVote.clear();
		checkResetVoteAfterDisconnect = false;
		participants.clear();
		lobbyReady.clear();
		lobbySpectators.clear();
		lobbyCountdownTicks = 0;
		scores.replaceAll((id, score) -> 0);
		server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
		if (!cleanupPending) {
			ScoreboardDisplay.clear(server);
			bossbar.removeAllPlayers();
			bossbar.setVisible(false);
			refreshLobbyPlayers();
		}
		return message;
	}

	public String skipRound() {
		if (state == MatchState.RUN_ACTIVE) {
			return "In Gauntlet, run this as a player to replace your current task for everyone.";
		}
		if (state != MatchState.ROUND_ACTIVE && state != MatchState.COUNTDOWN
				&& state != MatchState.PRE_GAME_COUNTDOWN && state != MatchState.INTERMISSION) {
			return "No round is active.";
		}
		skipCurrentRound("Round skipped by operator.");
		return "Round skipped.";
	}

	public String voteSkip(ServerPlayer player) {
		return voteSkip(player, null);
	}

	/** @param task in a Gauntlet in any order, the number of the task to vote to replace; otherwise null */
	public String voteSkip(ServerPlayer player, Integer task) {
		if (state == MatchState.RUN_ACTIVE && run != null) {
			if (!isParticipant(player)) {
				return "Only players in the current match can vote.";
			}
			return run.voteReplace(player, task, matchTicks);
		}
		if (state != MatchState.ROUND_ACTIVE) {
			return "There is no active task to vote on.";
		}
		int cooldown = SkipVote.cooldownSecondsLeft(ticksSinceTaskAnnounced);
		if (cooldown > 0) {
			return "Vote skip opens " + cooldown + (cooldown == 1 ? " second" : " seconds") + ". Give the task a chance first!";
		}

		List<UUID> eligible = eligibleVoters();
		int needed = SkipVote.required(eligible.size());
		return switch (skipVote.vote(player.getUUID(), eligible)) {
			case NOT_ELIGIBLE -> "Only players in the current match can vote to skip.";
			case ALREADY_VOTED -> "You already voted to skip (" + skipVote.count() + "/" + needed + ").";
			case ACCEPTED -> {
				server.getPlayerList().broadcastSystemMessage(Component.literal(
					player.getGameProfile().name() + " voted to skip the task (" + skipVote.count() + "/" + needed + "). ")
						.append(voteSkipButton()), false);
				yield VOTE_RECORDED;
			}
			case PASSED -> {
				skipCurrentRound("Vote passed: task skipped.");
				yield VOTE_RECORDED;
			}
		};
	}

	public String voteReset(ServerPlayer player) {
		if (!isMatchInProgress() && state != MatchState.MATCH_OVER) {
			return "There is no match to reset.";
		}
		List<UUID> eligible = eligibleVoters();
		return switch (resetVote.vote(player.getUUID(), eligible)) {
			case NOT_ELIGIBLE -> "Only connected match participants can vote to reset.";
			case ALREADY_VOTED -> "You already voted to reset (" + resetVote.count() + "/" + eligible.size() + ").";
			case ACCEPTED -> {
				server.getPlayerList().broadcastSystemMessage(Component.literal(
					player.getGameProfile().name() + " voted to reset the match (" + resetVote.count()
						+ "/" + eligible.size() + "). ")
					.append(Component.literal("[Vote to reset]").withStyle(style -> style
						.withColor(ChatFormatting.YELLOW)
						.withClickEvent(new ClickEvent.RunCommand("/minute-rush reset"))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to vote to reset the match"))))),
					false);
				yield VOTE_RECORDED;
			}
			case PASSED -> {
				reset("Vote passed: match reset.");
				yield VOTE_RECORDED;
			}
		};
	}

	private static Component voteSkipButton() {
		return Component.literal("[Vote to skip]").withStyle(style -> style
			.withColor(ChatFormatting.YELLOW)
			.withClickEvent(new ClickEvent.RunCommand("/voteskip"))
			.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to vote to skip this task"))));
	}

	private List<UUID> eligibleVoters() {
		return activePlayers().stream().map(ServerPlayer::getUUID).toList();
	}

	private void skipCurrentRound(String reason) {
		skipVote.clear();
		server.getPlayerList().broadcastSystemMessage(Component.literal(reason), false);
		beginIntermission(reason);
	}

	public boolean isCategoryTest(ServerPlayer player) {
		return testPlayer != null && testPlayer.getUUID().equals(player.getUUID());
	}

	public void chatMessage(ServerPlayer player, String message) {
		if (testPlayer != null && testPlayer.getUUID().equals(player.getUUID()) && testTask instanceof ChatTask chatTask) {
			chatTask.accept(player, message);
		}
		if (state == MatchState.ROUND_ACTIVE && task instanceof ChatTask chatTask
				&& isParticipant(player)) {
			chatTask.accept(player, message);
		}
		if (state == MatchState.RUN_ACTIVE && run != null && isParticipant(player)) {
			for (MinuteRushTask active : run.activeTasks(player.getUUID())) {
				if (active instanceof ChatTask chatTask) {
					chatTask.accept(player, message);
				}
			}
		}
	}

	/**
	 * In Gauntlet, players reach the same question at different times, so a message that answers any of the list's
	 * chat tasks is kept out of chat (and still counts for the sender). Returns true when the message was handled
	 * here and must not be broadcast.
	 */
	public boolean hideChatAnswer(ServerPlayer player, String message) {
		if (state != MatchState.RUN_ACTIVE || run == null || !run.isAnswer(player, message)) {
			return false;
		}
		chatMessage(player, message);
		player.sendSystemMessage(Component.literal("You: " + message).withStyle(ChatFormatting.GRAY)
			.append(Component.literal(" (hidden, it's an answer)").withStyle(ChatFormatting.DARK_GRAY,
				ChatFormatting.ITALIC)));
		return true;
	}

	/** {@code /skiptask}: in Gauntlet, moves the player's current task to the end of their list. */
	public String skipTask(ServerPlayer player) {
		if (state != MatchState.RUN_ACTIVE || run == null) {
			return "You can only skip a task during a Gauntlet or Time Attack.";
		}
		if (!isParticipant(player)) {
			return "Only players in the current match can skip a task.";
		}
		return run.skip(player, matchTicks);
	}

	/** An operator's {@code /minute-rush skip} during a Gauntlet: replaces their own current task for everyone. */
	public String replaceOwnTask(ServerPlayer player) {
		if (state != MatchState.RUN_ACTIVE || run == null) {
			return skipRound();
		}
		int index = run.currentIndex(player.getUUID());
		if (index < 0) {
			return "You have no task to replace.";
		}
		return run.replace(index, matchTicks, player.getGameProfile().name() + " replaced a task");
	}

	public String startCategoryTest(ServerPlayer player, String category) {
		List<TaskFactory.Selection> selections = TaskFactory.category(server.overworld(), category);
		if (selections.isEmpty()) {
			return "Unknown or empty test category: " + category;
		}
		clearCategoryTest();
		if (player.gameMode() == ArenaManager.LOBBY_GAME_MODE) {
			// Lobby players are in adventure; tasks need survival. The lobby puts them back once the test ends.
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		}
		testPlayer = player;
		testCategory = category;
		testSelections = selections;
		testIndex = 0;
		assignTestTask();
		return "Category test started: " + category + ".";
	}

	public String skipTestTask(ServerPlayer player) {
		if (!isCategoryTest(player)) {
			return "No category test is active for this player.";
		}
		advanceTestTask();
		return "Test task skipped.";
	}

	public String status() {
		String mode = participants.size() == 1 ? "singleplayer test" : "multiplayer";
		String paused = emptyMatchPause.isPaused() ? " (paused: no participants online)" : "";
		return "Game mode: " + config.mode().displayName() + ". State: " + state + paused + " (" + mode + "), target score: " + config.targetScore()
			+ ", round seconds: " + config.roundDurationSeconds() + ", difficulty: " + difficultyDescription();
	}

	private String difficultyDescription() {
		if (config.difficulty() != com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE) {
			return config.difficulty().id();
		}
		return isMatchInProgress()
			? "progressive (now " + difficultyProgress.progressivePhase().id() + ")"
			: "progressive";
	}

	private void startRound() {
		if (state != MatchState.ROUND_ACTIVE) return;
		if (nextSelection == null) {
			prepareNextRound();
		}
		TaskFactory.Selection selection = nextSelection;
		doubleRound = nextDouble;
		nextSelection = null;
		nextDouble = false;
		arena.setGameDifficulty(difficultyProgress.gameDifficulty());
		pendingPhaseTitle = null;
		task = selection.task();
		currentTaskId = selection.id();
		currentTaskDifficulty = selection.difficulty();
		if (isDeathTask()) {
			protectDeathsFor(currentTaskId);
		}
		skipVote.clear();
		taskHistory.selected(selection.id());
		if (selection.id().startsWith(com.edwinc125.minuterush.task.TriviaCatalog.QUESTION_PREFIX)) {
			triviaHistory().asked(selection.id());
		}
		taskStarted.clear();

		ticksRemaining = config.roundDurationSeconds() * 20;
		ticksSinceTaskAnnounced = 0;
		Component announcement = Component.literal("New round: ");
		if (doubleRound) {
			announcement = doubleText("DOUBLE POINTS! ", 0)
				.append(Component.literal("New round: ").withStyle(style -> style.withColor(ChatFormatting.WHITE)
					.withBold(false)));
		}
		server.getPlayerList().broadcastSystemMessage(Component.empty().append(announcement)
			.append(Component.literal(task.description() + " ")).append(voteSkipButton()), false);
		if (doubleRound) {
			title(doubleText("DOUBLE POINTS", 0), Component.literal(task.description()).withStyle(ChatFormatting.WHITE));
		} else {
			title("NEW TASK", task.description());
		}
		playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0f, 1.2f);
		if (doubleRound) {
			startDoubleCue();
		}
		updateComeback();
		for (ServerPlayer player : activePlayers()) {
			task.begin(player);
			taskStarted.add(player.getUUID());
		}
		ScoreboardDisplay.refresh(server, this);
		updatePresentation();
	}

	/**
	 * Chooses the next round's task, and whether it is a double point round, at the start of the break before it.
	 * The task stays hidden until the round starts; a double point round is announced straight away so players can
	 * get ready.
	 */
	private void prepareNextRound() {
		java.util.Collection<ServerPlayer> players = activePlayers();
		nextSelection = TaskFactory.next(server.overworld(), random, taskHistory.recent(),
			taskHistory.completed(),
			players.size() > 1, id -> arena.taskAvailable(id) && arena.taskPossibleNow(id, players, config, matchTicks)
				&& !(id.startsWith(com.edwinc125.minuterush.task.TriviaCatalog.QUESTION_PREFIX)
					&& triviaHistory().isRecent(id)),
			// N counts everyone in the match, including anyone briefly disconnected (they can rejoin). Counting only
			// online players would let one dropped connection end the warm-up early, with no way back.
			difficultyProgress.next(config.difficulty(), participants.size(), matchTicks));
		notePhaseChange();
		nextDouble = config.doublePoints() && RoundPoints.rollDoubleRound(random, nextSelection.difficulty());
		if (nextDouble) {
			server.getPlayerList().broadcastSystemMessage(Component.literal("The next round is a ")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
				.append(doubleText("DOUBLE POINT", 0))
				.append(Component.literal(" round! Lock in!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)),
				false);
			startDoubleCue();
		}
	}

	/**
	 * In progressive mode, remembers the phase the match starts in (shown when the arena is ready) and queues a
	 * title and chat line for every later change, shown in the break before the first round of the new phase.
	 */
	private void notePhaseChange() {
		if (config.difficulty() != com.edwinc125.minuterush.task.MatchDifficulty.PROGRESSIVE) {
			return;
		}
		com.edwinc125.minuterush.task.MatchDifficulty phase = difficultyProgress.progressivePhase();
		if (announcedPhase == null) {
			announcedPhase = phase;
			return;
		}
		if (phase != announcedPhase) {
			announcedPhase = phase;
			pendingPhaseTitle = phase;
			server.getPlayerList().broadcastSystemMessage(MatchAnnouncements.modeChat(phase, false), false);
			playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 1.0f, phase == com.edwinc125.minuterush.task.MatchDifficulty.HARD
				? 0.6f : 0.9f);
		}
	}

	/** Shows the next match setting in the title every couple of seconds while the arena is prepared. */
	private void tickSettingTitles() {
		if (++settingTitleTicks % MatchAnnouncements.SETTING_TITLE_TICKS == 0) {
			showSettingTitle();
		}
	}

	private void showSettingTitle() {
		int index = settingTitleTicks / MatchAnnouncements.SETTING_TITLE_TICKS;
		if (index >= settingTitles.size()) {
			return;
		}
		MatchAnnouncements.Setting setting = settingTitles.get(index);
		for (ServerPlayer player : activePlayers()) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(5, MatchAnnouncements.SETTING_TITLE_TICKS - 10, 5));
			player.connection.send(new ClientboundSetTitleTextPacket(setting.title()));
			player.connection.send(new ClientboundSetSubtitleTextPacket(setting.subtitle()));
		}
		playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.8f, 1.0f + index * 0.08f);
	}

	private TriviaHistory triviaHistory() {
		if (triviaHistory == null) {
			triviaHistory = new TriviaHistory(configFolder().resolve("trivia-history.txt"));
		}
		return triviaHistory;
	}

	/** Where the settings and trivia history are kept. */
	private java.nio.file.Path configFolder() {
		return server.getServerDirectory().resolve("config").resolve("minuterush");
	}

	private void startDoubleCue() {
		doubleCueTicks = 0;
	}

	/** A rising run of bells, louder than the ordinary round sounds, for double point rounds. */
	private void tickDoubleCue() {
		if (doubleCueTicks < 0) {
			return;
		}
		if (doubleCueTicks % DOUBLE_CUE_SPACING_TICKS == 0) {
			playSound(SoundEvents.BELL_BLOCK, 1.0f, DOUBLE_CUE_PITCHES[doubleCueTicks / DOUBLE_CUE_SPACING_TICKS]);
		}
		if (++doubleCueTicks >= DOUBLE_CUE_PITCHES.length * DOUBLE_CUE_SPACING_TICKS) {
			doubleCueTicks = -1;
		}
	}

	/**
	 * Double point text with its letters alternating between gold and yellow, so it stands out from the usual
	 * gold messages. {@code phase} swaps which colour comes first; changing it over time makes the text flash.
	 */
	static MutableComponent doubleText(String text, int phase) {
		MutableComponent result = Component.empty();
		int letter = phase;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			ChatFormatting color = letter % 2 == 0 ? ChatFormatting.GOLD : ChatFormatting.YELLOW;
			result.append(Component.literal(String.valueOf(c)).withStyle(ChatFormatting.BOLD, color));
			if (c != ' ') {
				letter++;
			}
		}
		return result;
	}

	/** Updates the sidebar of everyone online for the Minute Rush match in progress; spectators get theirs too. */
	void showMatchSidebars() {
		if (isGauntlet()) {
			hideMatchSidebars();
			return;
		}
		MatchSidebar.Phase phase = switch (state) {
			case ROUND_ACTIVE -> MatchSidebar.Phase.ROUND;
			case COUNTDOWN, INTERMISSION -> MatchSidebar.Phase.BREAK;
			case PRE_GAME_COUNTDOWN -> awaitingArrival ? MatchSidebar.Phase.PREPARING : MatchSidebar.Phase.BREAK;
			case MATCH_OVER -> MatchSidebar.Phase.OVER;
			default -> MatchSidebar.Phase.PREPARING;
		};
		boolean round = phase == MatchSidebar.Phase.ROUND;
		int seconds = round ? timeScore()
			: ((state == MatchState.INTERMISSION ? intermissionTicks : countdownTicks) + 19) / 20;
		MatchSidebar.Match match = new MatchSidebar.Match(phase, seconds, task == null ? null : task.description(),
			currentTaskDifficulty, round ? doubleRound : nextDouble, config.targetScore(), participantScores(),
			playerNames);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			matchSidebar.show(player, ScoreboardDisplay.title(config.mode()), MatchSidebar.lines(match, id,
				winStreak.isNotable(id) ? winStreak.count() : 0, comebackPlayers.contains(id)));
		}
	}

	void hideMatchSidebars() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			matchSidebar.hide(player);
		}
	}

	private Map<UUID, Integer> participantScores() {
		Map<UUID, Integer> participantScores = new HashMap<>();
		for (UUID id : participants) {
			participantScores.put(id, score(id));
		}
		return participantScores;
	}

	private int doubleFlashPhase() {
		return (server.getTickCount() / DOUBLE_FLASH_TICKS) % 2;
	}

	/** Discussion #23: the leader, your score and your place, in the action bar, for anyone who can't see the sidebar. */
	private void sendStandings() {
		Map<UUID, Integer> participantScores = participantScores();
		String streak = winStreak.count() >= WinStreak.ANNOUNCE_FROM
			? playerNames.getOrDefault(winStreak.holder(), "?") + " on a " + winStreak.count() + "-win streak"
			: null;
		if (run != null && (state == MatchState.RUN_ACTIVE || state == MatchState.MATCH_OVER)) {
			for (ServerPlayer player : activePlayers()) {
				player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
					run.actionBar(player.getUUID())));
			}
			return;
		}
		for (ServerPlayer player : activePlayers()) {
			com.edwinc125.minuterush.task.TaskProgress progress = state == MatchState.ROUND_ACTIVE && task != null
				? task.progress(player) : null;
			Standings.Line line = Standings.line(participantScores, playerNames, player.getUUID());
			player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
				progressPrefix(progress).append(standingsText(line, streak,
					comebackPlayers.contains(player.getUUID()) && state == MatchState.ROUND_ACTIVE))));
		}
	}

	/** "3/8 oak logs | " ahead of the standings while on a counted task; empty otherwise. */
	static MutableComponent progressPrefix(com.edwinc125.minuterush.task.TaskProgress progress) {
		MutableComponent text = Component.empty();
		return progress == null ? text
			: text.append(Component.literal(progress.text()).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
				.append(Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY));
	}

	/**
	 * The action bar standings, coloured by part: labels gray, the leader gold, your score green when you lead and
	 * aqua otherwise, your place gold/white/red for first/middle/last, and extras (streak, comeback, double points)
	 * in their own colours.
	 */
	private Component standingsText(Standings.Line line, String streak, boolean comeback) {
		Component separator = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY);
		MutableComponent text = Component.empty();
		if (state == MatchState.ROUND_ACTIVE && doubleRound) {
			text.append(doubleText("2×", doubleFlashPhase())).append(separator);
		}
		text.append(Component.literal("Leader: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(line.leader()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(String.valueOf(line.top())).withStyle(ChatFormatting.YELLOW))
			.append(separator)
			.append(Component.literal("You: ").withStyle(ChatFormatting.GRAY))
			.append(Component.literal(line.own() + "/" + config.targetScore())
				.withStyle(line.rank() == 1 ? ChatFormatting.GREEN : ChatFormatting.AQUA, ChatFormatting.BOLD))
			.append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY))
			.append(Component.literal(Standings.ordinal(line.rank()) + "/" + line.players())
				.withStyle(placeColor(line)));
		if (comeback) {
			text.append(separator).append(Component.literal("Comeback 2×").withStyle(ChatFormatting.GREEN));
		}
		if (streak != null) {
			text.append(separator).append(Component.literal(streak).withStyle(ChatFormatting.LIGHT_PURPLE));
		}
		return text;
	}

	private static ChatFormatting placeColor(Standings.Line line) {
		if (line.rank() == 1) return ChatFormatting.GOLD;
		if (line.players() > 1 && line.rank() == line.players()) return ChatFormatting.RED;
		return ChatFormatting.WHITE;
	}

	private void tickCategoryTest() {
		if (testPlayer != null) {
			ServerPlayer online = server.getPlayerList().getPlayer(testPlayer.getUUID());
			if (online != null) testPlayer = online;
			if (isDeathTaskId(testTaskId())) {
				protectDeathsFor(testTaskId());
			}
			trackStandingBlock(testPlayer);
		}
		if (testPlayer != null && testTask != null && testTask.isComplete(testPlayer)) {
			advanceTestTask();
		}
	}

	private void advanceTestTask() {
		testIndex = (testIndex + 1) % testSelections.size();
		assignTestTask();
	}

	private void assignTestTask() {
		testTask = testSelections.get(testIndex).task();
		if (isDeathTaskId(testTaskId())) {
			protectDeathsFor(testTaskId());
		}
		testTask.begin(testPlayer);
		testPlayer.sendSystemMessage(Component.literal(
			"Category test [" + testCategory + "] " + (testIndex + 1) + "/" + testSelections.size()
				+ ": " + testTask.description()).withStyle(ChatFormatting.AQUA));
	}

	private void clearCategoryTest() {
		testPlayer = null;
		testCategory = null;
		testSelections = List.of();
		testIndex = 0;
		testTask = null;
	}

	private void beginIntermission(String message) {
		state = MatchState.INTERMISSION;
		intermissionMessage = message;
		intermissionTicks = config.interRoundBreakSeconds() * 20;
		lastIntermissionSecond = -1;
		clearPlayerInteractionGlow();
		clearComebackEffects();
		refreshStreakGlow();
		prepareNextRound();
		title("Round complete", message);
		playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 0.8f);
		updatePresentation();
	}

	private void playCountdownCue(int ticks) {
		if (ticks <= 0 || ticks % 20 != 0) {
			return;
		}
		int seconds = Math.max(1, (ticks + 19) / 20);
		playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, countdownPitch(seconds));
	}

	private static float countdownPitch(int seconds) {
		return switch (seconds) {
			case 1 -> 1.2f;
			case 2 -> 0.9f;
			default -> 0.6f;
		};
	}

	private void updateIntermissionPresentation() {
		int elapsed = config.interRoundBreakSeconds() * 20 - intermissionTicks;
		int second = Math.max(1, (intermissionTicks + 19) / 20);
		if (elapsed >= 40 && second != lastIntermissionSecond) {
			int seconds = Math.max(1, Math.min(3, (intermissionTicks + 19) / 20));
			if (pendingPhaseTitle != null) {
				// A new progressive phase starts with this round: the mode is the title, the countdown below it.
				title(MatchAnnouncements.modeTitle(pendingPhaseTitle), nextDouble
					? doubleText("DOUBLE POINTS", seconds).append(Component.literal(" round in " + seconds)
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
					: Component.literal("Next round in " + seconds).withStyle(ChatFormatting.WHITE));
			} else if (nextDouble) {
				title(Component.literal(Integer.toString(seconds)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					doubleText("DOUBLE POINTS", seconds).append(Component.literal(" round!")
						.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			} else {
				title(Integer.toString(seconds), "Next round");
			}
			if (second != lastIntermissionSecond) {
				playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f,
					countdownPitch(seconds));
			}
			lastIntermissionSecond = second;
		} else if (elapsed < 40 && lastIntermissionSecond != 0) {
			if (nextDouble) {
				title(Component.literal("Round complete").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					Component.literal(intermissionMessage + " Next: ").withStyle(ChatFormatting.WHITE)
						.append(doubleText("DOUBLE POINTS!", 0)));
			} else {
				title("Round complete", intermissionMessage);
			}
			lastIntermissionSecond = 0;
		}
		updatePresentation();
	}

	public void blockUsed(ServerPlayer player, net.minecraft.core.BlockPos pos) {
		String block = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(pos).getBlock()).getPath();
		for (com.edwinc125.minuterush.task.InteractionTask interaction : interactionTasks(player)) {
			if (!interaction.countsStandingOn()) {
				interaction.record(player, block);
			}
		}
	}

	/**
	 * Completes "Step on a pressure plate" while the player stands on one. A pressure plate has no collision, so the
	 * player's feet are inside the plate's block and {@code getOnPos()} is the block under it; both are checked.
	 * No step-off is needed, so a player already standing on a plate when the task starts completes it (#29).
	 */
	private void trackStandingBlock(ServerPlayer player) {
		for (com.edwinc125.minuterush.task.InteractionTask interaction : interactionTasks(player)) {
			if (!interaction.countsStandingOn()) {
				continue;
			}
			for (net.minecraft.core.BlockPos pos : List.of(player.blockPosition(), player.getOnPos())) {
				String block = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(pos).getBlock()).getPath();
				if (interaction.accepts(block)) {
					interaction.record(player, block);
					break;
				}
			}
		}
	}

	public void entityUsed(ServerPlayer player, String target) {
		for (com.edwinc125.minuterush.task.InteractionTask interaction : interactionTasks(player)) {
			if (!interaction.countsStandingOn()) {
				interaction.record(player, target);
			}
		}
	}

	/**
	 * The interaction tasks the player is working on: the round's task during a round, and the player's category
	 * test task, so interaction tasks such as "Open a chest" also complete in test mode (#35).
	 */
	private List<com.edwinc125.minuterush.task.InteractionTask> interactionTasks(ServerPlayer player) {
		List<com.edwinc125.minuterush.task.InteractionTask> tasks = new java.util.ArrayList<>(2);
		if (state == MatchState.ROUND_ACTIVE && task instanceof com.edwinc125.minuterush.task.InteractionTask interaction) {
			tasks.add(interaction);
		}
		if (state == MatchState.RUN_ACTIVE && run != null) {
			for (MinuteRushTask active : run.activeTasks(player.getUUID())) {
				if (active instanceof com.edwinc125.minuterush.task.InteractionTask interaction) {
					tasks.add(interaction);
				}
			}
		}
		if (isCategoryTest(player) && testTask instanceof com.edwinc125.minuterush.task.InteractionTask interaction
				&& !tasks.contains(interaction)) {
			tasks.add(interaction);
		}
		return tasks;
	}

	private void title(String title, String subtitle) {
		title(Component.literal(title).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
			Component.literal(subtitle).withStyle(ChatFormatting.WHITE));
	}

	private void title(Component title, Component subtitle) {
		for (ServerPlayer player : activePlayers()) {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(
				TitleTimings.FADE_IN_TICKS, TitleTimings.STAY_TICKS, TitleTimings.FADE_OUT_TICKS));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
			player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		}
	}

	private void playSound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		Holder<net.minecraft.sounds.SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
		for (ServerPlayer player : activePlayers()) {
			player.connection.send(new ClientboundSoundPacket(
				holder, SoundSource.MASTER, player.getX(), player.getY(), player.getZ(),
				volume, pitch, random.nextLong()));
		}
	}

	private void updatePresentation() {
		if (state == MatchState.PRE_GAME_COUNTDOWN && awaitingArrival) {
			updateArrivalPresentation();
			return;
		}
		// Everyone online sees the bossbar, including spectators who are not on the scoreboard.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			bossbar.addPlayer(player);
		}
		bossbar.setVisible(state == MatchState.COUNTDOWN || state == MatchState.PRE_GAME_COUNTDOWN
			|| state == MatchState.ROUND_ACTIVE || state == MatchState.INTERMISSION
			|| state == MatchState.MATCH_OVER);
		boolean doubleAhead = nextDouble && (state == MatchState.INTERMISSION || state == MatchState.COUNTDOWN
			|| state == MatchState.PRE_GAME_COUNTDOWN);
		bossbar.setColor((state == MatchState.ROUND_ACTIVE && doubleRound) || doubleAhead
			? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.BLUE);
		int flash = doubleFlashPhase();
		if (state == MatchState.ROUND_ACTIVE && ticksRemaining > 0) {
			MutableComponent name = Component.empty();
			if (doubleRound) {
				name.append(doubleText("2× POINTS", flash))
					.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY));
			}
			name.append(Component.literal(task.description()).withStyle(taskColor(currentTaskDifficulty),
					ChatFormatting.BOLD))
				.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal(timeScore() + "s").withStyle(MatchSidebar.timeColor(timeScore()), ChatFormatting.BOLD));
			bossbar.setName(name);
			bossbar.setProgress(Math.max(0.0f, Math.min(1.0f,
				(float) ticksRemaining / (config.roundDurationSeconds() * 20.0f))));
		} else if (state == MatchState.COUNTDOWN || state == MatchState.PRE_GAME_COUNTDOWN) {
			bossbar.setName(isGauntlet()
				? Component.literal(config.mode() == com.edwinc125.minuterush.config.GameMode.TIME_ATTACK
						? "Time Attack starts in " : "The Gauntlet starts in ").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)
					.append(Component.literal(Math.max(1, (countdownTicks + 19) / 20) + "s")
						.withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD))
				: nextRoundName(doubleAhead, Math.max(1, (countdownTicks + 19) / 20), flash));
			bossbar.setProgress(Math.max(0.0f, Math.min(1.0f,
				countdownTicks / (float) (config.preGameCountdownSeconds() * 20))));
		} else if (state == MatchState.INTERMISSION) {
			bossbar.setName(nextRoundName(doubleAhead, Math.max(1, (intermissionTicks + 19) / 20), flash));
			bossbar.setProgress(Math.max(0.0f, Math.min(1.0f,
				intermissionTicks / (float) (config.interRoundBreakSeconds() * 20))));
		} else if (state == MatchState.MATCH_OVER && reveal != null) {
			bossbar.setName(Component.literal("BONUS AWARDS").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			bossbar.setProgress(1.0f);
		} else if (state == MatchState.MATCH_OVER) {
			bossbar.setName(Component.literal("Returning to lobby in " + Math.max(1, (matchOverTicks + 19) / 20) + "s")
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			bossbar.setProgress(Math.max(0.0f, Math.min(1.0f,
				matchOverTicks / (float) (matchEndSeconds * 20))));
		}

		ScoreboardDisplay.refresh(server, this);
	}

	private static Component nextRoundName(boolean doubleAhead, int seconds, int flash) {
		MutableComponent name = Component.empty();
		if (doubleAhead) {
			name.append(doubleText("DOUBLE POINTS", flash))
				.append(Component.literal(" round in ").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		} else {
			name.append(Component.literal("Next round in ").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		}
		return name.append(Component.literal(seconds + "s").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
	}

	static ChatFormatting taskColor(TaskDifficulty difficulty) {
		return switch (difficulty) {
			case SIMPLE -> ChatFormatting.AQUA;
			case EASY -> ChatFormatting.GREEN;
			case MEDIUM -> ChatFormatting.YELLOW;
			case HARD -> ChatFormatting.RED;
		};
	}

	private void tickMatchOver() {
		fireworks.tick(server, random);
		if (reveal != null) {
			arena.holdFrozen();
			reveal.tick();
			if (reveal.done()) {
				reveal = null;
				arena.release();
				announceRunEnd(new GauntletRun.Result(run.leaders(), true));
			}
		}
		if (--matchOverTicks > 0) {
			updatePresentation();
			return;
		}
		clearRun();
		fireworks.stop();
		arena.restoreLobbyState();
		cleanupPending = arena.cleanupActive();
		state = MatchState.IDLE;
		winStreak.clear();
		refreshStreakGlow();
	}

	/**
	 * Awards points to every player who completed the task this tick: 1, or 2 in a double point round or with
	 * comeback help (the two don't stack).
	 */
	private void winRound(List<ServerPlayer> winners) {
		difficultyProgress.taskCompleted();
		taskHistory.completed(currentTaskId);
		List<String> names = new java.util.ArrayList<>();
		List<String> scoreParts = new java.util.ArrayList<>();
		List<String> matchWinners = new java.util.ArrayList<>();
		List<UUID> matchWinnerIds = new java.util.ArrayList<>();
		boolean anyComeback = false;
		for (ServerPlayer winner : winners) {
			boolean comeback = comebackPlayers.contains(winner.getUUID());
			anyComeback |= comeback;
			int points = RoundPoints.points(doubleRound, comeback);
			int newScore = score(winner.getUUID()) + points;
			scores.put(winner.getUUID(), newScore);
			String name = winner.getGameProfile().name();
			playerNames.put(winner.getUUID(), name);
			names.add(name);
			String bonus = points > 1 ? " +" + points : "";
			scoreParts.add(winners.size() == 1 ? newScore + "/" + config.targetScore() + bonus
				: name + " " + newScore + "/" + config.targetScore() + bonus);
			if (newScore >= config.targetScore()) {
				matchWinners.add(name);
				matchWinnerIds.add(winner.getUUID());
			}
		}
		String who = WinnerNames.join(names) + " " + WinnerNames.verb(names);
		String why = doubleRound ? " Double points!" : anyComeback ? " Comeback double points!" : "";
		server.getPlayerList().broadcastSystemMessage(Component.literal(
			who + " the round! (" + String.join(", ", scoreParts) + ")" + why), false);
		String subtitle;
		if (winners.size() == 1) {
			subtitle = "Round score: " + scoreParts.get(0);
		} else {
			subtitle = doubleRound ? "+2 points each" : anyComeback ? "Points awarded" : "+1 point each";
		}
		title(who + "!", subtitle);
		playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1.4f);
		playSound(SoundEvents.PLAYER_LEVELUP, 1.0f, 1.0f);
		ScoreboardDisplay.refresh(server, this);
		WinStreak.Update streak = winStreak.roundWon(winners.stream().map(ServerPlayer::getUUID).toList());
		if (!matchWinners.isEmpty()) {
			// Stay in the arena for a few seconds before returning everyone to the lobby (see tickMatchOver).
			String matchWho = WinnerNames.join(matchWinners) + " " + WinnerNames.verb(matchWinners);
			state = MatchState.MATCH_OVER;
			matchOverTicks = MATCH_END_DELAY_SECONDS * 20;
			task = null;
			celebrate(matchWinnerIds);
			playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
			title(matchWho + " the match!", "Returning to lobby in " + MATCH_END_DELAY_SECONDS + "s");
			server.getPlayerList().broadcastSystemMessage(Component.literal(
				matchWho + " the match! " + PLAY_AGAIN), false);
			clearPlayerInteractionGlow();
			clearComebackEffects();
			refreshStreakGlow();
			updatePresentation();
		} else {
			announceStreak(streak, names);
			beginIntermission(who + " the round!");
		}
	}

	/** Announces a win streak of {@link WinStreak#ANNOUNCE_FROM} or more, or the end of one. */
	private void announceStreak(WinStreak.Update streak, List<String> roundWinners) {
		if (streak.broken() != null) {
			server.getPlayerList().broadcastSystemMessage(Component.literal(WinnerNames.join(roundWinners) + " ended "
				+ playerNames.getOrDefault(streak.broken(), "the leader") + "'s " + streak.brokenCount()
				+ "-round win streak!").withStyle(ChatFormatting.AQUA), false);
		}
		if (streak.notable()) {
			String name = playerNames.getOrDefault(streak.holder(), "Someone");
			String hunt = config.pvp() ? " They're glowing until someone else wins a round. Hunt them down!" : "";
			server.getPlayerList().broadcastSystemMessage(Component.literal(name + " is on a " + streak.count()
				+ "-round win streak!" + hunt).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD), false);
			playSound(SoundEvents.BLAZE_SHOOT, 0.6f, 1.2f);
		}
	}

	/**
	 * Works out who gets comeback help this round, announces any change, and gives them Speed and Haste for the
	 * round. Double points are applied in {@link #winRound}.
	 */
	private void updateComeback() {
		Set<UUID> previous = comebackPlayers;
		Map<UUID, Integer> participantScores = new HashMap<>();
		for (UUID id : participants) {
			participantScores.put(id, score(id));
		}
		comebackPlayers = config.comeback() ? Comeback.trailing(participantScores) : Set.of();
		List<ServerPlayer> helped = activePlayers().stream()
			.filter(player -> comebackPlayers.contains(player.getUUID())).toList();
		if (!comebackPlayers.equals(previous) && !helped.isEmpty()) {
			List<String> names = helped.stream().map(player -> player.getGameProfile().name()).toList();
			server.getPlayerList().broadcastSystemMessage(Component.literal("Comeback help for "
				+ WinnerNames.join(names) + ": Speed, Haste and double points while " + Comeback.GAP
				+ "+ points behind.").withStyle(ChatFormatting.GREEN), false);
		}
		for (ServerPlayer player : helped) {
			applyComebackEffects(player, ticksRemaining);
		}
	}

	/**
	 * Comeback effects are ambient with no particles, which is how {@link #clearComebackEffects} tells them apart
	 * from a potion or beacon effect the player already had.
	 */
	private static void applyComebackEffects(ServerPlayer player, int ticks) {
		int duration = Math.max(1, ticks) + COMEBACK_EFFECT_EXTRA_TICKS;
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
			net.minecraft.world.effect.MobEffects.SPEED, duration, 0, true, false, true));
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
			net.minecraft.world.effect.MobEffects.HASTE, duration, 0, true, false, true));
	}

	/** Removes the comeback effects at the end of a round; players who are offline keep them until they expire. */
	private void clearComebackEffects() {
		for (UUID id : comebackPlayers) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) {
				continue;
			}
			for (var effect : List.of(net.minecraft.world.effect.MobEffects.SPEED,
					net.minecraft.world.effect.MobEffects.HASTE)) {
				net.minecraft.world.effect.MobEffectInstance instance = player.getEffect(effect);
				if (instance != null && instance.isAmbient() && !instance.isVisible() && instance.getAmplifier() == 0) {
					player.removeEffect(effect);
				}
			}
		}
	}

	/**
	 * With PvP on, the player on a win streak of {@link WinStreak#ANNOUNCE_FROM} or more glows for the rest of the
	 * match until someone else wins a round. This shares the glowing tag with player tasks: a player glowing for
	 * both is tracked here only, and handed back to {@link #glowTagged} when the streak ends during a player task.
	 */
	private void refreshStreakGlow() {
		UUID desired = config.pvp() && isMatchInProgress() && winStreak.count() >= WinStreak.ANNOUNCE_FROM
			? winStreak.holder() : null;
		if (java.util.Objects.equals(desired, streakGlowing)) {
			// Dying replaces the player entity, and the new one doesn't glow: turn it back on.
			ServerPlayer holder = desired == null ? null : server.getPlayerList().getPlayer(desired);
			if (holder != null && !holder.hasGlowingTag()) {
				holder.setGlowingTag(true);
			}
			return;
		}
		if (streakGlowing != null) {
			ServerPlayer previous = server.getPlayerList().getPlayer(streakGlowing);
			boolean playerTask = state == MatchState.ROUND_ACTIVE && TaskFactory.isPlayerTask(currentTaskId);
			if (previous == null || playerTask) {
				// Cleared when the player task ends, or when they rejoin.
				glowTagged.add(streakGlowing);
			} else {
				previous.setGlowingTag(false);
			}
			streakGlowing = null;
		}
		if (desired == null) {
			return;
		}
		ServerPlayer holder = server.getPlayerList().getPlayer(desired);
		// Offline: retried every tick. Already glowing from something else: left alone, like player tasks do.
		if (holder != null && (!holder.hasGlowingTag() || glowTagged.contains(desired))) {
			glowTagged.remove(desired);
			holder.setGlowingTag(true);
			streakGlowing = desired;
		}
	}

	/** Picks the Gauntlet list now that everyone is in the arena, and hands out the first tasks. */
	private void startRun() {
		java.util.Collection<ServerPlayer> players = activePlayers();
		int seconds = config.mode() == com.edwinc125.minuterush.config.GameMode.TIME_ATTACK ? 90
			: GauntletRules.secondsPerTask(config.gauntletMinutes(), config.gauntletTasks());
		run = GauntletRun.create(runHost, server.overworld(), random, config,
			id -> arena.taskAvailable(id) && arena.taskPossibleForRun(id, players, seconds)
				&& !(id.startsWith(com.edwinc125.minuterush.task.TriviaCatalog.QUESTION_PREFIX)
					&& triviaHistory().isRecent(id)));
		for (TaskFactory.Selection selection : run.tasks()) {
			if (selection.id().startsWith(com.edwinc125.minuterush.task.TriviaCatalog.QUESTION_PREFIX)) {
				triviaHistory().asked(selection.id());
			}
		}
		// The warm-up: Easy until the first player has done the list's easy start (see GauntletRun#endWarmUp).
		arena.setGameDifficulty(net.minecraft.world.Difficulty.EASY);
		bossbar.setVisible(false);
		ScoreboardDisplay.clear(server);
		run.start(participants, matchTicks);
		run.updatePresentation(matchTicks);
	}

	private void tickRun() {
		arena.expandBorder(config);
		for (ServerPlayer player : activePlayers()) {
			trackStandingBlock(player);
		}
		GauntletRun.Result result = run.tick(matchTicks);
		if (result != null) {
			endRun(result);
			return;
		}
		if (matchTicks % 10 == 0 && run.anyOrder()) {
			TaskListItem.discardDropped(server);
			for (ServerPlayer player : activePlayers()) {
				if (player.isAlive()) {
					TaskListItem.ensure(player);
				}
			}
		}
		if (matchTicks % 10 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (!participants.contains(player.getUUID())) {
					run.showSpectator(player);
				}
			}
		}
	}

	/**
	 * Someone finished every task, or time ran out: show the final standings, then return to the lobby. A Time Attack
	 * with Bonus Awards on first freezes everyone and reveals the awards, which can change the winner.
	 */
	private void endRun(GauntletRun.Result result) {
		state = MatchState.MATCH_OVER;
		matchEndSeconds = GauntletRules.MATCH_END_SECONDS;
		matchOverTicks = matchEndSeconds * 20;
		// Before the Bonus Awards, whose random points would make scores hard to compare.
		recordRuns(result);
		if (run.timeAttack() && config.bonusAwards()) {
			reveal = run.bonusReveal(random, matchTicks);
			if (reveal != null) {
				arena.freeze(new java.util.ArrayList<>(activePlayers()));
				matchOverTicks += reveal.lengthTicks();
				return;
			}
		}
		announceRunEnd(result);
	}

	private void announceRunEnd(GauntletRun.Result result) {
		List<String> names = result.winners().stream().map(id -> playerNames.getOrDefault(id, "?")).toList();
		Component headline;
		if (names.isEmpty()) {
			headline = Component.literal("Time's up! Nobody finished a task.").withStyle(ChatFormatting.GOLD,
				ChatFormatting.BOLD);
			title("Time's up!", "Nobody finished a task");
		} else if (run.timeAttack()) {
			String who = WinnerNames.join(names) + " " + WinnerNames.verb(names);
			int points = run.points(result.winners().get(0));
			headline = Component.literal("Time's up! " + who + " Time Attack with " + points
				+ (points == 1 ? " point!" : " points!")).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			title(who + " Time Attack!", "Returning to lobby in " + matchEndSeconds + "s");
		} else {
			String who = WinnerNames.join(names) + " " + WinnerNames.verb(names);
			String how = result.timeUp()
				? " the Gauntlet with " + run.done(result.winners().get(0)) + "/" + run.taskCount() + " tasks!"
				: " the Gauntlet in " + run.finishTime(result.winners().get(0)) + "!";
			headline = Component.literal((result.timeUp() ? "Time's up! " : "") + who + how)
				.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
			title(who + " the Gauntlet!", "Returning to lobby in " + matchEndSeconds + "s");
		}
		server.getPlayerList().broadcastSystemMessage(headline, false);
		server.getPlayerList().broadcastSystemMessage(Component.literal("Final standings:")
			.withStyle(ChatFormatting.GOLD), false);
		for (Component line : run.standingsLines(true)) {
			server.getPlayerList().broadcastSystemMessage(line, false);
		}
		server.getPlayerList().broadcastSystemMessage(Component.literal(PLAY_AGAIN)
			.withStyle(ChatFormatting.GRAY), false);
		recordNews.forEach(Runnable::run);
		recordNews.clear();
		celebrate(result.winners());
		// Nobody won, so a time's-up bell rather than the win fanfare.
		playSound(names.isEmpty() ? SoundEvents.BELL_BLOCK : SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
		removeTaskListItems();
		run.showFinalStandings(server.getPlayerList().getPlayers());
		updatePresentation();
	}

	/** Fireworks for the match winners, and the match goes into everyone's stats. Solo matches aren't counted. */
	private void celebrate(List<UUID> winners) {
		fireworks.start(winners);
		if (participants.size() > 1) {
			Map<UUID, String> played = new HashMap<>();
			for (UUID id : participants) {
				played.put(id, playerNames.getOrDefault(id, "?"));
			}
			stats().matchFinished(config.mode(), played, winners);
		}
	}

	/**
	 * Saves best runs: the finish time of whoever finished a Gauntlet, or everyone's Time Attack score.
	 * Solo matches aren't counted.
	 */
	private void recordRuns(GauntletRun.Result result) {
		recordNews.clear();
		RecordCategory category = RecordCategory.of(config);
		if (category == null || participants.size() < 2) {
			return;
		}
		for (UUID id : run.timeAttack() ? List.copyOf(participants) : result.timeUp() ? List.<UUID>of() : result.winners()) {
			long value = run.timeAttack() ? run.points(id) : run.finishTicks(id);
			if (value <= 0) {
				continue;
			}
			String name = playerNames.getOrDefault(id, "?");
			PlayerStats.Outcome outcome = stats().runFinished(category, id, name, value);
			if (outcome.serverRecord()) {
				String before = outcome.previous() == null ? "" : " (was " + category.show(outcome.previous().value())
					+ " by " + outcome.previous().name() + ")";
				Component news = Component.literal("NEW RECORD! ").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
					.append(Component.literal(name + ": " + category.show(value) + before + " - " + category.label())
						.withStyle(style -> style.withBold(false).withColor(ChatFormatting.YELLOW)));
				recordNews.add(() -> server.getPlayerList().broadcastSystemMessage(news, false));
			} else if (outcome.personalBest()) {
				Component news = Component.literal("New personal best: " + category.show(value) + "!")
					.withStyle(ChatFormatting.GREEN);
				recordNews.add(() -> {
					ServerPlayer player = server.getPlayerList().getPlayer(id);
					if (player != null) player.sendSystemMessage(news);
				});
			}
		}
	}

	private PlayerStats stats() {
		return server.overworld().getDataStorage().computeIfAbsent(PlayerStats.TYPE);
	}

	/** The pages of the stats book for this player. */
	public List<Component> statsPages(ServerPlayer player) {
		return StatsBook.pages(stats(), player.getUUID());
	}

	/** Opens the list of players to watch. Returns why not, or null when it opened. */
	public String openSpectatorMenu(ServerPlayer player) {
		String refusal = watchRefusal(player);
		if (refusal != null) {
			return refusal;
		}
		List<SpectatorMenu.Target> targets = watchable().stream().map(target -> run != null
			? new SpectatorMenu.Target(target.getGameProfile().name(), run.place(target.getUUID()),
				run.scoreText(target.getUUID()))
			: new SpectatorMenu.Target(target.getGameProfile().name(), roundPlace(target.getUUID()),
				String.valueOf(score(target.getUUID())))).toList();
		SpectatorMenu.open(player, targets);
		return null;
	}

	/** Moves a spectator next to a match player. Returns why not, or null when they moved. */
	public String watch(ServerPlayer player, String name) {
		String refusal = watchRefusal(player);
		if (refusal != null) {
			return refusal;
		}
		for (ServerPlayer target : watchable()) {
			if (target.getGameProfile().name().equalsIgnoreCase(name)) {
				// Leave anyone they are looking through the eyes of, or the camera would stay there.
				player.setCamera(player);
				// Three blocks behind and a little above, looking the same way.
				double yaw = Math.toRadians(target.getYRot());
				player.teleportTo(target.level(), target.getX() + Math.sin(yaw) * 3, target.getY() + 1.5,
					target.getZ() - Math.cos(yaw) * 3, Set.of(), target.getYRot(), 15.0f, true);
				return null;
			}
		}
		return name + " isn't playing in this match.";
	}

	public List<String> watchableNames() {
		return watchable().stream().map(player -> player.getGameProfile().name()).toList();
	}

	/** Only spectators may jump around: match players would get free teleports. */
	private String watchRefusal(ServerPlayer player) {
		if (!arena.isSpectator(player)) {
			return "Only spectators can do this, during a match.";
		}
		if (!arena.isInArena(player) || watchable().isEmpty()) {
			return "There is nobody to watch yet.";
		}
		return null;
	}

	/** Match players in the arena, best placed first. */
	private List<ServerPlayer> watchable() {
		java.util.function.ToIntFunction<ServerPlayer> place = player -> run != null ? run.place(player.getUUID())
			: roundPlace(player.getUUID());
		return activePlayers().stream().filter(arena::isInArena)
			.sorted(java.util.Comparator.comparingInt(place)
				.thenComparing(player -> player.getGameProfile().name())).toList();
	}

	/** A player's place in Minute Rush: 1 + the players with more points. */
	private int roundPlace(UUID player) {
		return 1 + (int) participants.stream().filter(other -> score(other) > score(player)).count();
	}

	private void clearRun() {
		recordNews.clear();
		if (reveal != null) {
			reveal = null;
			arena.release();
		}
		if (run != null) {
			removeTaskListItems();
			run.clear(server.getPlayerList().getPlayers());
			run = null;
		}
	}

	/** Whether the game decides what a death costs this player: match participants and category testers. */
	public boolean involvesPlayer(ServerPlayer player) {
		return isMatchInProgress() && isParticipant(player) || isCategoryTest(player);
	}

	/**
	 * Whether this death keeps the player's items and XP: only a death while trying to do a death, kill, damage or
	 * player task, by that task's cause or a similar one ({@link com.edwinc125.minuterush.task.DeathRelevance}). In
	 * Minute Rush that covers the round and the grace period after it; in Gauntlet, the player's current task.
	 */
	public boolean keepsInventoryOnDeath(ServerPlayer player, List<String> causes) {
		if (!involvesPlayer(player)) {
			return false;
		}
		if (state == MatchState.RUN_ACTIVE && run != null && !isCategoryTest(player)) {
			return run.protectsDeath(player.getUUID(), causes);
		}
		return arena.keepInventoryActive()
			&& com.edwinc125.minuterush.task.DeathRelevance.protects(protectedTaskId, causes);
	}

	public void playerDied(ServerPlayer player) {
		if (state == MatchState.ROUND_ACTIVE && isDeathTask()) {
			protectDeathsFor(currentTaskId);
		}
	}

	/**
	 * Opens (or extends) the keep-inventory window for a task: until the grace period after the last call, deaths
	 * whose cause fits this task keep the player's items (see {@link com.edwinc125.minuterush.task.DeathRelevance}).
	 */
	private void protectDeathsFor(String taskId) {
		protectedTaskId = taskId;
		arena.enableKeepInventory(config.keepInventoryGraceSeconds());
	}

	private String testTaskId() {
		return testSelections.isEmpty() ? null : testSelections.get(testIndex).id();
	}

	private boolean isDeathTask() {
		return isDeathTaskId(currentTaskId);
	}

	/** Tasks during which dying is part of the job or a real risk: death, kill and take-damage tasks. */
	static boolean isDeathTaskId(String id) {
		return id != null && (id.startsWith("kill-") || id.endsWith("-damage") || id.equals("fall-damage")
			|| id.startsWith("death-"));
	}

	/**
	 * During any task that involves another player, everyone glows so they can find each other, and
	 * keepInventory stays on (until the grace period after the round) so PvP deaths don't cost items.
	 */
	private void updatePlayerInteractionGlow() {
		if (!com.edwinc125.minuterush.task.TaskFactory.isPlayerTask(currentTaskId)) {
			clearPlayerInteractionGlow();
			return;
		}
		protectDeathsFor(currentTaskId);
		for (ServerPlayer player : activePlayers()) {
			// Use the glowing tag, not the Glowing effect, so the player's own effects (e.g. a glowing
			// potion or spectral arrow) are never overwritten or removed. Players who already had the
			// tag from elsewhere are left alone and not tracked.
			if (!player.hasGlowingTag()) {
				player.setGlowingTag(true);
				glowTagged.add(player.getUUID());
			}
		}
	}

	/** Removes only the glowing tag this game set; players who are offline are cleared when they rejoin. */
	private void clearPlayerInteractionGlow() {
		if (glowTagged.isEmpty()) {
			return;
		}
		glowTagged.removeIf(id -> {
			if (id.equals(streakGlowing)) {
				return true; // Keeps glowing for the streak.
			}
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) {
				return false;
			}
			player.setGlowingTag(false);
			return true;
		});
	}

	/**
	 * Whether the start countdown can begin: everyone online has been in the arena, with the terrain around them
	 * sent, for a second, and the server has run steadily for that second, so the freeze from arriving is over. Gives up waiting after
	 * {@link #MAX_ARRIVAL_WAIT_TICKS}.
	 */
	private boolean arrivalSettled() {
		if (++arrivalWaitTicks >= MAX_ARRIVAL_WAIT_TICKS) {
			return true;
		}
		arrivedTicks = arena.arrivalsSettled() ? arrivedTicks + 1 : 0;
		return arrivedTicks >= ARRIVAL_STEADY_TICKS && tickPacer.steadyTicks() >= ARRIVAL_STEADY_TICKS;
	}

	private void updateArrivalPresentation() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			bossbar.addPlayer(player);
		}
		bossbar.setVisible(true);
		bossbar.setColor(BossEvent.BossBarColor.BLUE);
		bossbar.setName(Component.literal("Loading arena...").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		bossbar.setProgress(1.0f);
	}

	private void updatePreparationPresentation() {
		// Everyone online sees the bossbar, including spectators who are not on the scoreboard.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			bossbar.addPlayer(player);
		}
		bossbar.setVisible(true);
		bossbar.setColor(BossEvent.BossBarColor.BLUE);
		announceLocation();
		String text;
		float progress;
		switch (arena.stage()) {
			case GENERATING_SEED -> {
				text = "Generating seed...";
				progress = 0.0f;
			}
			case SELECTING_LOCATION -> {
				text = "Selecting location (" + arena.candidatesSurveyed() + "/" + arena.candidatesNeeded() + ")";
				progress = arena.candidatesSurveyed() / (float) arena.candidatesNeeded();
			}
			case LOCATION_FOUND -> {
				text = "Location found!";
				progress = 1.0f;
			}
			default -> {
				text = "Generating terrain (" + arena.generatedChunks() + "/" + arena.totalChunks() + ")";
				progress = arena.totalChunks() == 0 ? 0.0f
					: Math.min(1.0f, arena.generatedChunks() / (float) arena.totalChunks());
			}
		}
		bossbar.setName(Component.literal(text).withStyle(arena.stage() == ArenaManager.Stage.LOCATION_FOUND
			? ChatFormatting.GREEN : ChatFormatting.YELLOW, ChatFormatting.BOLD));
		bossbar.setProgress(Math.max(0.0f, Math.min(1.0f, progress)));
	}

	/**
	 * Tells everyone the chosen location's score once it is picked; operators also get the breakdown and the
	 * coordinates.
	 */
	private void announceLocation() {
		ArenaCandidate location = arena.takeLocationAnnouncement();
		if (location == null) {
			return;
		}
		ArenaCandidateScore score = location.score();
		Component summary = Component.literal("Location found! ").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
			.append(Component.literal("Score: ").withStyle(style -> style.withBold(false)
				.withColor(ChatFormatting.GRAY)))
			.append(Component.literal(Math.round(score.score()) + "/100").withStyle(style -> style.withBold(true)
				.withColor(scoreColor(score.score()))));
		Component breakdown = Component.literal("Score breakdown: ").withStyle(ChatFormatting.GRAY)
			.append(breakdownPart("biomes", score.biomeDiversity() + "", score.biomePoints()))
			.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY))
			.append(breakdownPart("structures", score.structureCount() + "", score.structurePoints()))
			.append(Component.literal(", ").withStyle(ChatFormatting.DARK_GRAY))
			.append(breakdownPart("land", Math.round(score.landRatio() * 100) + "%", score.landPoints()))
			.append(Component.literal(" at " + location.center().getX() + ", " + location.center().getZ())
				.withStyle(ChatFormatting.DARK_GRAY));
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.sendSystemMessage(summary);
			if (server.getPlayerList().isOp(player.nameAndId())) {
				player.sendSystemMessage(breakdown);
			}
		}
	}

	private static Component breakdownPart(String label, String value, double points) {
		return Component.literal(label + " " + value + " ").withStyle(ChatFormatting.GRAY)
			.append(Component.literal("(" + Math.round(points) + "/" + Math.round(ArenaCandidateScore.PART_POINTS) + ")")
				.withStyle(ChatFormatting.AQUA));
	}

	private static ChatFormatting scoreColor(double score) {
		if (score >= 75) return ChatFormatting.GREEN;
		if (score >= ArenaCandidateScore.LOW_SCORE_CUTOFF) return ChatFormatting.YELLOW;
		return ChatFormatting.RED;
	}

	public boolean handleLobbyItemUse(ServerPlayer player, net.minecraft.world.InteractionHand hand) {
		if (state != MatchState.IDLE) {
			return false;
		}
		LobbyItems.Action action = LobbyItems.action(player.getItemInHand(hand));
		if (action == LobbyItems.Action.NONE) {
			return false;
		}
		if (action == LobbyItems.Action.CONFIG) {
			com.edwinc125.minuterush.command.ConfigBook.open(player, config, isMatchInProgress());
			return true;
		}
		switch (action) {
			case READY -> {
				if (lobbySpectators.contains(player.getUUID())) return true;
				if (lobbyReady.add(player.getUUID())) {
					broadcastLobbyMessage(player.getGameProfile().name() + " is ready! ("
						+ readyLobbyCount() + "/" + lobbyPlayers().size() + ")");
					recalculateLobbyCountdown(false);
				}
			}
			case UNREADY -> {
				if (lobbyReady.remove(player.getUUID())) {
					broadcastLobbyMessage(player.getGameProfile().name() + " is no longer ready. ("
						+ readyLobbyCount() + "/" + lobbyPlayers().size() + ")");
					recalculateLobbyCountdown(true);
				}
			}
			case SPECTATE -> {
				lobbyReady.remove(player.getUUID());
				if (lobbySpectators.add(player.getUUID())) {
					broadcastLobbyMessage(player.getGameProfile().name() + " wants to sit this game out!");
					recalculateLobbyCountdown(false);
				}
			}
			case JOIN -> {
				if (lobbySpectators.remove(player.getUUID())) {
					lobbyReady.remove(player.getUUID());
					broadcastLobbyMessage(player.getGameProfile().name()
						+ " has changed their mind and wanted to join this game!");
					recalculateLobbyCountdown(false);
				}
			}
			default -> {
			}
		}
		LobbyItems.apply(player, lobbyReady.contains(player.getUUID()), lobbySpectators.contains(player.getUUID()));
		ScoreboardDisplay.refresh(server, this);
		playSound(player, SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 1.0f);
		return true;
	}

	public boolean isLobbySpectator(ServerPlayer player) {
		return state == MatchState.IDLE && lobbySpectators.contains(player.getUUID());
	}

	public boolean isLobby() {
		return state == MatchState.IDLE;
	}

	public List<String> lobbyPlayerNames() {
		return lobbyPlayers().stream().map(player -> player.getGameProfile().name()).toList();
	}

	public List<String> lobbySpectatorNames() {
		return lobbySpectatorPlayers().stream().map(player -> player.getGameProfile().name()).toList();
	}

	private void tickLobby() {
		refreshLobbyPlayers();
		removeDroppedLobbyItems();
		if (lobbyCountdownTicks > 0) {
			if (--lobbyCountdownTicks <= 0) {
				start();
				return;
			}
			updateLobbyPresentation();
		} else {
			bossbar.removeAllPlayers();
			bossbar.setVisible(false);
			ScoreboardDisplay.refresh(server, this);
		}
	}

	private void removeDroppedLobbyItems() {
		for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
			for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) {
				if (entity instanceof net.minecraft.world.entity.item.ItemEntity item
						&& LobbyItems.isControl(item.getItem())) {
					item.discard();
				}
			}
		}
	}

	private void updateLobbyPresentation() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			bossbar.addPlayer(player);
		}
		bossbar.setVisible(lobbyCountdownTicks > 0);
		bossbar.setName(Component.literal(LobbyCountdownPolicy.bossbarText(lobbyCountdownTicks))
			.withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
		bossbar.setProgress(Math.max(0.0f, Math.min(1.0f,
			lobbyCountdownTicks / (float) LobbyCountdownPolicy.INITIAL_TICKS)));
		ScoreboardDisplay.refresh(server, this);
	}

	private void recalculateLobbyCountdown(boolean readyRemoved) {
		int active = lobbyPlayers().size();
		int ready = readyLobbyCount();
		if (active == 0 || ready == 0) {
			lobbyCountdownTicks = 0;
			return;
		}
		if (lobbyCountdownTicks == 0) {
			lobbyCountdownTicks = LobbyCountdownPolicy.INITIAL_TICKS;
		}
		if (readyRemoved && ready < LobbyCountdownPolicy.requiredReady(active)) {
			lobbyCountdownTicks += LobbyCountdownPolicy.EXTENSION_TICKS;
		} else if (ready == active) {
			lobbyCountdownTicks = Math.min(lobbyCountdownTicks, LobbyCountdownPolicy.ALL_READY_TICKS);
		} else if (ready >= LobbyCountdownPolicy.requiredReady(active)) {
			lobbyCountdownTicks = Math.min(lobbyCountdownTicks, LobbyCountdownPolicy.MAJORITY_TICKS);
		}
		updateLobbyPresentation();
	}

	private int readyLobbyCount() {
		Set<UUID> active = lobbyPlayers().stream().map(ServerPlayer::getUUID).collect(java.util.stream.Collectors.toSet());
		return (int) lobbyReady.stream().filter(active::contains).count();
	}

	private void refreshLobbyPlayers() {
		if (state != MatchState.IDLE) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			// Survival players in the lobby go to adventure, so they can't place lobby items or break the lobby.
			// Creative and spectator are left alone (operators building), as is anyone running a category test.
			if (player.gameMode() == net.minecraft.world.level.GameType.SURVIVAL && !isCategoryTest(player)) {
				player.setGameMode(ArenaManager.LOBBY_GAME_MODE);
			}
			LobbyItems.apply(player, lobbyReady.contains(player.getUUID()), lobbySpectators.contains(player.getUUID()));
		}
		ScoreboardDisplay.refresh(server, this);
	}

	private void broadcastLobbyMessage(String message) {
		server.getPlayerList().broadcastSystemMessage(Component.literal(message), false);
	}

	private List<ServerPlayer> lobbyPlayers() {
		return server.getPlayerList().getPlayers().stream()
			.filter(player -> !lobbySpectators.contains(player.getUUID()))
			.toList();
	}

	private List<ServerPlayer> lobbySpectatorPlayers() {
		return server.getPlayerList().getPlayers().stream()
			.filter(player -> lobbySpectators.contains(player.getUUID()))
			.toList();
	}

	private java.util.Collection<ServerPlayer> activePlayers() {
		return server.getPlayerList().getPlayers().stream()
			.filter(player -> participants.contains(player.getUUID()))
			.toList();
	}
}
