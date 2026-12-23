package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.MultiActionDialog;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpectatorMenuTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void hasAButtonForEachPlayer() {
		MultiActionDialog dialog = (MultiActionDialog) SpectatorMenu.dialog(List.of(
			new SpectatorMenu.Target("Alex", 1, "4/10"), new SpectatorMenu.Target("Bo", 2, "2/10")));
		assertEquals(List.of("1. Alex  4/10", "2. Bo  2/10"),
			dialog.actions().stream().map(action -> action.button().label().getString()).toList());
		assertTrue(Dialog.DIRECT_CODEC.encodeStart(JsonOps.INSTANCE, dialog).getOrThrow().toString()
			.contains("/minute-rush spectate Alex"));
	}

	@Test
	void theQuickActionsMenuIsAValidDialog() throws Exception {
		try (var in = new InputStreamReader(getClass().getResourceAsStream("/data/minuterush/dialog/menu.json"))) {
			var ops = HolderLookup.Provider.create(Stream.empty()).createSerializationContext(JsonOps.INSTANCE);
			MultiActionDialog menu = (MultiActionDialog) Dialog.DIRECT_CODEC.parse(ops, JsonParser.parseReader(in))
				.getOrThrow();
			assertEquals(4, menu.actions().size());
		}
	}
}
