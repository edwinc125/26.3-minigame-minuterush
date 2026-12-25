package com.edwinc125.minuterush.game;

import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ScoreboardDisplay {
	private static final String OBJECTIVE = "minute_rush";

	private ScoreboardDisplay() {}

	public static void refresh(MinecraftServer server, MinuteRushGame game) {
		ServerScoreboard scoreboard = server.getScoreboard();
		if (!game.isLobby()) {
			// During a match each player has their own sidebar (see PersonalSidebar); this shared one is for the lobby.
			clear(server);
			game.showMatchSidebars();
			return;
		}
		game.hideMatchSidebars();
		Component title = title(game.config().mode());
		Objective objective = scoreboard.getObjective(OBJECTIVE);
		if (objective != null && !objective.getDisplayName().equals(title)) {
			// Rebuild it rather than rename it: some clients (e.g. sidebar-restyling mods) only read the title when the
			// objective is added, so a renamed one kept showing the last mode's name. Every score is set again below.
			scoreboard.removeObjective(objective);
			objective = null;
		}
		if (objective == null) {
			objective = scoreboard.addObjective(OBJECTIVE, ObjectiveCriteria.DUMMY, title,
				ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE); // The scores only order the lines.
			scoreboard.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
		}
		refreshLobby(scoreboard, objective, game);
	}

	/** The sidebar header: just the mode's name, e.g. "MINUTE RUSH" or "GAUNTLET". */
	static Component title(com.edwinc125.minuterush.config.GameMode mode) {
		return Component.literal(mode.displayName().toUpperCase(java.util.Locale.ROOT))
			.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	private static void refreshLobby(ServerScoreboard scoreboard, Objective objective, MinuteRushGame game) {
		Set<String> listedNames = new HashSet<>();
		List<String> entries = lobbySettingEntries(game.config());
		entries.add("§aPlayers:");
		entries.addAll(game.lobbyPlayerNames().stream().map(name -> "§f" + name).toList());
		entries.add("§eSpectators:");
		entries.addAll(game.lobbySpectatorNames().stream().map(name -> "§7" + name).toList());
		listedNames.addAll(entries);

		List<String> owners = scoreboard.listPlayerScores(objective).stream()
			.map(entry -> entry.owner()).toList();
		for (String owner : entriesToReset(owners, listedNames)) {
			scoreboard.resetSinglePlayerScore(ScoreHolder.forNameOnly(owner), objective);
		}
		int score = entries.size();
		for (String entry : entries) {
			scoreboard.getOrCreatePlayerScore(ScoreHolder.forNameOnly(entry), objective).set(score--);
		}
	}

	/**
	 * The lobby sidebar's top lines: the mode's settings (the title already names the mode), then a blank line. Each
	 * line is a score holder, so the blank one is a lone colour code to keep it unique.
	 */
	static List<String> lobbySettingEntries(com.edwinc125.minuterush.config.MinuteRushConfig config) {
		List<String> entries = new ArrayList<>();
		for (String line : com.edwinc125.minuterush.command.ConfigBook.settingLines(config)) {
			int colon = line.indexOf(": ");
			entries.add("§7" + line.substring(0, colon + 2) + "§f" + line.substring(colon + 2));
		}
		entries.add("§r");
		return entries;
	}

	/** Sidebar entries to clear before redrawing: any line that is no longer listed, e.g. a changed setting. */
	static List<String> entriesToReset(Collection<String> owners, Set<String> listedNames) {
		List<String> reset = new ArrayList<>();
		for (String owner : owners) {
			if (!listedNames.contains(owner)) {
				reset.add(owner);
			}
		}
		return reset;
	}

	public static void clear(MinecraftServer server) {
		Objective objective = server.getScoreboard().getObjective(OBJECTIVE);
		if (objective != null) {
			server.getScoreboard().removeObjective(objective);
		}
	}
}
