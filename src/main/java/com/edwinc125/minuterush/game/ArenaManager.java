package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.MinuteRushConfig;
import com.edwinc125.minuterush.task.TaskRequirements;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.levelgen.RandomState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.IdentityHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.server.level.ServerPlayer.RespawnConfig;

public final class ArenaManager {
	/** What arena preparation is doing now, shown in the boss bar. */
	public enum Stage {
		/** Building the new seed's noise and structure state, off the server thread. */
		GENERATING_SEED,
		/** Surveying candidate locations in the seed. */
		SELECTING_LOCATION,
		/** The best candidate was chosen and its match world is opening. */
		LOCATION_FOUND,
		/** Generating the chunks around the chosen location. */
		GENERATING_TERRAIN
	}

	private final MinecraftServer server;
	private final Map<UUID, BlockPos> frozenPositions = new HashMap<>();
	private final Map<UUID, BlockPos> pendingInitialPlacements = new HashMap<>();
	private final Map<UUID, GameType> originalGameModes = new HashMap<>();
	private final Set<UUID> spectators = new HashSet<>();
	private final List<ServerPlayer> participants = new ArrayList<>();
	private final List<BlockPos> preparedPositions = new ArrayList<>();
	private final AtomicInteger loadedChunks = new AtomicInteger();
	private final AtomicInteger failedChunks = new AtomicInteger();
	private final AtomicInteger preparationGeneration = new AtomicInteger();
	private static final Map<ServerLevel, Set<BlockPos>> TASK_BLOCKS = new IdentityHashMap<>();
	private static final int FREEZE_AMPLIFIER = 200;
	private static final int ARENA_CHUNK_WIDTH = 10;
	private static final int ARENA_CHUNK_DEPTH = 10;
	private static final int MAX_ARENA_CANDIDATES = ArenaCandidateScore.POOL_SIZE;
	private static final int MAX_CANDIDATE_SCANS_IN_FLIGHT = 2;
	private static final int MAX_CANDIDATE_ATTEMPTS = 50;
	/** How long "Location found" stays in the boss bar before terrain generation starts. */
	private static final int LOCATION_FOUND_TICKS = 20;
	/** Joining or rejoining players are moved to the arena after this many ticks, once their client has loaded. */
	private static final int ARRIVAL_DELAY_TICKS = 10;
	/** Chunk radius kept loaded around the arena centre, so generated chunks are not unloaded before players arrive. */
	private static final int ARENA_TICKET_RADIUS = Math.max(ARENA_CHUNK_WIDTH, ARENA_CHUNK_DEPTH) / 2;
	/**
	 * Most chunks of view distance generated around the arena before players arrive. Everything a player can see
	 * from the arena is generated up front, with progress in the boss bar; otherwise it all generates at once as
	 * players teleport in, which freezes the server just as the start countdown runs. Capped so a server with a
	 * very large view distance doesn't spend minutes preparing.
	 */
	private static final int MAX_PREGENERATED_VIEW_CHUNKS = 10;
	/** Where the arena's chunk tickets were added, so they can be taken off again; null when there are none. */
	private ChunkPos ticketCenter;
	private int loadingTicketRadius;
	private boolean preparing;
	private boolean ready;
	private int totalChunks;
	private int generatedChunks;
	private int centerX;
	private int centerZ;
	private long keepInventoryUntil;
	private boolean cleanupActive;
	private int cleanupDelayTicks;
	private boolean cleanupTeleported;
	private final List<ServerPlayer> cleanupPlayers = new ArrayList<>();
	private final ArenaCandidatePool<ArenaCandidate> candidatePool = new ArenaCandidatePool<>();
	private final Random candidateRandom = new Random();
	private int candidateAttempts;
	private boolean initialCandidateSelection;
	private boolean lowScoreReevaluationUsed;
	private boolean chunkLoadingStarted;
	private ArenaCandidate selectedCandidate;
	private String preparationFailure;
	private volatile ArenaSurvey<Holder<Biome>> survey;
	private int surveyRadius = 750;
	/** Terrain state of the seed new candidates are surveyed in; a new seed for each match. */
	private ArenaSurveyor surveyor;
	/** The dimension this match is played in, once a location has been chosen. */
	private MatchWorld matchWorld;
	private net.minecraft.world.Difficulty matchDifficulty = net.minecraft.world.Difficulty.EASY;
	private Stage stage = Stage.GENERATING_SEED;
	/** Ticks left showing "Location found" before chunk loading starts; 0 when none is pending. */
	private int chunkLoadDelay;
	/** Bumped whenever a seed request is superseded, so a stale seed is ignored when it arrives. */
	private int seedRequest;
	/** A location was just chosen and not yet announced; see {@link #takeLocationAnnouncement()}. */
	private ArenaCandidate locationToAnnounce;
	/** Participants waiting to be moved into the arena, one per tick, so arrivals don't all land on one tick. */
	private final java.util.ArrayDeque<UUID> placementQueue = new java.util.ArrayDeque<>();
	/** Where each participant starts in the arena; also where a participant who ends up outside it is sent back. */
	private final Map<UUID, BlockPos> assignedPositions = new HashMap<>();
	/** Players who joined or rejoined mid-match and still need moving into the arena, with ticks left to wait. */
	private final Map<UUID, Integer> pendingArrivals = new HashMap<>();

	public ArenaManager(MinecraftServer server) {
		this.server = server;
	}

	public boolean preparing() {
		return preparing;
	}

	public boolean ready() {
		return ready;
	}

	public int generatedChunks() {
		return loadedChunks.get();
	}

	public Stage stage() {
		return stage;
	}

	/** Candidate locations surveyed and kept so far, out of {@link #candidatesNeeded()}. */
	public int candidatesSurveyed() {
		return Math.min(candidatePool.size(), MAX_ARENA_CANDIDATES);
	}

	public int candidatesNeeded() {
		return MAX_ARENA_CANDIDATES;
	}

	/** The location chosen since the last call, to announce once, or null. */
	ArenaCandidate takeLocationAnnouncement() {
		ArenaCandidate candidate = locationToAnnounce;
		locationToAnnounce = null;
		return candidate;
	}

	public int totalChunks() {
		return totalChunks;
	}

	public String preparationFailure() {
		return preparationFailure;
	}

	public void beginPreparation(List<ServerPlayer> players, MinuteRushConfig config) {
		beginPreparation(players, List.of(), config);
	}

	public void beginPreparation(List<ServerPlayer> players, List<ServerPlayer> spectatorPlayers,
			MinuteRushConfig config) {
		resetPreparation();
		preparationFailure = null;
		initialCandidateSelection = true;
		lowScoreReevaluationUsed = false;
		chunkLoadingStarted = false;
		candidateAttempts = 0;
		surveyRadius = config.maxBorderSize() / 2;
		participants.addAll(players);
		for (ServerPlayer spectator : spectatorPlayers) {
			originalGameModes.putIfAbsent(spectator.getUUID(), spectator.gameMode());
			spectators.add(spectator.getUUID());
			spectator.setGameMode(GameType.SPECTATOR);
		}
		LobbyReturns returns = lobbyReturns();
		for (ServerPlayer player : players) {
			returns.add(player.getUUID(), LOBBY_GAME_MODE);
		}
		for (ServerPlayer spectator : spectatorPlayers) {
			returns.add(spectator.getUUID(), originalGameModes.getOrDefault(spectator.getUUID(), LOBBY_GAME_MODE));
		}
		totalChunks = pregeneratedChunkCount();
		loadedChunks.set(0);
		failedChunks.set(0);
		preparing = true;
		ready = false;
		// Only once preparing is set: a seed that finishes at once runs its callback right here, and that callback
		// drops the seed when nothing is being prepared.
		requestSeed();
		// Players wait in the lobby, free to move, while the arena is prepared; they are frozen only once placed.
	}

	/**
	 * Builds the survey state for a new random seed on a background thread (building the noise for a seed takes
	 * long enough to cause a hitch on the server thread), then starts surveying candidates in it.
	 */
	private void requestSeed() {
		surveyor = null;
		stage = Stage.GENERATING_SEED;
		int request = ++seedRequest;
		long seed = candidateRandom.nextLong();
		CompletableFuture.supplyAsync(() -> ArenaSurveyor.forSeed(server, seed), Util.backgroundExecutor())
			.whenComplete((next, error) -> server.execute(() -> {
				if (request != seedRequest || !preparing) {
					return;
				}
				if (error != null || next == null) {
					com.mojang.logging.LogUtils.getLogger().error("Minute Rush could not build the match seed", error);
					preparationFailure = "Arena selection failed: the match seed could not be generated.";
					preparing = false;
					return;
				}
				surveyor = next;
				stage = Stage.SELECTING_LOCATION;
				maintainCandidatePool();
			}));
	}

	/**
	 * The level the match is played in: the match world once one is open, otherwise the overworld (the lobby).
	 */
	public ServerLevel matchLevel() {
		return matchWorld != null ? matchWorld.level() : server.overworld();
	}

	private LobbyReturns lobbyReturns() {
		return server.overworld().getDataStorage().computeIfAbsent(LobbyReturns.TYPE);
	}

	private boolean inCurrentMatch(UUID player) {
		return (preparing || ready) && (spectators.contains(player)
			|| participants.stream().anyMatch(participant -> participant.getUUID().equals(player)));
	}

	/** Players' game mode in the lobby: adventure, so lobby items and the lobby itself can't be built on. */
	public static final GameType LOBBY_GAME_MODE = GameType.ADVENTURE;

	public static void registerTaskBlock(ServerLevel level, BlockPos position) {
		TASK_BLOCKS.computeIfAbsent(level, ignored -> new HashSet<>()).add(position.immutable());
	}

	public void clearTaskBlocks() {
		ServerLevel level = matchLevel();
		Set<BlockPos> positions = TASK_BLOCKS.remove(level);
		if (positions == null) {
			return;
		}
		for (BlockPos position : positions) {
			level.setBlock(position, Blocks.AIR.defaultBlockState(), 3);
		}
	}

	public void tickPreparation() {
		if (!preparing) {
			return;
		}
		if (surveyor == null && initialCandidateSelection) {
			return; // The seed is still being generated.
		}
		maintainCandidatePool();
		if (chunkLoadDelay > 0) {
			if (--chunkLoadDelay == 0) {
				startChunkLoading(matchWorld.level());
			}
			return;
		}
		if (!chunkLoadingStarted) {
			boolean poolReady = initialCandidateSelection
				? candidatePool.size() == MAX_ARENA_CANDIDATES
				: candidatePool.size() > 0;
			if (poolReady) {
				selectBestCandidate();
			} else if (!initialCandidateSelection
					|| (candidatePool.inFlight() == 0 && candidateAttempts >= MAX_CANDIDATE_ATTEMPTS)) {
				preparationFailure = initialCandidateSelection
					? "Arena selection failed: could not find five unused locations with at least 50% land."
					: "Arena selection failed: none of the candidates could be prepared.";
				preparing = false;
			}
			return;
		}
		generatedChunks = loadedChunks.get();
		if (failedChunks.get() > 0) {
			restartPreparation();
			return;
		}
		if (loadedChunks.get() == totalChunks) {
			if (prepareParticipantPositions(matchLevel())) {
				preparing = false;
				ready = true;
			} else {
				restartPreparation();
			}
		}
	}

	private void maintainCandidatePool() {
		if (!preparing || !initialCandidateSelection || surveyor == null) {
			return;
		}
		if (!lowScoreReevaluationUsed && ArenaCandidateScore.shouldReevaluatePool(
				candidatePool.candidates().stream().map(ArenaCandidate::score).toList())) {
			candidatePool.discardCandidates();
			candidateAttempts = 0;
			lowScoreReevaluationUsed = true;
			// A new seed is free, so the redraw looks at a whole new world rather than more of the same one.
			requestSeed();
			return;
		}

		while (candidatePool.size() + candidatePool.inFlight() < MAX_ARENA_CANDIDATES
				&& candidatePool.inFlight() < MAX_CANDIDATE_SCANS_IN_FLIGHT
				&& candidateAttempts < MAX_CANDIDATE_ATTEMPTS) {
			BlockPos center = nextCandidateCenter();
			long key = packChunk(center.getX(), center.getZ());
			candidateAttempts++;
			if (!candidatePool.reserve(key)) {
				continue;
			}
			int generation = candidatePool.generation();
			surveyor.evaluate(center, surveyRadius).whenComplete((candidate, error) -> server.execute(() -> {
				if (!candidatePool.complete(generation, key, candidate)) {
					return;
				}
				if (error != null) {
					com.mojang.logging.LogUtils.getLogger().warn("Minute Rush arena candidate survey failed", error);
				}
				if (preparing) {
					maintainCandidatePool();
				}
			}));
		}
	}

	/**
	 * A random centre 3,000 to 30,000 blocks from the match world's origin. Keeping clear of the origin keeps the
	 * arena out of the middle of the world, where no strongholds generate.
	 */
	private BlockPos nextCandidateCenter() {
		int distance = 3_000 + candidateRandom.nextInt(27_001);
		double angle = candidateRandom.nextDouble() * Math.PI * 2.0;
		return new BlockPos(
			(int) Math.round(Math.cos(angle) * distance),
			80,
			(int) Math.round(Math.sin(angle) * distance));
	}

	private void selectBestCandidate() {
		if (candidatePool.size() == 0) {
			return;
		}
		selectedCandidate = candidatePool.removeBest(candidate -> candidate.score().score());
		BlockPos center = selectedCandidate.center();
		centerX = center.getX();
		centerZ = center.getZ();
		survey = selectedCandidate.survey();
		initialCandidateSelection = false;
		stage = Stage.LOCATION_FOUND;
		locationToAnnounce = selectedCandidate;
		loadedChunks.set(0);
		failedChunks.set(0);
		totalChunks = pregeneratedChunkCount();
		com.mojang.logging.LogUtils.getLogger().info(
			"Minute Rush selected arena at {},{} in seed {} (score {}, biomes {}, structures {}, land {}%)",
			centerX, centerZ, selectedCandidate.seed(), Math.round(selectedCandidate.score().score()),
			selectedCandidate.score().biomeDiversity(), selectedCandidate.score().structureCount(),
			Math.round(selectedCandidate.score().landRatio() * 100));
		if (matchWorld == null || matchWorld.seed() != selectedCandidate.seed()) {
			closeMatchWorld();
			try {
				matchWorld = MatchWorld.open(server, selectedCandidate.seed(), matchDifficulty);
			} catch (RuntimeException error) {
				com.mojang.logging.LogUtils.getLogger().error("Minute Rush could not create the match world", error);
				preparationFailure = "Arena selection failed: the match world could not be created.";
				preparing = false;
				return;
			}
		}
		// Chunk loading starts after a short pause, so players can read "Location found" in the boss bar.
		chunkLoadingStarted = true;
		chunkLoadDelay = LOCATION_FOUND_TICKS;
	}

	/**
	 * Whether a task's biome or village (see {@link TaskRequirements}) lies inside the current world border.
	 * Tasks with requirements are unavailable until the survey has finished.
	 */
	public boolean taskAvailable(String taskId) {
		if ("death-hard-warden".equals(taskId) || "death-hard-breeze".equals(taskId)) {
			ArenaSurvey<Holder<Biome>> current = survey;
			String structure = taskId.endsWith("warden") ? "ancient-city" : "trial-chambers";
			return current != null && current.hasStructureWithin(structure,
				(int) (matchLevel().getWorldBorder().getSize() / 2));
		}
		TaskRequirements.Requirement requirement = TaskRequirements.of(taskId);
		if (requirement == null) {
			return true;
		}
		ArenaSurvey<Holder<Biome>> current = survey;
		if (current == null) {
			return false;
		}
		int halfSize = (int) (matchLevel().getWorldBorder().getSize() / 2);
		return requirement.isMet(biome -> current.hasBiomeWithin(biome, halfSize), current.hasVillageWithin(halfSize));
	}

	/**
	 * Checks that depend on the moment, on top of {@link #taskAvailable}: round length and match time, time of day,
	 * and where the players are (nobody may already be on the block, in the dark or in the biome a task asks for,
	 * and a biome must be within sprinting reach of every player).
	 */
	public boolean taskPossibleNow(String taskId, java.util.Collection<ServerPlayer> players, MinuteRushConfig config,
			long matchTicks) {
		if (!com.edwinc125.minuterush.task.TaskTiming.fitsRound(taskId, config.roundDurationSeconds(), matchTicks)) {
			return false;
		}
		ServerLevel level = matchLevel();
		long ticksAhead = (config.interRoundBreakSeconds() + config.roundDurationSeconds()) * 20L;
		if (!com.edwinc125.minuterush.task.TaskTiming.fitsTimeOfDay(taskId, level.getOverworldClockTime(),
				level.isThundering(), ticksAhead)) {
			return false;
		}
		List<ServerPlayer> here = players.stream().filter(player -> player.level() == level).toList();
		java.util.function.Predicate<BlockState> stand = com.edwinc125.minuterush.task.StandCatalog.block(taskId);
		if (stand != null && here.stream().anyMatch(player ->
				com.edwinc125.minuterush.task.StandOnTask.standingOn(player, stand))) {
			return false;
		}
		if (taskId.equals("stand-in-darkness")
				&& here.stream().anyMatch(com.edwinc125.minuterush.task.DarknessTask::inDarkness)) {
			return false;
		}
		com.edwinc125.minuterush.task.BiomeCatalog.Entry biome = com.edwinc125.minuterush.task.BiomeCatalog.entry(taskId);
		if (biome != null) {
			return biomeReachable(biome, com.edwinc125.minuterush.task.BiomeCatalog.reach(taskId), here,
				config.roundDurationSeconds());
		}
		return true;
	}

	/**
	 * Whether a task can go in a Gauntlet list. Unlike {@link #taskPossibleNow}, the time of day and what players are
	 * standing on now don't matter here: the list is played over many minutes (see {@link GauntletRules#fitsClock}). Biome tasks are
	 * judged by how far players can travel in {@code secondsPerTask}.
	 */
	public boolean taskPossibleForRun(String taskId, java.util.Collection<ServerPlayer> players, int secondsPerTask) {
		com.edwinc125.minuterush.task.BiomeCatalog.Entry biome = com.edwinc125.minuterush.task.BiomeCatalog.entry(taskId);
		if (biome == null) {
			return true;
		}
		ServerLevel level = matchLevel();
		List<ServerPlayer> here = players.stream().filter(player -> player.level() == level).toList();
		return biomeReachable(biome, com.edwinc125.minuterush.task.BiomeCatalog.reach(taskId), here, secondsPerTask);
	}

	private boolean biomeReachable(com.edwinc125.minuterush.task.BiomeCatalog.Entry biome,
			com.edwinc125.minuterush.task.BiomeCatalog.Reach reach, List<ServerPlayer> players, int roundSeconds) {
		ArenaSurvey<Holder<Biome>> current = survey;
		if (current == null || players.isEmpty()) {
			return false;
		}
		ServerLevel level = matchLevel();
		int halfSize = (int) (level.getWorldBorder().getSize() / 2);
		double furthest = 0;
		for (ServerPlayer player : players) {
			if (biome.biome().test(level.getBiome(player.blockPosition()))) {
				return false;
			}
			furthest = Math.max(furthest, current.nearestBiomeFrom(biome.biome(), player.getX() - centerX,
				player.getZ() - centerZ, halfSize));
		}
		return com.edwinc125.minuterush.task.BiomeCatalog.fits(reach, furthest, roundSeconds);
	}

	public void placeParticipants(MinuteRushConfig config) {
		if (!ready) {
			return;
		}
		ServerLevel level = matchLevel();
		WorldBorder border = level.getWorldBorder();
		border.setCenter(centerX, centerZ);
		border.setSize(Math.min(config.maxBorderSize(),
			Math.max(ARENA_CHUNK_WIDTH, ARENA_CHUNK_DEPTH) * 16.0));
		border.setWarningTime(5);
		border.setWarningBlocks(5);
		for (int i = 0; i < participants.size(); i++) {
			ServerPlayer player = participants.get(i);
			BlockPos position = preparedPositions.size() > i ? preparedPositions.get(i) : null;
			if (position == null) {
				position = new BlockPos(centerX, 80, centerZ);
			}
			frozenPositions.put(player.getUUID(), position);
			assignedPositions.put(player.getUUID(), position);
			if (server.getPlayerList().getPlayer(player.getUUID()) == null) {
				pendingInitialPlacements.put(player.getUUID(), position);
			} else {
				placementQueue.add(player.getUUID());
			}
		}
		// Spectators have nothing to reset and arrive with the first participant.
		for (UUID spectatorId : spectators) {
			ServerPlayer spectator = server.getPlayerList().getPlayer(spectatorId);
			if (spectator != null) {
				sendSpectatorToArena(spectator);
			}
		}
		tickArrivals();
		// The match world's own clock starts at day (see MatchWorld), so the lobby's time is left alone.
	}

	private void placeParticipant(ServerPlayer player, BlockPos position) {
		ServerLevel level = matchLevel();
		resetForMatch(player);
		player.teleportTo(level, position.getX() + 0.5, position.getY(), position.getZ() + 0.5,
			Set.of(), player.getYRot(), player.getXRot(), true);
		player.setRespawnPosition(new RespawnConfig(
			LevelData.RespawnData.of(level.dimension(), position, 0.0f, 0.0f), true), true);
		player.setGameMode(GameType.SURVIVAL);
		if (frozenPositions.containsKey(player.getUUID())) {
			player.setDeltaMovement(0, 0, 0);
			player.setNoGravity(true);
			applyFreezeEffects(player);
		}
	}

	/**
	 * Moves waiting players into the arena: queued participants one per tick (each arrival resets the player and
	 * starts sending them a new dimension, which adds up with many players), and players who joined mid-match
	 * once their client has had a moment to load. Call every tick while a match runs.
	 */
	public void tickArrivals() {
		while (!placementQueue.isEmpty()) {
			UUID id = placementQueue.poll();
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			BlockPos position = frozenPositions.getOrDefault(id, assignedPositions.get(id));
			if (player != null && position != null) {
				placeParticipant(player, position);
				break;
			}
		}
		if (pendingArrivals.isEmpty() || !ready) {
			return;
		}
		pendingArrivals.replaceAll((id, ticks) -> ticks - 1);
		pendingArrivals.entrySet().removeIf(entry -> {
			if (entry.getValue() > 0) {
				return false;
			}
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player == null || player.level() == matchLevel()) {
				return true;
			}
			if (spectators.contains(entry.getKey())) {
				sendSpectatorToArena(player);
			} else {
				BlockPos position = assignedPositions.getOrDefault(entry.getKey(), arenaSpawn());
				player.teleportTo(matchLevel(), position.getX() + 0.5, position.getY(), position.getZ() + 0.5,
					Set.of(), player.getYRot(), player.getXRot(), true);
			}
			return true;
		});
	}

	/** Gives every participant the same start: empty inventory, full health and hunger, no effects. */
	private static void resetForMatch(ServerPlayer player) {
		player.getInventory().clearContent();
		player.inventoryMenu.getCraftSlots().clearContent();
		player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		player.resetFallDistance();
	}

	public void expandBorder(MinuteRushConfig config) {
		if (!ready || preparing) {
			return;
		}
		WorldBorder border = matchLevel().getWorldBorder();
		double target = Math.min(config.maxBorderSize(),
			border.getSize() + config.borderExpansionBlocksPerSecond() / 20.0);
		border.setSize(target);
	}

	public void freeze(List<ServerPlayer> players) {
		for (ServerPlayer player : players) {
			frozenPositions.putIfAbsent(player.getUUID(), player.blockPosition());
			player.setDeltaMovement(0, 0, 0);
			player.setNoGravity(true);
			applyFreezeEffects(player);
		}
	}

	public void holdFrozen() {
		ServerLevel level = matchLevel();
		for (ServerPlayer player : participants) {
			BlockPos position = frozenPositions.get(player.getUUID());
			// Players still queued for placement are in the lobby: don't pull them to arena coordinates there.
			if (position != null && player.level() == level) {
				player.teleportTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
				player.setDeltaMovement(0, 0, 0);
			}
			applyFreezeEffects(player);
		}
	}

	public void release() {
		for (ServerPlayer player : participants) {
			player.setNoGravity(false);
			clearFreezeEffects(player);
		}
		frozenPositions.clear();
	}

	/**
	 * A participant reconnected. Reconnecting creates a new ServerPlayer object, so swap out the stale
	 * one; otherwise placing, freezing and releasing would act on the disconnected object.
	 */
	public void rejoinParticipant(ServerPlayer player) {
		participants.removeIf(existing -> existing.getUUID().equals(player.getUUID()));
		participants.add(player);
		BlockPos pendingPosition = pendingInitialPlacements.remove(player.getUUID());
		if (pendingPosition != null) {
			placementQueue.add(player.getUUID());
			return;
		}
		if (placementQueue.contains(player.getUUID())) {
			return;
		}
		if (frozenPositions.containsKey(player.getUUID())) {
			// Still in the pre-game freeze; they may have been offline when players were placed.
			player.setNoGravity(true);
			applyFreezeEffects(player);
		} else {
			// The freeze may have ended while they were offline; don't leave them floating.
			player.setNoGravity(false);
			clearFreezeEffects(player);
		}
		if (ready && player.level() != matchLevel()) {
			// They came back outside the arena (e.g. in the lobby); send them back to their start position.
			pendingArrivals.put(player.getUUID(), ARRIVAL_DELAY_TICKS);
		}
	}

	public void addSpectator(ServerPlayer player) {
		originalGameModes.putIfAbsent(player.getUUID(), player.gameMode());
		spectators.add(player.getUUID());
		lobbyReturns().add(player.getUUID(), originalGameModes.get(player.getUUID()));
		player.setGameMode(GameType.SPECTATOR);
		if (ready) {
			// Moving a player to another dimension while they are still logging in can be lost, so wait a moment;
			// tickArrivals moves them, and checks they really ended up in the arena.
			pendingArrivals.put(player.getUUID(), ARRIVAL_DELAY_TICKS);
		}
		// Otherwise the arena is still generating; placeParticipants moves spectators once it is ready.
	}

	private BlockPos arenaSpawn() {
		return preparedPositions.isEmpty() ? new BlockPos(centerX, 80, centerZ) : preparedPositions.get(0);
	}

	private void sendSpectatorToArena(ServerPlayer player) {
		BlockPos spawn = arenaSpawn();
		// Cross-dimension teleport, in case the spectator logged in elsewhere (e.g. the Nether).
		player.teleportTo(matchLevel(), spawn.getX() + 0.5, spawn.getY() + 2, spawn.getZ() + 0.5,
			Set.of(), player.getYRot(), player.getXRot(), true);
	}

	/** Whether the player is in the match world right now. */
	public boolean isInArena(ServerPlayer player) {
		return ready && player.level() == matchLevel();
	}

	public boolean isSpectator(ServerPlayer player) {
		return spectators.contains(player.getUUID());
	}

	/**
	 * Keeps match players' items when they die, from now until {@code seconds} after the last call. This no longer
	 * changes the keepInventory game rule: each death is checked against {@link #keepInventoryActive()} (see
	 * {@link DeathProtection}).
	 */
	public void enableKeepInventory(int seconds) {
		keepInventoryUntil = Math.max(keepInventoryUntil, server.overworld().getGameTime() + seconds * 20L);
	}

	public boolean keepInventoryActive() {
		return keepInventoryUntil > 0 && server.overworld().getGameTime() < keepInventoryUntil;
	}

	/**
	 * Sets the match's Minecraft difficulty (issue #60). It belongs to the match world only, so the lobby stays on
	 * Peaceful during a match; before the match world exists the value is kept and applied when it opens.
	 */
	public void setGameDifficulty(net.minecraft.world.Difficulty difficulty) {
		matchDifficulty = difficulty;
		if (matchWorld != null) {
			matchWorld.setDifficulty(difficulty);
		}
	}

	/**
	 * Puts the lobby on Peaceful, so no mobs spawn there. Forced, so it applies even if an operator locked the
	 * difficulty; a hardcore world stays on Hard regardless (vanilla enforces that). Called at server start and
	 * after each match, which also covers a server that last ran a version that changed the server difficulty.
	 */
	public void enterLobbyDifficulty() {
		if (server.getWorldData().getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL) {
			server.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
		}
	}

	public void tickModifiers() {
		if (ready) {
			tickArrivals();
		}
		if (keepInventoryUntil > 0 && server.overworld().getGameTime() >= keepInventoryUntil) {
			keepInventoryUntil = 0;
		}
	}

	public boolean cleanupActive() {
		return cleanupActive;
	}

	public boolean tickCleanup() {
		if (!cleanupActive) {
			return true;
		}
		if (--cleanupDelayTicks > 0) {
			return false;
		}
		ServerLevel level = server.overworld();
		BlockPos lobby = server.getRespawnData().pos();
		RespawnConfig lobbyRespawn = new RespawnConfig(
			LevelData.RespawnData.of(level.dimension(), lobby, 0.0f, 0.0f), true);
		if (!cleanupTeleported) {
			for (ServerPlayer player : cleanupPlayers) {
				// Cross-dimension: from the match world back to the lobby in the overworld.
				player.teleportTo(level, lobby.getX() + 0.5, lobby.getY(), lobby.getZ() + 0.5,
					Set.of(), player.getYRot(), player.getXRot(), true);
			}
			cleanupTeleported = true;
			cleanupDelayTicks = 1;
			return false;
		}
		LobbyReturns returns = lobbyReturns();
		for (ServerPlayer player : cleanupPlayers) {
			returns.remove(player.getUUID());
			player.setRespawnPosition(lobbyRespawn, true);
			player.getInventory().clearContent();
			player.removeAllEffects();
			player.setNoGravity(false);
			player.setGameMode(spectators.contains(player.getUUID())
				? originalGameModes.getOrDefault(player.getUUID(), LOBBY_GAME_MODE)
				: LOBBY_GAME_MODE);
		}
		enterLobbyDifficulty();
		cleanupPlayers.clear();
		cleanupActive = false;
		cleanupTeleported = false;
		resetPreparation();
		return true;
	}

	public void restoreLobbyState() {
		if (cleanupActive) {
			return;
		}
		ServerLevel level = server.overworld();
		BlockPos lobby = server.getRespawnData().pos();
		RespawnConfig lobbyRespawn = new RespawnConfig(
			LevelData.RespawnData.of(level.dimension(), lobby, 0.0f, 0.0f), true);
		cleanupPlayers.clear();
		cleanupPlayers.addAll(server.getPlayerList().getPlayers());
		for (ServerPlayer player : cleanupPlayers) {
			player.setRespawnPosition(lobbyRespawn, true);
		}
		// Offline match players stay in LobbyReturns and are sent back when they reconnect.
		clearTaskBlocks();
		release();
		cleanupActive = true;
		cleanupTeleported = false;
		cleanupDelayTicks = 1;
	}

	/**
	 * A player who was offline when their last match ended reconnected, possibly after a server restart (the match
	 * world is gone, so vanilla puts them in the overworld at their arena coordinates). Give them the same lobby
	 * cleanup everyone else got. Players in the current match are left alone. Returns whether anything was done.
	 */
	public boolean returnToLobbyIfPending(ServerPlayer player) {
		if (inCurrentMatch(player.getUUID())) {
			return false;
		}
		GameType gameMode = lobbyReturns().remove(player.getUUID());
		if (gameMode == null) {
			return false;
		}
		ServerLevel level = server.overworld();
		BlockPos lobby = server.getRespawnData().pos();
		// Cross-dimension teleport, in case they left the match from the Nether or the End.
		player.teleportTo(level, lobby.getX() + 0.5, lobby.getY(), lobby.getZ() + 0.5,
			Set.of(), 0.0f, 0.0f, true);
		player.setRespawnPosition(new RespawnConfig(
			LevelData.RespawnData.of(level.dimension(), lobby, 0.0f, 0.0f), true), true);
		player.getInventory().clearContent();
		player.removeAllEffects();
		player.setNoGravity(false);
		player.setGameMode(gameMode);
		return true;
	}

	public void resetPreparation() {
		removeChunkTickets();
		closeMatchWorld();
		surveyor = null;
		survey = null;
		candidatePool.reset();
		selectedCandidate = null;
		preparing = false;
		ready = false;
		chunkLoadingStarted = false;
		preparationFailure = null;
		participants.clear();
		preparedPositions.clear();
		preparationGeneration.incrementAndGet();
		seedRequest++;
		stage = Stage.GENERATING_SEED;
		chunkLoadDelay = 0;
		locationToAnnounce = null;
		placementQueue.clear();
		assignedPositions.clear();
		pendingArrivals.clear();
		frozenPositions.clear();
		pendingInitialPlacements.clear();
		spectators.clear();
		originalGameModes.clear();
		generatedChunks = 0;
		totalChunks = 0;
		centerX = 0;
		centerZ = 0;
		keepInventoryUntil = 0;
	}

	private void closeMatchWorld() {
		if (matchWorld != null) {
			matchWorld.delete();
			matchWorld = null;
		}
	}

	private static void applyFreezeEffects(ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, FREEZE_AMPLIFIER,
			false, false, false));
	}

	private static void clearFreezeEffects(ServerPlayer player) {
		if (player.hasEffect(MobEffects.SLOWNESS)
				&& player.getEffect(MobEffects.SLOWNESS).getAmplifier() >= FREEZE_AMPLIFIER) {
			player.removeEffect(MobEffects.SLOWNESS);
		}
		if (player.hasEffect(MobEffects.JUMP_BOOST)
				&& player.getEffect(MobEffects.JUMP_BOOST).getAmplifier() >= FREEZE_AMPLIFIER) {
			player.removeEffect(MobEffects.JUMP_BOOST);
		}
	}

	private BlockPos safePosition(ServerLevel level, int index, int count) {
		double angle = count == 0 ? 0 : (Math.PI * 2.0 * index / count);
		int baseX = centerX + (int) Math.round(Math.cos(angle) * 8);
		int baseZ = centerZ + (int) Math.round(Math.sin(angle) * 8);
		for (int step = 0; step <= 2; step++) {
			int distance = step * 32;
			for (int xDirection : new int[] { -1, 0, 1 }) {
				for (int zDirection : new int[] { -1, 0, 1 }) {
					if (xDirection == 0 && zDirection == 0 && step != 0) {
						continue;
					}
					BlockPos candidate = surfacePosition(level,
						baseX + xDirection * distance, baseZ + zDirection * distance);
					if (candidate != null) {
						return candidate;
					}
				}
			}
			for (int offset = -step; offset <= step; offset++) {
				BlockPos candidate = surfacePosition(level, baseX + offset * 32, baseZ);
				if (candidate != null) {
					return candidate;
				}
				candidate = surfacePosition(level, baseX, baseZ + offset * 32);
				if (candidate != null) {
					return candidate;
				}
			}
		}
		return null;
	}

	private static BlockPos surfacePosition(ServerLevel level, int x, int z) {
		ChunkAccess chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
		if (chunk == null) {
			return null;
		}
		Heightmap heightmap = chunk.getHeightmaps().stream()
			.filter(entry -> entry.getKey() == Heightmap.Types.WORLD_SURFACE)
			.map(Map.Entry::getValue)
			.findFirst()
			.orElse(null);
		if (heightmap == null) {
			return null;
		}
		int y = heightmap.getFirstAvailable(x & 15, z & 15);
		if (y <= level.dimensionType().minY()) {
			return null;
		}
		BlockPos surface = new BlockPos(x, y - 1, z);
		BlockState state = level.getBlockState(surface);
		if (state.isAir()
				|| state.getFluidState().is(FluidTags.WATER)
				|| state.getFluidState().is(FluidTags.LAVA)
				|| !state.getFluidState().isEmpty()
				|| !state.isSolid()) {
			return null;
		}
		return surface.above();
	}

	private boolean prepareParticipantPositions(ServerLevel level) {
		preparedPositions.clear();
		for (int i = 0; i < participants.size(); i++) {
			BlockPos position = safePosition(level, i, participants.size());
			if (position == null) {
				preparedPositions.clear();
				return false;
			}
			preparedPositions.add(position);
		}
		return true;
	}

	private void restartPreparation() {
		removeChunkTickets();
		preparedPositions.clear();
		loadedChunks.set(0);
		failedChunks.set(0);
		preparationGeneration.incrementAndGet();
		selectedCandidate = null;
		survey = null;
		chunkLoadingStarted = false;
		chunkLoadDelay = 0;
		initialCandidateSelection = false;
		stage = Stage.SELECTING_LOCATION;
	}

	/** How far out from the arena centre chunks are generated before players arrive, in chunks. */
	private int pregenerationRadius() {
		int viewDistance = Math.max(2, Math.min(MAX_PREGENERATED_VIEW_CHUNKS, server.getPlayerList().getViewDistance()));
		return ARENA_TICKET_RADIUS + viewDistance;
	}

	private int pregeneratedChunkCount() {
		int side = pregenerationRadius() * 2 + 1;
		return side * side;
	}

	private void startChunkLoading(ServerLevel level) {
		int generation = preparationGeneration.get();
		chunkLoadingStarted = true;
		stage = Stage.GENERATING_TERRAIN;
		removeChunkTickets();
		ChunkPos center = new ChunkPos(centerX >> 4, centerZ >> 4);
		int radius = pregenerationRadius();
		totalChunks = pregeneratedChunkCount();
		// Keep the arena loaded from now on. Without a ticket, chunks generated early could unload again before
		// players arrive, and would have to be generated a second time just as everyone teleports in.
		level.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.FORCED,
			center, ARENA_TICKET_RADIUS);
		// The ring a player can see from the arena only needs to stay loaded, not ticking. The match world is never
		// saved, so a chunk that unloaded would be generated again from scratch on arrival.
		level.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PLAYER_LOADING,
			center, radius);
		ticketCenter = center;
		loadingTicketRadius = radius;
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				int chunkX = center.x() + x;
				int chunkZ = center.z() + z;
				CompletableFuture<ChunkResult<ChunkAccess>> future =
					level.getChunkSource().getChunkFuture(chunkX, chunkZ, ChunkStatus.FULL, true);
				future.thenAccept(result -> {
					if (preparationGeneration.get() != generation) {
						return;
					}
					if (result.isSuccess()) {
						loadedChunks.incrementAndGet();
					} else {
						failedChunks.incrementAndGet();
					}
				}).exceptionally(error -> {
					if (preparationGeneration.get() == generation) {
						failedChunks.incrementAndGet();
					}
					return null;
				});
			}
		}
	}

	private void removeChunkTickets() {
		if (ticketCenter != null && matchWorld != null) {
			ServerLevel level = matchWorld.level();
			level.getChunkSource().removeTicketWithRadius(net.minecraft.server.level.TicketType.FORCED,
				ticketCenter, ARENA_TICKET_RADIUS);
			level.getChunkSource().removeTicketWithRadius(net.minecraft.server.level.TicketType.PLAYER_LOADING,
				ticketCenter, loadingTicketRadius);
		}
		ticketCenter = null;
	}

	/**
	 * Whether every participant who is online has arrived in the arena and has been sent the terrain around them,
	 * so their loading screen can close. Until then the start countdown waits, so nobody spends it loading.
	 */
	public boolean arrivalsSettled() {
		if (!ready || !placementQueue.isEmpty()) {
			return false;
		}
		ServerLevel level = matchLevel();
		for (ServerPlayer participant : participants) {
			ServerPlayer player = server.getPlayerList().getPlayer(participant.getUUID());
			if (player == null) {
				continue; // Offline players are placed when they come back; nobody waits for them.
			}
			if (player.level() != level || !player.connection.hasClientLoaded() || !nearbyChunksSent(player, level)) {
				return false;
			}
		}
		return true;
	}

	/** Chunks around a player that must reach their client before they count as loaded in, as a radius. */
	private static final int ARRIVAL_CHUNK_RADIUS = 2;

	/** Whether the chunks right around {@code player} are loaded on the server and have been sent to them. */
	private static boolean nearbyChunksSent(ServerPlayer player, ServerLevel level) {
		ChunkPos center = player.chunkPosition();
		for (int x = -ARRIVAL_CHUNK_RADIUS; x <= ARRIVAL_CHUNK_RADIUS; x++) {
			for (int z = -ARRIVAL_CHUNK_RADIUS; z <= ARRIVAL_CHUNK_RADIUS; z++) {
				int chunkX = center.x() + x;
				int chunkZ = center.z() + z;
				if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null
						|| player.connection.chunkSender.isPending(ChunkPos.pack(chunkX, chunkZ))) {
					return false;
				}
			}
		}
		return true;
	}

	private static long packChunk(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	private static int unpackX(long packed) {
		return (int) (packed >> 32);
	}

	private static int unpackZ(long packed) {
		return (int) packed;
	}
}
