package com.edwinc125.minuterush.task;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the tasks of one game varied: which tasks count as the same one, and how much a task resembles those next to it.
 */
public final class TaskVariety {
	private TaskVariety() {}

	/** How many tasks either side may not share a material, tool or mob. */
	private static final int SUBJECT_WINDOW = 4;
	private static final int REPEAT = 100;
	private static final int THIRD_IN_A_ROW = 8;
	private static final int SAME_KIND_NEXT = 4;
	private static final int SAME_SUBJECT = 2;
	private static final int SAME_KIND_NEAR = 1;

	/** Tasks with their own id that ask for the same thing, some with a different amount. */
	private static final Map<String, String> SAME_TASK = Map.ofEntries(
		// The "stone" entry collects, holds and places cobblestone (mining it is a task of its own).
		Map.entry("basic:stone:collect", "basic:cobblestone:collect"),
		Map.entry("basic:stone:hold", "basic:cobblestone:hold"),
		Map.entry("basic:stone:place", "basic:cobblestone:place"),
		Map.entry("press-button-use", "press-button"),
		Map.entry("pull-lever-use", "pull-lever"),
		Map.entry("use-crafting-table", "open-crafting-table"),
		Map.entry("crouch-walk-10", "crouch-walk"), Map.entry("crouch-walk-15", "crouch-walk"),
		Map.entry("jump-count", "jump"), Map.entry("jump-5", "jump"),
		Map.entry("walk-50", "walk-25"), Map.entry("sprint-25", "sprint-15"), Map.entry("swim-40", "swim-20"),
		Map.entry("climb-15", "climb-8"), Map.entry("travel-40", "travel-24"),
		Map.entry("travel-north-30", "travel-north-15"), Map.entry("travel-south-30", "travel-south-15"),
		Map.entry("travel-east-30", "travel-east-15"), Map.entry("travel-west-30", "travel-west-15"),
		Map.entry("boat-20", "ride-boat"), Map.entry("earn-xp-10", "earn-xp"),
		Map.entry("quickfire-crouch-5", "quickfire-crouch-3"), Map.entry("quickfire-crouch-7", "quickfire-crouch-3"),
		Map.entry("quickfire-spin-3-cw", "quickfire-spin-2-cw"),
		Map.entry("quickfire-spin-3-ccw", "quickfire-spin-2-ccw"));

	/** What a task is, whatever its id: tasks with the same key are the same task to a player. */
	public static String key(String id) {
		BiomeCatalog.Reach reach = BiomeCatalog.reach(id);
		if (reach != null) {
			// The near, mid and far versions all say "Enter a ... biome".
			return "biome:" + id.substring(reach.prefix.length());
		}
		return SAME_TASK.getOrDefault(id, id);
	}

	/**
	 * How much a task resembles its neighbours if put at {@code index} of {@code list} (which may be the end); 0 when
	 * it doesn't. Lower is better. The entry already at {@code index}, if any, is ignored.
	 */
	public static int clash(String id, List<String> list, int index) {
		Kind kind = kind(id);
		Set<String> subjects = subjects(id);
		int clash = 0;
		for (int distance = 1; distance <= SUBJECT_WINDOW; distance++) {
			for (int at : new int[] {index - distance, index + distance}) {
				if (at < 0 || at >= list.size()) continue;
				String other = list.get(at);
				if (key(id).equals(key(other))) clash += REPEAT;
				if (subjects(other).stream().anyMatch(subjects::contains)) clash += SAME_SUBJECT;
				if (kind(other).equals(kind)) {
					clash += distance == 1 ? SAME_KIND_NEXT : distance == 2 ? SAME_KIND_NEAR : 0;
				}
			}
		}
		for (int start = index - 2; start <= index; start++) {
			boolean run = true;
			for (int at = start; at < start + 3; at++) {
				run &= at == index || at >= 0 && at < list.size() && kind(list.get(at)).group().equals(kind.group());
			}
			if (run) clash += THIRD_IN_A_ROW;
		}
		return clash;
	}

	/**
	 * What a player does for a task.
	 *
	 * @param name  tasks of the same kind shouldn't be next to each other, e.g. "craft-gear"
	 * @param group the wider group, e.g. "craft": two in a row is fine, three isn't
	 */
	record Kind(String name, String group) {
		private static Kind of(String name) {
			return new Kind(name, name);
		}
	}

	static Kind kind(String id) {
		if (id.startsWith("basic:") || id.startsWith("stone:") || id.startsWith("colour:")) {
			String action = id.substring(id.lastIndexOf(':') + 1);
			return action.equals("craft") ? new Kind("craft-block", "craft") : Kind.of(action);
		}
		if (id.startsWith("craft-")) {
			return new Kind(craftKind(id), "craft");
		}
		if (id.startsWith("cook-")) return new Kind("cook", "craft");
		if (id.startsWith("math-")) return new Kind("maths", "chat");
		if (id.startsWith("quickfire-trivia")) return new Kind("trivia", "chat");
		if (startsWithAny(id, "quickfire-type", "quickfire-unscramble", "quickfire-backwards")) {
			return new Kind("typing", "chat");
		}
		if (id.startsWith("death-")) return Kind.of("death");
		if (id.endsWith("-damage")) return Kind.of("damage");
		if (BiomeCatalog.reach(id) != null || id.equals("quickfire-enter-other-biome")) return Kind.of("biome");
		if (id.startsWith("stand-") || id.startsWith("quickfire-stand")) return Kind.of("stand");
		if (id.startsWith("quickfire-near-player") || id.startsWith("interact-")) return Kind.of("interact");
		if (id.startsWith("quickfire-")) return Kind.of("look");
		if (startsWithAny(id, "hit-", "kill-", "block-attack") || id.endsWith("-hit")) return Kind.of("fight");
		if (startsWithAny(id, "feed-", "breed-", "milk-", "tame-", "dye-sheep")) return Kind.of("animal");
		if (startsWithAny(id, "eat-", "drink-", "consume-", "get-")) return Kind.of("eat");
		if (id.startsWith("place-")) return Kind.of("place");
		if (id.startsWith("break-")) return Kind.of("mine");
		if (id.startsWith("hold-")) return Kind.of("hold");
		if (startsWithAny(id, "walk-", "sprint-", "swim-", "crouch-walk", "climb-", "travel-", "reach-y", "jump", "boat-",
				"ride-", "fall-", "enter-", "exit-", "submerge-")) {
			return Kind.of("move");
		}
		if (startsWithAny(id, "open-", "press-", "pull-", "step-on", "use-crafting-table", "ring-bell")) {
			return Kind.of("use-block");
		}
		if (startsWithAny(id, "use-", "shoot-", "fire-", "throw-")) return Kind.of("use-item");
		return Kind.of(id);
	}

	private static String craftKind(String id) {
		String item = id.substring(id.lastIndexOf('-') + 1);
		return switch (item) {
			case "pickaxe", "axe", "shovel", "hoe", "sword", "spear", "helmet", "chestplate", "leggings", "boots" ->
				"craft-gear";
			default -> id.startsWith("craft-wood") ? "craft-wood" : id.contains("-bed") ? "craft-bed" : "craft-item";
		};
	}

	private static boolean startsWithAny(String id, String... prefixes) {
		for (String prefix : prefixes) {
			if (id.startsWith(prefix)) return true;
		}
		return false;
	}

	/** Words in ids that don't name a material, tool or mob: actions, filler and colours. */
	private static final Set<String> PLAIN_WORDS = Set.of(
		"craft", "cook", "mine", "place", "collect", "hold", "hit", "kill", "feed", "breed", "eat", "drink", "consume",
		"open", "use", "break", "enter", "exit", "stand", "on", "any", "block", "of", "the", "raw", "dyed",
		"white", "orange", "magenta", "light", "blue", "yellow", "lime", "pink", "gray", "cyan", "purple", "brown", "green",
		"red", "black");

	/** The materials, tools and mobs a task's id names, e.g. "craft-iron-pickaxe" -> iron, pickaxe. */
	static Set<String> subjects(String id) {
		if (startsWithAny(id, "math-", "quickfire-", "death-", "travel-", "reach-y") || BiomeCatalog.reach(id) != null) {
			return Set.of();
		}
		String key = key(id);
		if (startsWithAny(key, "basic:", "stone:", "colour:")) {
			key = key.substring(key.indexOf(':') + 1);
		}
		Set<String> subjects = new HashSet<>();
		for (String word : key.split("[-:_]")) {
			if (!word.isEmpty() && !Character.isDigit(word.charAt(0)) && !PLAIN_WORDS.contains(word)) {
				subjects.add(word.equals("wooden") ? "wood" : word);
			}
		}
		return subjects;
	}
}
