package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.nio.file.Path;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LobbyReturnsTest {
	private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final UUID SPECTATOR = UUID.fromString("00000000-0000-0000-0000-000000000002");

	@Test
	void keepsTheFirstGameModeAndForgetsReturnedPlayers() {
		LobbyReturns returns = new LobbyReturns();
		returns.add(SPECTATOR, GameType.CREATIVE);
		returns.add(SPECTATOR, GameType.SPECTATOR);
		assertTrue(returns.isDirty());

		assertEquals(GameType.CREATIVE, returns.remove(SPECTATOR));
		assertNull(returns.remove(SPECTATOR));
		assertFalse(returns.contains(SPECTATOR));
	}

	@Test
	void entriesSurviveSerialization() {
		LobbyReturns returns = new LobbyReturns();
		returns.add(PLAYER, GameType.SURVIVAL);
		returns.add(SPECTATOR, GameType.ADVENTURE);

		var saved = LobbyReturns.CODEC.encodeStart(JsonOps.INSTANCE, returns).getOrThrow();
		LobbyReturns restored = LobbyReturns.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
		assertEquals(GameType.SURVIVAL, restored.remove(PLAYER));
		assertEquals(GameType.ADVENTURE, restored.remove(SPECTATOR));
	}

	@Test
	void entriesSurviveAServerRestart(@TempDir Path directory) {
		SharedConstants.tryDetectVersion();
		var registries = HolderLookup.Provider.create(Stream.empty());
		try (var storage = new SavedDataStorage(directory, DataFixers.getDataFixer(), registries)) {
			storage.computeIfAbsent(LobbyReturns.TYPE).add(PLAYER, GameType.SURVIVAL);
		}
		try (var storage = new SavedDataStorage(directory, DataFixers.getDataFixer(), registries)) {
			LobbyReturns restored = storage.computeIfAbsent(LobbyReturns.TYPE);
			assertTrue(restored.contains(PLAYER));
			assertFalse(restored.contains(SPECTATOR));
		}
	}
}
