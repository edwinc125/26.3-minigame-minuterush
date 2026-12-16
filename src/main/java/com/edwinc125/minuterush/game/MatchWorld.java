package com.edwinc125.minuterush.game;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.game.ClientboundChangeDifficultyPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.fantasy.RuntimeLevelHandle;

/**
 * The temporary dimension one match is played in: overworld terrain from the overworld's generator, under the
 * match's own seed. It is never saved, and is deleted when the match ends (or when the server stops). Game rules
 * start as a copy of the server's, and time of day and difficulty are the match level's own, so the lobby in the
 * real overworld is never changed by a match.
 */
public final class MatchWorld {
	private static final Set<ResourceKey<Level>> OPEN = ConcurrentHashMap.newKeySet();
	/** Morning, as "/time set day" sets it. */
	private static final int DAY_TIME = 1000;

	private final RuntimeLevelHandle handle;
	private final RuntimeLevelConfig config;
	private final long seed;

	private MatchWorld(RuntimeLevelHandle handle, RuntimeLevelConfig config, long seed) {
		this.handle = handle;
		this.config = config;
		this.seed = seed;
	}

	/** Whether {@code level} is a match world. Portals there are blocked (see EntityPortalMixin). */
	public static boolean isMatchLevel(Level level) {
		return OPEN.contains(level.dimension());
	}

	/** Opens a match world for {@code seed}. Server thread. */
	static MatchWorld open(MinecraftServer server, long seed, Difficulty difficulty) {
		RuntimeLevelConfig config = new RuntimeLevelConfig()
			.setDimensionType(BuiltinDimensionTypes.OVERWORLD)
			.setGenerator(server.overworld().getChunkSource().getGenerator())
			.setSeed(seed)
			.setDifficulty(difficulty)
			.setClockTime(WorldClocks.OVERWORLD, DAY_TIME);
		copyGameRules(server.getGameRules(), config);
		Identifier key = Identifier.fromNamespaceAndPath("minuterush", "match_" + Long.toHexString(seed));
		RuntimeLevelHandle handle = Fantasy.get(server).openTemporaryLevel(key, config);
		OPEN.add(handle.getRegistryKey());
		return new MatchWorld(handle, config, seed);
	}

	private static void copyGameRules(GameRules rules, RuntimeLevelConfig config) {
		rules.availableRules().forEach(rule -> copyGameRule(rules, rule, config));
	}

	private static <T> void copyGameRule(GameRules rules, GameRule<T> rule, RuntimeLevelConfig config) {
		config.setGameRule(rule, rules.get(rule));
	}

	long seed() {
		return seed;
	}

	ServerLevel level() {
		return handle.asLevel();
	}

	Difficulty difficulty() {
		return config.getDifficulty();
	}

	/** Changes the match level's difficulty and tells the players in it. */
	void setDifficulty(Difficulty difficulty) {
		if (config.getDifficulty() == difficulty) {
			return;
		}
		config.setDifficulty(difficulty);
		ServerLevel level = level();
		for (ServerPlayer player : level.players()) {
			player.connection.send(new ClientboundChangeDifficultyPacket(difficulty,
				level.getLevelData().isDifficultyLocked()));
		}
	}

	/** Deletes the level and its files; Fantasy moves anyone still inside to the server's respawn point. */
	void delete() {
		OPEN.remove(handle.getRegistryKey());
		handle.delete();
	}
}
