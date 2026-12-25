package com.edwinc125.minuterush.task;

import java.util.Random;

/**
 * How many items a collection task asks for, drawn at random by the task's difficulty so collection rounds vary.
 * Each tier is a minimum plus a count drawn from a skewed distribution, kept inside the tier's range by drawing
 * again: most rounds ask for about the most likely amount, and a few ask for noticeably more.
 *
 * <ul>
 *   <li>Easy: 4 to 32, most likely 7 or 8 (4 + negative binomial r=5, p=0.5: mean 9, standard deviation ~3.2)</li>
 *   <li>Medium: 2 to 16, most likely 4 (2 + negative binomial r=4, p=0.6: mean ~4.7, standard deviation ~2.1)</li>
 *   <li>Hard: 2 to 8, most likely 2 (2 + Poisson 0.6: mean 2.6, standard deviation ~0.8)</li>
 * </ul>
 *
 * <p>Apples are the exception: only about one oak leaf block in 200 drops one, so they ask for 1, sometimes 2.
 */
public final class CollectCount {
	public record Range(int min, int max) {}

	private CollectCount() {}

	public static Range range(TaskDifficulty difficulty) {
		return switch (difficulty) {
			case SIMPLE, EASY -> new Range(4, 32);
			case MEDIUM -> new Range(2, 16);
			case HARD -> new Range(2, 8);
		};
	}

	/** The amount for one collection task, by its id. */
	public static int roll(Random random, String taskId) {
		if (taskId.equals("basic:apple:collect")) {
			return random.nextInt(4) == 0 ? 2 : 1;
		}
		return roll(random, TaskDifficulty.of(taskId));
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
