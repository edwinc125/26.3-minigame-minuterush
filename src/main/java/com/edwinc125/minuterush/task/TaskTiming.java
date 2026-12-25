package com.edwinc125.minuterush.task;

import java.util.Set;

/**
 * Tasks that only fit some rounds: some need more time than a short round gives, some need night (hostile mobs,
 * sleeping) or day (setting a spawn point), and eggs need chickens to have had time to lay.
 */
public final class TaskTiming {
	private TaskTiming() {}

	/** Night as vanilla lets you sleep: from dusk to just before dawn (ticks of the day, 0 to 23999). */
	public static final long NIGHT_START = 12542;
	public static final long NIGHT_END = 23460;
	/** Hostile mobs are out on the surface from a little after dusk; by dawn they start to burn. */
	public static final long HOSTILE_START = 13000;
	public static final long HOSTILE_END = 23000;
	/** Chickens lay an egg every 5 to 10 minutes. */
	static final long EGG_MATCH_TICKS = 10 * 60 * 20;

	/** Need surface hostile mobs (or their drops) within a minute: night or a thunderstorm only. */
	private static final Set<String> NEEDS_HOSTILES = Set.of(
		"hit-zombie", "hit-skeleton", "hit-creeper", "hit-spider", "hit-enderman",
		"kill-zombie", "kill-skeleton", "kill-creeper", "kill-spider", "kill-enderman", "kill-hostile-mob",
		"death-easy-hostile", "death-easy-zombie", "death-easy-skeleton", "death-easy-creeper", "death-easy-spider",
		"death-medium-enderman", "eat-rotten-flesh", "eat-spider-eye",
		"basic:rotten-flesh:collect", "basic:rotten-flesh:hold", "basic:arrow:collect", "basic:arrow:hold",
		"basic:spider-eye:collect", "basic:spider-eye:hold", "basic:gunpowder:collect", "basic:gunpowder:hold",
		"basic:ender-pearl:collect", "basic:ender-pearl:hold", "basic:string:collect", "basic:string:hold",
		"basic:bone:collect", "basic:bone:hold", "projectile-damage");

	/** The shortest round a task fits in, in seconds; 0 if any round length works. */
	public static int minRoundSeconds(String taskId) {
		return switch (taskId) {
			// Pillaring about 75 blocks up from sea level, after gathering as many: a minute without mountains.
			case "reach-y-140" -> 90;
			// About 65 blocks of digging: 40 s or more straight down with a stone pickaxe, which has to be made first.
			case "reach-y-0" -> 75;
			// 45 blocks of digging, or 55 blocks up.
			case "reach-y-20", "reach-y-120" -> 60;
			// About 35 blocks up.
			case "reach-y-100" -> 45;
			// 15 s of air, then about 10 s of damage.
			case "death-easy-drown" -> 45;
			default -> 0;
		};
	}

	public static boolean needsHostiles(String taskId) {
		return NEEDS_HOSTILES.contains(taskId);
	}

	public static boolean needsNightToSleep(String taskId) {
		return taskId.equals("sleep-bed") || taskId.equals("sleep-straw-bed");
	}

	public static boolean needsDay(String taskId) {
		return taskId.equals("set-spawn-bed");
	}

	/** Game time since the match's first round before a task can come up. */
	public static long minMatchTicks(String taskId) {
		return taskId.equals("throw-egg") ? EGG_MATCH_TICKS : 0;
	}

	/**
	 * Whether a task fits the time of day: {@code dayTime} is ticks into the day, {@code ticksAhead} how long until
	 * the round would end.
	 */
	public static boolean fitsTimeOfDay(String taskId, long dayTime, boolean thundering, long ticksAhead) {
		long time = Math.floorMod(dayTime, 24000L);
		if (needsHostiles(taskId)) {
			return thundering || (time >= HOSTILE_START && time < HOSTILE_END);
		}
		if (needsNightToSleep(taskId)) {
			return thundering || (time >= NIGHT_START && time + ticksAhead < NIGHT_END);
		}
		if (needsDay(taskId)) {
			// Daytime, and not so close to dusk that the bed would put you to sleep instead (that counts too).
			return time < NIGHT_START || time >= NIGHT_END;
		}
		return true;
	}

	/** Whether a task fits a round of {@code roundSeconds} at {@code matchTicks} into the match. */
	public static boolean fitsRound(String taskId, int roundSeconds, long matchTicks) {
		return roundSeconds >= minRoundSeconds(taskId) && matchTicks >= minMatchTicks(taskId);
	}
}
