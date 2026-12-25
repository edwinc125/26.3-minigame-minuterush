package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.Set;

/**
 * Whether a death happened while trying to do a task (lenient keep-inventory). A death keeps the player's items only
 * when its cause is the task's own or a similar one: trying to "Die from fire damage" and dying in lava counts, but
 * dying from a fall during that task does not, so a death task can't be used as a free reset.
 */
public final class DeathRelevance {
	private static final Set<String> FALL = Set.of("death:fall", "death:any-fall");
	/** Not being able to breathe: underwater or inside a block. */
	private static final Set<String> BREATH = Set.of("death:drown", "death:suffocation");
	private static final Set<String> FIRE = Set.of("death:fire", "death:lava");
	private static final Set<String> PRICKED = Set.of("death:pricked");
	private static final Set<String> MOB = Set.of("death:by-mob");
	private static final Set<String> PROJECTILE = Set.of("death:projectile", "death:by-mob");
	private static final Set<String> PLAYER = Set.of("death:by-player");

	private DeathRelevance() {}

	/** Whether a death with these causes ({@link DeathCauses#events}) fits the task. */
	public static boolean protects(String taskId, List<String> causes) {
		Set<String> similar = similarCauses(taskId);
		return similar != null && causes.stream().anyMatch(similar::contains);
	}

	/** The death causes that count as trying to do the task; null for a task that has nothing to do with dying. */
	static Set<String> similarCauses(String taskId) {
		if (taskId == null) {
			return null;
		}
		if (TaskFactory.isPlayerTask(taskId)) {
			return PLAYER;
		}
		return switch (taskId) {
			case "death-easy-fall", "fall-damage" -> FALL;
			case "death-easy-suffocation", "death-easy-drown" -> BREATH;
			case "death-medium-fire", "death-medium-lava", "fire-damage", "lava-damage" -> FIRE;
			case "death-medium-pricked", "cactus-damage", "sweet-berry-damage" -> PRICKED;
			case "projectile-damage" -> PROJECTILE;
			// The other death tasks are all "be killed by" a mob; kill tasks mean fighting one.
			default -> taskId.startsWith("death-") || taskId.startsWith("kill-") ? MOB : null;
		};
	}
}
