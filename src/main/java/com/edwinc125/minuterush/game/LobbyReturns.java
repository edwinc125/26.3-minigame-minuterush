package com.edwinc125.minuterush.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Everyone who was in a match, with the game mode they go back to in the lobby. Saved with the world, so players
 * who were in the match world when the server stopped (the match world is not saved) are still sent back to the
 * lobby when they next join. An entry is removed once that player has been returned.
 */
final class LobbyReturns extends SavedData {
	static final Codec<LobbyReturns> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, GameType.CODEC).fieldOf("players")
			.forGetter(returns -> Map.copyOf(returns.players))
	).apply(instance, LobbyReturns::new));
	static final SavedDataType<LobbyReturns> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath("minuterush", "lobby_returns"), LobbyReturns::new, CODEC,
		DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, GameType> players;

	LobbyReturns() {
		this(Map.of());
	}

	private LobbyReturns(Map<UUID, GameType> players) {
		this.players = new HashMap<>(players);
	}

	/** Records a match player; an existing entry keeps its game mode. */
	void add(UUID player, GameType lobbyGameMode) {
		if (players.putIfAbsent(player, lobbyGameMode) == null) {
			setDirty();
		}
	}

	boolean contains(UUID player) {
		return players.containsKey(player);
	}

	/** Removes and returns the player's lobby game mode, or null if they have no entry. */
	GameType remove(UUID player) {
		GameType gameMode = players.remove(player);
		if (gameMode != null) {
			setDirty();
		}
		return gameMode;
	}
}
