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
	private boolean originalKeepInventory;
	private boolean keepInventoryCaptured;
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
		keepInventoryCaptured = false;
		surveyor = ArenaSurveyor.forSeed(server, candidateRandom.nextLong());
		LobbyReturns returns = lobbyReturns();
		for (ServerPlayer player : players) {
			returns.add(player.getUUID(), GameType.SURVIVAL);
		}
		for (ServerPlayer spectator : spectatorPlayers) {
			returns.add(spectator.getUUID(), originalGameModes.getOrDefault(spectator.getUUID(), GameType.SURVIVAL));
		}
		totalChunks = ARENA_CHUNK_WIDTH * ARENA_CHUNK_DEPTH;
		loadedChunks.set(0);
		failedChunks.set(0);
		preparing = true;
		ready = false;
		freeze(players);
		maintainCandidatePool();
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
		maintainCandidatePool();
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
		if (!preparing || !initialCandidateSelection) {
			return;
		}
		if (!lowScoreReevaluationUsed && ArenaCandidateScore.shouldReevaluatePool(
				candidatePool.candidates().stream().map(ArenaCandidate::score).toList())) {
			candidatePool.discardCandidates();
			candidateAttempts = 0;
			lowScoreReevaluationUsed = true;
			// A new seed is free, so the redraw looks at a whole new world rather than more of the same one.
			surveyor = ArenaSurveyor.forSeed(server, candidateRandom.nextLong());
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
		loadedChunks.set(0);
		failedChunks.set(0);
		totalChunks = ARENA_CHUNK_WIDTH * ARENA_CHUNK_DEPTH;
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
		startChunkLoading(matchWorld.level());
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
			ServerPlayer online = server.getPlayerList().getPlayer(player.getUUID());
			if (online == null) {
				pendingInitialPlacements.put(player.getUUID(), position);
			} else {
				placeParticipant(online, position);
			}
		}
		for (UUID spectatorId : spectators) {
			ServerPlayer spectator = server.getPlayerList().getPlayer(spectatorId);
			if (spectator != null) {
				sendSpectatorToArena(spectator);
			}
		}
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
		for (ServerPlayer player : participants) {
			BlockPos position = frozenPositions.get(player.getUUID());
			if (position != null) {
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
			placeParticipant(player, pendingPosition);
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
	}

	public void addSpectator(ServerPlayer player) {
		originalGameModes.putIfAbsent(player.getUUID(), player.gameMode());
		spectators.add(player.getUUID());
		lobbyReturns().add(player.getUUID(), originalGameModes.get(player.getUUID()));
		player.setGameMode(GameType.SPECTATOR);
		if (ready) {
			sendSpectatorToArena(player);
		}
		// Otherwise the arena is still generating; placeParticipants moves spectators once it is ready.
	}

	private void sendSpectatorToArena(ServerPlayer player) {
		BlockPos spawn = preparedPositions.isEmpty() ? new BlockPos(centerX, 80, centerZ) : preparedPositions.get(0);
		// Cross-dimension teleport, in case the spectator logged in elsewhere (e.g. the Nether).
		player.teleportTo(matchLevel(), spawn.getX() + 0.5, spawn.getY() + 2, spawn.getZ() + 0.5,
			Set.of(), player.getYRot(), player.getXRot(), true);
	}

	public boolean isSpectator(ServerPlayer player) {
		return spectators.contains(player.getUUID());
	}

	public void enableKeepInventory(int seconds) {
		ServerLevel level = matchLevel();
		if (!keepInventoryCaptured) {
			originalKeepInventory = level.getGameRules()
				.get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY);
			keepInventoryCaptured = true;
		}
		level.getGameRules().set(
			net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, true, server);
		keepInventoryUntil = Math.max(keepInventoryUntil, server.overworld().getGameTime() + seconds * 20L);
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
		if (keepInventoryUntil > 0 && server.overworld().getGameTime() >= keepInventoryUntil) {
			restoreKeepInventory();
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
				? originalGameModes.getOrDefault(player.getUUID(), GameType.SURVIVAL)
				: GameType.SURVIVAL);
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
		keepInventoryCaptured = false;
	}

	private void restoreKeepInventory() {
		if (keepInventoryCaptured && matchWorld != null) {
			matchWorld.level().getGameRules().set(
				net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY,
				originalKeepInventory, server);
			keepInventoryCaptured = false;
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
		preparedPositions.clear();
		loadedChunks.set(0);
		failedChunks.set(0);
		preparationGeneration.incrementAndGet();
		selectedCandidate = null;
		survey = null;
		chunkLoadingStarted = false;
		initialCandidateSelection = false;
		freeze(participants);
		maintainCandidatePool();
	}

	private void startChunkLoading(ServerLevel level) {
		int generation = preparationGeneration.get();
		chunkLoadingStarted = true;
		int halfWidth = ARENA_CHUNK_WIDTH / 2;
		int halfDepth = ARENA_CHUNK_DEPTH / 2;
		for (int x = -halfWidth; x < ARENA_CHUNK_WIDTH - halfWidth; x++) {
			for (int z = -halfDepth; z < ARENA_CHUNK_DEPTH - halfDepth; z++) {
				int chunkX = (centerX >> 4) + x;
				int chunkZ = (centerZ >> 4) + z;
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
