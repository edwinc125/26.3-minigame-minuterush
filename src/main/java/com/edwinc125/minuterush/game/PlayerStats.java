package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.config.GameMode;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Every player's matches, wins and best runs, saved with the world. */
final class PlayerStats extends SavedData {
	private static final Codec<Map<String, Integer>> COUNTS = Codec.unboundedMap(Codec.STRING, Codec.INT);

	/** One player: matches played and won by mode id, and best runs by {@link RecordCategory#id()}. */
	record Entry(String name, Map<String, Integer> played, Map<String, Integer> won, Map<String, Long> bests) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("name").forGetter(Entry::name),
			COUNTS.optionalFieldOf("played", Map.of()).forGetter(Entry::played),
			COUNTS.optionalFieldOf("won", Map.of()).forGetter(Entry::won),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("bests", Map.of()).forGetter(Entry::bests)
		).apply(instance, Entry::new));

		int played(GameMode mode) {
			return played.getOrDefault(mode.id(), 0);
		}

		int won(GameMode mode) {
			return won.getOrDefault(mode.id(), 0);
		}

		int totalWins() {
			return won.values().stream().mapToInt(Integer::intValue).sum();
		}
	}

	/** A player's best run in a category. */
	record Best(UUID player, String name, long value) {}

	/**
	 * What a run improved.
	 *
	 * @param personalBest better than the player's own best, or their first run in the category
	 * @param previous     the server record it beat or fell short of; null when it is the category's first run
	 * @param serverRecord better than everyone's best, or the first run in the category
	 */
	record Outcome(boolean personalBest, boolean serverRecord, Best previous) {}

	static final Codec<PlayerStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.unboundedMap(UUIDUtil.STRING_CODEC, Entry.CODEC).fieldOf("players")
			.forGetter(stats -> Map.copyOf(stats.players))
	).apply(instance, PlayerStats::new));
	static final SavedDataType<PlayerStats> TYPE = new SavedDataType<>(
		Identifier.fromNamespaceAndPath("minuterush", "player_stats"), PlayerStats::new, CODEC,
		DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private final Map<UUID, Entry> players;

	PlayerStats() {
		this(Map.of());
	}

	private PlayerStats(Map<UUID, Entry> players) {
		this.players = new HashMap<>(players);
	}

	/** Counts a finished match for everyone in it. Call only for matches with at least two players. */
	void matchFinished(GameMode mode, Map<UUID, String> participants, Collection<UUID> winners) {
		participants.forEach((id, name) -> {
			Entry old = entry(id, name);
			players.put(id, new Entry(name, plusOne(old.played(), mode.id()),
				winners.contains(id) ? plusOne(old.won(), mode.id()) : old.won(), old.bests()));
		});
		setDirty();
	}

	/**
	 * Saves a run if it is the player's best in its category, and says what it improved. Call only for matches with at
	 * least two players.
	 */
	Outcome runFinished(RecordCategory category, UUID player, String name, long value) {
		Best record = record(category);
		Entry old = entry(player, name);
		Long own = old.bests().get(category.id());
		boolean personalBest = own == null || category.better(value, own);
		if (personalBest) {
			Map<String, Long> bests = new HashMap<>(old.bests());
			bests.put(category.id(), value);
			players.put(player, new Entry(name, old.played(), old.won(), Map.copyOf(bests)));
			setDirty();
		}
		return new Outcome(personalBest, record == null || category.better(value, record.value()), record);
	}

	/** The best run by anyone in a category, or null when there is none. */
	Best record(RecordCategory category) {
		Best best = null;
		for (Map.Entry<UUID, Entry> player : players.entrySet()) {
			Long value = player.getValue().bests().get(category.id());
			if (value != null && (best == null || category.better(value, best.value()))) {
				best = new Best(player.getKey(), player.getValue().name(), value);
			}
		}
		return best;
	}

	/** The player's stats; all zero if they have never finished a match. */
	Entry of(UUID player) {
		return entry(player, "");
	}

	/** Players with at least one win, most wins first. */
	List<Entry> mostWins(int limit) {
		return players.values().stream().filter(entry -> entry.totalWins() > 0)
			.sorted(Comparator.comparingInt((Entry entry) -> -entry.totalWins()).thenComparing(Entry::name))
			.limit(limit).toList();
	}

	/** Every category someone has a run in, in a fixed order. */
	List<RecordCategory> categories() {
		TreeSet<String> ids = new TreeSet<>();
		players.values().forEach(entry -> ids.addAll(entry.bests().keySet()));
		List<RecordCategory> categories = new ArrayList<>();
		for (String id : ids) {
			RecordCategory category = RecordCategory.parse(id);
			if (category != null) categories.add(category);
		}
		return categories;
	}

	private Entry entry(UUID player, String name) {
		return players.getOrDefault(player, new Entry(name, Map.of(), Map.of(), Map.of()));
	}

	private static Map<String, Integer> plusOne(Map<String, Integer> counts, String key) {
		Map<String, Integer> changed = new HashMap<>(counts);
		changed.merge(key, 1, Integer::sum);
		return Map.copyOf(changed);
	}
}
