package com.edwinc125.minuterush.game;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.network.protocol.game.ClientboundResetScorePacket;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * A sidebar that is different for each player, for modes where everyone is on their own task. The vanilla scoreboard
 * is shared by everyone, so this objective exists only on each player's client: it is sent to them alone and never
 * added to the server's scoreboard. Only lines that changed are resent.
 */
final class PersonalSidebar {
	private static final String OBJECTIVE = "minute_rush_own";

	private record Shown(Component title, List<Component> lines) {}

	private final Map<UUID, Shown> shown = new HashMap<>();

	void show(ServerPlayer player, Component title, List<Component> lines) {
		List<Component> capped = lines.size() > GauntletRules.MAX_SIDEBAR_LINES
			? lines.subList(0, GauntletRules.MAX_SIDEBAR_LINES) : lines;
		Shown old = shown.get(player.getUUID());
		Objective objective = objective(title);
		if (old != null && !old.title().equals(title)) {
			// Re-add it rather than rename it: some clients only read the title when the objective is added.
			player.connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_REMOVE));
			old = null;
		}
		if (old == null) {
			player.connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD));
			player.connection.send(new ClientboundSetDisplayObjectivePacket(DisplaySlot.SIDEBAR, objective));
		}
		for (int i = 0; i < capped.size(); i++) {
			if (old == null || i >= old.lines().size() || !old.lines().get(i).equals(capped.get(i))) {
				// A fixed score per line keeps the order: line 0 is at the top.
				player.connection.send(new ClientboundSetScorePacket(owner(i), OBJECTIVE,
					GauntletRules.MAX_SIDEBAR_LINES - i, Optional.of(capped.get(i)), Optional.of(BlankFormat.INSTANCE)));
			}
		}
		if (old != null) {
			for (int i = capped.size(); i < old.lines().size(); i++) {
				player.connection.send(new ClientboundResetScorePacket(owner(i), OBJECTIVE));
			}
		}
		shown.put(player.getUUID(), new Shown(title, List.copyOf(capped)));
	}

	/** Removes the sidebar from the player's screen. */
	void hide(ServerPlayer player) {
		if (shown.remove(player.getUUID()) != null) {
			player.connection.send(new ClientboundSetObjectivePacket(objective(Component.empty()),
				ClientboundSetObjectivePacket.METHOD_REMOVE));
		}
	}

	/** Forgets what a player was shown, e.g. after they disconnect: their client starts with no sidebar. */
	void forget(UUID player) {
		shown.remove(player);
	}

	private static Objective objective(Component title) {
		return new Objective(new Scoreboard(), OBJECTIVE, ObjectiveCriteria.DUMMY, title,
			ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
	}

	/** Line owners sort after the score; they are never shown because every line has a display name. */
	private static String owner(int line) {
		return String.format("mr%02d", line);
	}
}
