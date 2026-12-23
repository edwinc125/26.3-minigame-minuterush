package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.GameMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The pages of {@code /minute-rush stats}: your own stats, the most wins, then the best runs. */
final class StatsBook {
	private static final int TOP_PLAYERS = 10;
	/** A record takes up to 6 lines with its label wrapped, and a page holds 14. */
	private static final int RECORDS_PER_PAGE = 2;

	private StatsBook() {}

	static List<Component> pages(PlayerStats stats, UUID viewer) {
		List<Component> pages = new ArrayList<>();
		pages.add(own(stats.of(viewer)));
		pages.add(mostWins(stats.mostWins(TOP_PLAYERS)));
		List<RecordCategory> categories = stats.categories();
		for (int from = 0; from < categories.size(); from += RECORDS_PER_PAGE) {
			MutableComponent page = heading("Records");
			for (RecordCategory category : categories.subList(from,
					Math.min(categories.size(), from + RECORDS_PER_PAGE))) {
				page.append(record(stats, category, viewer));
			}
			pages.add(page);
		}
		if (categories.isEmpty()) {
			pages.add(heading("Records").append(note("None yet. Finish a Gauntlet or a Time Attack to set one."
				+ " Solo runs don't count.")));
		}
		return pages;
	}

	private static Component own(PlayerStats.Entry entry) {
		MutableComponent page = heading("Your stats");
		for (GameMode mode : GameMode.values()) {
			int played = entry.played(mode);
			int won = entry.won(mode);
			page.append(Component.literal(mode.displayName() + "\n").withStyle(ChatFormatting.DARK_BLUE))
				.append(Component.literal(" " + won + (won == 1 ? " win" : " wins") + " in " + played + "\n"));
		}
		return page.append(note("\nSolo matches don't count here."));
	}

	private static Component mostWins(List<PlayerStats.Entry> best) {
		MutableComponent page = heading("Most wins");
		if (best.isEmpty()) {
			return page.append(note("Nobody has won a match yet."));
		}
		int place = 0;
		for (int i = 0; i < best.size(); i++) {
			// Players level on wins share a place.
			if (i == 0 || best.get(i).totalWins() != best.get(i - 1).totalWins()) {
				place = i + 1;
			}
			page.append(Component.literal(place + ". " + best.get(i).name() + " "))
				.append(Component.literal(best.get(i).totalWins() + "\n").withStyle(ChatFormatting.DARK_GREEN));
		}
		return page;
	}

	private static Component record(PlayerStats stats, RecordCategory category, UUID viewer) {
		PlayerStats.Best best = stats.record(category);
		MutableComponent text = Component.literal(category.label() + "\n").withStyle(ChatFormatting.DARK_BLUE)
			.append(Component.literal(best.name() + ": " + category.show(best.value()) + "\n")
				.withStyle(ChatFormatting.DARK_GREEN));
		Long own = stats.of(viewer).bests().get(category.id());
		if (own != null && !best.player().equals(viewer)) {
			text.append(Component.literal("You: " + category.show(own) + "\n").withStyle(ChatFormatting.BLACK));
		}
		return text.append("\n");
	}

	private static MutableComponent heading(String title) {
		return Component.empty().append(Component.literal(title + "\n\n").withStyle(ChatFormatting.BOLD));
	}

	private static Component note(String text) {
		return Component.literal(text).withStyle(ChatFormatting.DARK_GRAY);
	}
}
