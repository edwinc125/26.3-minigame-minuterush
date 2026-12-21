package com.edwinc125.minuterush.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Time Attack's Bonus Awards (Mario Party's bonus stars): when time runs out, a few awards are picked for things players
 * did during the match and each winner gets bonus points. The awards are only picked at the end, so nobody can play for
 * them. This class is the pure logic: which awards exist, who wins one, what it's worth and how the pick works.
 */
public final class BonusAwards {
	/** Awards revealed per match. */
	static final int PER_MATCH = 3;
	/** Players need this many tasks done to win a "fewest" award, so doing nothing can't win it. */
	static final int MIN_TASKS_FOR_FEWEST = 5;

	enum Unit { BLOCKS, TIME, COUNT, HEARTS, POINTS, PLACES }

	/**
	 * One award. Values are in raw units: travel in centimetres, times in ticks, damage in tenths of a health point.
	 * {@code family}: awards of one family never come up in the same match; null for a standalone award. Standalone
	 * awards are easier to farm, so they're worth half.
	 */
	enum Award {
		STUBBORN("Stubborn", null, "Spent the longest on one task", Unit.TIME, true, 60 * 20, "", "", false),
		EXPLORER("Explorer", "travel", "Travelled the most blocks", Unit.BLOCKS, true, 500 * 100, "", "", false),
		RUNNER("Runner", "travel", "Walked and sprinted the most blocks", Unit.BLOCKS, true, 300 * 100, "", "", false),
		SWIMMER("Swimmer", "travel", "Swam the most blocks", Unit.BLOCKS, true, 30 * 100, "", "", false),
		SAILOR("Sailor", "travel", "Went the furthest by boat", Unit.BLOCKS, true, 50 * 100, "", "", false),
		RIDER("Rider", "travel", "Rode the furthest on animals", Unit.BLOCKS, true, 50 * 100, "", "", false),
		CLIMBER("Climber", "travel", "Climbed the most ladders, vines and scaffolding", Unit.BLOCKS, true, 10 * 100,
			"", "", false),
		HIKER("Hiker", "travel", "Went up and down the most height", Unit.BLOCKS, true, 50 * 100, "", "", false),
		MINER("Miner", "gathering", "Mined the most blocks", Unit.COUNT, true, 20, "block", "blocks", false),
		LUMBERJACK("Lumberjack", "gathering", "Chopped the most logs", Unit.COUNT, true, 8, "log", "logs", false),
		DIGGER("Digger", "gathering", "Dug the most dirt, sand and gravel", Unit.COUNT, true, 16, "block", "blocks",
			false),
		PROSPECTOR("Prospector", "gathering", "Mined the most ores", Unit.COUNT, true, 3, "ore", "ores", false),
		HUNTER("Hunter", "fighting", "Killed the most mobs", Unit.COUNT, true, 3, "mob", "mobs", false),
		MONSTER_SLAYER("Monster Slayer", "fighting", "Killed the most hostile mobs", Unit.COUNT, true, 2, "monster",
			"monsters", false),
		DAREDEVIL("Daredevil", "survival", "Died the most times", Unit.COUNT, true, 1, "death", "deaths", false),
		SURVIVOR("Survivor", "survival", "Died the fewest times", Unit.COUNT, false, 0, "death", "deaths", false),
		PUNCHING_BAG("Punching Bag", "survival", "Took the most damage", Unit.HEARTS, true, 20 * 10, "", "", false),
		HARD_WORKER("Hard Worker", null, "Finished the most Hard tasks", Unit.COUNT, true, 1, "Hard task",
			"Hard tasks", false),
		LIGHTNING("Lightning", null, "Finished a task the fastest", Unit.TIME, false, 0, "", "", false),
		NEVER_GIVE_UP("Never Give Up", null, "Skipped the fewest tasks", Unit.COUNT, false, 0, "skip", "skips", false),
		LATE_BLOOMER("Late Bloomer", null, "Scored the most points in the last 3 minutes", Unit.POINTS, true, 1, "", "",
			false),
		RISING_STAR("Rising Star", null, "Climbed the most places in the last 5 minutes", Unit.PLACES, true, 1, "", "",
			false),
		CRAFTER("Crafter", null, "Crafted the most items", Unit.COUNT, true, 5, "item", "items", true),
		GLUTTON("Glutton", null, "Ate the most food", Unit.COUNT, true, 2, "food item", "food items", true),
		BUNNY("Bunny", null, "Jumped the most times", Unit.COUNT, true, 30, "jump", "jumps", true),
		SNEAKY("Sneaky", null, "Crouched the furthest", Unit.BLOCKS, true, 20 * 100, "", "", true),
		BRAINIAC("Brainiac", null, "Answered the most chat tasks", Unit.COUNT, true, 1, "answer", "answers", true),
		FISHER("Fisher", null, "Caught the most fish", Unit.COUNT, true, 1, "catch", "catches", true),
		FARMER("Farmer", null, "Bred the most animals", Unit.COUNT, true, 1, "animal", "animals", true),
		TRADER("Trader", null, "Made the most villager trades", Unit.COUNT, true, 1, "trade", "trades", true),
		HOARDER("Hoarder", null, "Picked up the most items", Unit.COUNT, true, 50, "item", "items", true),
		ALL_ROUNDER("All-Rounder", null, "Finished the most kinds of task", Unit.COUNT, true, 3, "kind", "kinds", true);

		final String title;
		final String family;
		final String description;
		final Unit unit;
		/** True: the highest value wins; false: the lowest (from players with enough tasks done). */
		final boolean highest;
		/** The least a value must be to win (highest awards). */
		final long minimum;
		final String singular;
		final String plural;
		final boolean standalone;

		Award(String title, String family, String description, Unit unit, boolean highest, long minimum,
				String singular, String plural, boolean standalone) {
			this.title = title;
			this.family = family;
			this.description = description;
			this.unit = unit;
			this.highest = highest;
			this.minimum = minimum;
			this.singular = singular;
			this.plural = plural;
			this.standalone = standalone;
		}

		/** "with 4,812 blocks", "with 1:23 on one task", "in 0:14". */
		String valueText(long value) {
			return switch (unit) {
				case BLOCKS -> String.format("with %,d blocks", value / 100);
				case TIME -> highest ? "with " + GauntletRules.clock(value) + " on one task"
					: "in " + GauntletRules.clock(value);
				case COUNT -> String.format("with %,d %s", value, value == 1 ? singular : plural);
				case HEARTS -> String.format("with %,d hearts lost", value / 20);
				case POINTS -> "with " + value + (value == 1 ? " point" : " points");
				case PLACES -> "up " + value + (value == 1 ? " place" : " places");
			};
		}
	}

	/** A revealed award: who won it, with what, and what it's worth to each winner. */
	record Result(Award award, List<UUID> winners, long value, int points) {}

	private BonusAwards() {}

	/** Points for a full award: 1 per 5 minutes of the match, from 2 to 6. Standalone awards get half, rounded up. */
	static int points(Award award, int minutes) {
		int full = Math.max(2, Math.min(6, minutes / 5));
		return award.standalone ? (full + 1) / 2 : full;
	}

	/**
	 * Who wins an award, and with what value: everyone tied on the best value. Nobody when no one reaches the minimum,
	 * or for a "fewest" award, when no one has done {@link #MIN_TASKS_FOR_FEWEST} tasks.
	 *
	 * @param values  each player's value for this award; players without one don't take part
	 * @param tasksDone each player's tasks done
	 */
	static Result winners(Award award, Map<UUID, Long> values, Map<UUID, Integer> tasksDone, int minutes) {
		Long best = null;
		List<UUID> winners = new ArrayList<>();
		for (Map.Entry<UUID, Long> entry : values.entrySet()) {
			long value = entry.getValue();
			if (award.highest ? value < award.minimum
					: award == Award.LIGHTNING ? value <= 0
					: tasksDone.getOrDefault(entry.getKey(), 0) < MIN_TASKS_FOR_FEWEST) {
				continue;
			}
			if (best == null || (award.highest ? value > best : value < best)) {
				best = value;
				winners.clear();
			}
			if (value == best) {
				winners.add(entry.getKey());
			}
		}
		return best == null ? null : new Result(award, List.copyOf(winners), best, points(award, minutes));
	}

	/**
	 * Picks up to {@link #PER_MATCH} awards that someone won, at random, never two of one family.
	 *
	 * @param values each award's values per player
	 */
	static List<Result> pick(Map<Award, Map<UUID, Long>> values, Map<UUID, Integer> tasksDone, int minutes,
			Random random) {
		List<Award> order = new ArrayList<>(List.of(Award.values()));
		Collections.shuffle(order, random);
		List<Result> picked = new ArrayList<>();
		Set<String> families = new HashSet<>();
		for (Award award : order) {
			if (picked.size() == PER_MATCH) {
				break;
			}
			if (award.family != null && families.contains(award.family)) {
				continue;
			}
			Result result = winners(award, values.getOrDefault(award, Map.of()), tasksDone, minutes);
			if (result != null) {
				picked.add(result);
				if (award.family != null) {
					families.add(award.family);
				}
			}
		}
		return picked;
	}

	/** "The first award is...", "The second award is...", "The last award is...". */
	static String opening(int index, int count) {
		if (count == 1) return "The award is...";
		if (index == count - 1) return "The last award is...";
		return switch (index) {
			case 0 -> "The first award is...";
			case 1 -> "The second award is...";
			case 2 -> "The third award is...";
			default -> "The next award is...";
		};
	}
}
