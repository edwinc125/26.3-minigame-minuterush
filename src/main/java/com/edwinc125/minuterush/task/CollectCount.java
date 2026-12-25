package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * How many items a collection task asks for, drawn at random by the item's own difficulty so collection rounds vary.
 * Each tier is a minimum plus a count drawn from a skewed distribution, kept inside the tier's range by drawing
 * again: most rounds ask for about the most likely amount, and a few ask for noticeably more.
 *
 * <ul>
 *   <li>Easy: 4 to 32, most likely 7 or 8 (4 + negative binomial r=5, p=0.5: mean 9, standard deviation ~3.2)</li>
 *   <li>Medium: 2 to 16, most likely 4 (2 + negative binomial r=4, p=0.6: mean ~4.7, standard deviation ~2.1)</li>
 *   <li>Hard: 2 to 8, most likely 2 (2 + Poisson 0.6: mean 2.6, standard deviation ~0.8)</li>
 * </ul>
 *
 * <p>The amount then decides the task's difficulty together with the item ({@link #difficulty}): 2 apples are Medium but
 * 7 are Hard, while dirt is Easy however much is asked for.
 */
public final class CollectCount {
	public record Range(int min, int max) {}

	/** The most of each item that still counts as the item's own difficulty. Items that come in bulk have no limit. */
	private static final Map<String, Integer> COMFORTABLE = new HashMap<>();

	static {
		// Dug or crafted by the stack
		comfortable(Integer.MAX_VALUE, "dirt", "coarse-dirt", "mud", "sand", "red-sand", "gravel", "stone", "cobblestone",
			"clay", "snow-block", "leaf-litter", "cobbled-deepslate", "tuff", "oak-planks", "spruce-planks",
			"birch-planks", "jungle-planks", "acacia-planks", "dark-oak-planks", "mangrove-planks", "cherry-planks",
			"pale-oak-planks", "poplar-planks", "bamboo-planks");
		// Three or four trees, a vein of stone, a coal vein's worth of torches, a patch of plants
		comfortable(16, "oak-log", "spruce-log", "birch-log", "jungle-log", "acacia-log", "dark-oak-log",
			"mangrove-log", "cherry-log", "pale-oak-log", "poplar-log", "andesite", "diorite", "granite", "torch",
			"bamboo", "pink-petals", "wildflowers");
		// Several come from each ore
		comfortable(12, "raw-copper", "redstone-dust", "lapis-lazuli", "sugar-cane");
		// One for each block or plant
		comfortable(8, "coal", "cactus", "dandelion", "poppy", "oxeye-daisy", "blue-orchid", "allium", "azure-bluet",
			"cornflower", "lily-of-the-valley", "red-tulip", "orange-tulip", "white-tulip", "pink-tulip", "red-shrub",
			"mangrove-propagule", "red-poplar-leaves", "orange-poplar-leaves", "yellow-poplar-leaves", "poplar-wood",
			"stripped-bamboo-block", "stripped-crimson-stem", "stripped-crimson-hyphae", "stripped-warped-stem",
			"stripped-warped-hyphae");
		for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark-oak", "mangrove", "cherry",
				"pale-oak", "poplar"}) {
			comfortable(8, "stripped-" + wood + "-log", "stripped-" + wood + "-wood");
		}
		comfortable(6, "raw-iron", "raw-beef", "raw-porkchop", "sunflower", "shelf-mushroom");
		// About one from each mob, or one smelt each
		comfortable(4, "leather", "string", "bone", "feather", "ink-sac", "glow-ink-sac", "white-wool", "raw-chicken",
			"raw-mutton", "raw-cod", "raw-salmon", "rotten-flesh", "arrow", "bread", "terracotta");
		// About one oak leaf block in 200 drops an apple
		comfortable(3, "apple", "raw-gold");
		// One leaf block in 20 drops a sapling and one gravel in 10 a flint; dyed wool needs dye for each
		comfortable(2, "flint", "oak-sapling", "birch-sapling", "spruce-sapling", "jungle-sapling", "acacia-sapling",
			"dark-oak-sapling", "cherry-sapling", "pale-oak-sapling", "poplar-sapling", "red-wool", "blue-wool",
			"spider-eye", "gunpowder");
		// Hard already
		comfortable(1, "diamond", "emerald", "ender-pearl", "slimeball", "rooted-dirt");
	}

	private static void comfortable(int most, String... subjects) {
		for (String subject : subjects) COMFORTABLE.put(subject, most);
	}

	private CollectCount() {}

	public static Range range(TaskDifficulty difficulty) {
		return switch (difficulty) {
			case SIMPLE, EASY -> new Range(4, 32);
			case MEDIUM -> new Range(2, 16);
			case HARD -> new Range(2, 8);
		};
	}

	/** The most of an item that still counts as its own difficulty, or null if it is not listed. */
	static Integer comfortable(String subject) {
		return COMFORTABLE.get(subject);
	}

	/**
	 * How hard it is to collect {@code count} of an item: the item's own difficulty up to its comfortable amount, one
	 * tier harder above it, and two tiers harder above three times as many.
	 */
	public static TaskDifficulty difficulty(String taskId, int count) {
		TaskDifficulty item = TaskDifficulty.of(taskId);
		int comfortable = COMFORTABLE.getOrDefault(TaskRequirements.subject(taskId), Integer.MAX_VALUE);
		int steps = count <= comfortable ? 0 : count <= 3L * comfortable ? 1 : 2;
		return TaskDifficulty.values()[Math.min(item.ordinal() + steps, TaskDifficulty.HARD.ordinal())];
	}

	static int roll(Random random, TaskDifficulty difficulty) {
		Range range = range(difficulty);
		while (true) {
			int count = range.min() + switch (difficulty) {
				case SIMPLE, EASY -> negativeBinomial(random, 5, 0.5);
				case MEDIUM -> negativeBinomial(random, 4, 0.6);
				case HARD -> poisson(random, 0.6);
			};
			if (count <= range.max()) {
				return count;
			}
		}
	}

	/** Failures before the r-th success, each try succeeding with probability p. */
	static int negativeBinomial(Random random, int r, double p) {
		int failures = 0;
		int successes = 0;
		while (successes < r) {
			if (random.nextDouble() < p) {
				successes++;
			} else {
				failures++;
			}
		}
		return failures;
	}

	/** Knuth's method; fine for the small means used here. */
	static int poisson(Random random, double mean) {
		double limit = Math.exp(-mean);
		double product = random.nextDouble();
		int count = 0;
		while (product > limit) {
			product *= random.nextDouble();
			count++;
		}
		return count;
	}
}
