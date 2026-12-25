package com.edwinc125.minuterush.task;

import java.util.Set;

/**
 * How hard a single task is, judged mainly by the items it needs:
 * <ul>
 *   <li>{@link #SIMPLE} - no items at all: movement, looking, hitting mobs, interacting ("quick fire")</li>
 *   <li>{@link #EASY} - found everywhere on the surface, one-step crafting, one smelt, coal and copper ore</li>
 *   <li>{@link #MEDIUM} - mob drops (wool, leather, string), iron and gold tools, deepslate depth, dyed items,
 *       village goods, multi-step smelting</li>
 *   <li>{@link #HARD} - diamonds and emeralds, gold armour, items needing two scarce ingredients with a hard dye
 *       (green, cyan, brown, ...), redstone with lots of ingots</li>
 * </ul>
 *
 * <p>Tasks that need an item are scored by {@link Obtainability}; the rest are listed here by id.
 *
 * <p>How often each tier comes up is set by the match's {@link MatchDifficulty} (see {@link DifficultyMix}).
 */
public enum TaskDifficulty {
	SIMPLE, EASY, MEDIUM, HARD;

	/**
	 * Returns the difficulty for a task id, or null if the id is not classified. A collection task can be harder than
	 * this if it asks for a lot ({@link CollectCount#difficulty}).
	 */
	public static TaskDifficulty classify(String taskId) {
		if (taskId == null) {
			return null;
		}
		TaskDifficulty difficulty = classifyAtAnyTime(taskId);
		// Zombies, creepers and the like have to be found, and are only out at night or in a storm.
		return difficulty != null && difficulty.ordinal() < MEDIUM.ordinal() && TaskTiming.needsHostiles(taskId)
			? MEDIUM : difficulty;
	}

	private static TaskDifficulty classifyAtAnyTime(String taskId) {
		Obtainability.Cost cost = cost(taskId);
		if (cost != null) {
			return cost.tier();
		}
		if (taskId.startsWith("basic:") || taskId.startsWith("stone:") || taskId.startsWith("colour:")) {
			return null;
		}
		BiomeCatalog.Reach reach = BiomeCatalog.reach(taskId);
		if (reach != null) return reach.difficulty;
		if (taskId.startsWith("math-easy-")) return EASY;
		if (taskId.startsWith("math-simple-") || taskId.startsWith("quickfire-")) return SIMPLE;
		if (taskId.startsWith("death-hard-")) return HARD;
		if (taskId.startsWith("death-medium-")) return MEDIUM;
		if (taskId.startsWith("death-easy-")) return EASY;
		if (taskId.startsWith("hit-player-")) {
			return taskId.equals("hit-player-fishing-rod") ? MEDIUM : EASY;
		}
		if (SIMPLE_IDS.contains(taskId)) return SIMPLE;
		if (EASY_IDS.contains(taskId)) return EASY;
		if (MEDIUM_IDS.contains(taskId)) return MEDIUM;
		if (HARD_IDS.contains(taskId)) return HARD;
		return null;
	}

	/** How hard the item a task needs is to get (see {@link Obtainability}), or null for tasks that need none. */
	public static Obtainability.Cost cost(String taskId) {
		if (taskId.startsWith("basic:")) {
			return Obtainability.basic(TaskRequirements.subject(taskId), taskId.substring(taskId.lastIndexOf(':') + 1));
		}
		if (taskId.startsWith("stone:")) {
			String path = taskId.substring("stone:".length());
			int end = path.indexOf(':');
			return Obtainability.stone(end < 0 ? path : path.substring(0, end));
		}
		String[] colour = ColourTaskCatalog.familyAndColour(taskId);
		if (colour != null) {
			return Obtainability.coloured(colour[0], colour[1]);
		}
		return Obtainability.crafted(taskId);
	}

	/** Like {@link #classify} but falls back to Easy for unclassified ids. */
	public static TaskDifficulty of(String taskId) {
		TaskDifficulty difficulty = classify(taskId);
		return difficulty == null ? EASY : difficulty;
	}

	private static final Set<String> SIMPLE_IDS = Set.of(
		// Mobs and players, bare-handed
		"hit-cow", "hit-player", "hit-pig", "hit-sheep", "hit-chicken", "hit-zombie", "hit-skeleton", "hit-creeper",
		"hit-spider", "hit-villager", "critical-hit", "sprint-hit", "crouch-hit",
		"kill-hostile-mob", "kill-animal", "kill-zombie", "kill-skeleton", "kill-cow", "kill-player",
		"kill-pig", "kill-sheep", "kill-chicken", "kill-spider", "kill-villager",
		"interact-player", "interact-mob", "interact-block",
		// Damage from the world
		"fall-damage", "cactus-damage", "projectile-damage", "sweet-berry-damage",
		// Movement and environment
		"jump", "jump-count", "jump-5", "walk-25", "walk-50", "sprint-15", "sprint-25", "swim-20", "swim-40",
		"crouch-walk", "crouch-walk-10", "crouch-walk-15", "climb-8", "climb-15", "travel-24",
		"travel-40", "travel-north-15", "travel-north-30", "travel-south-15", "travel-south-30", "travel-east-15",
		"travel-east-30", "travel-west-15", "travel-west-30", "reach-y-50",
		"fall-five-blocks", "fall-water", "enter-water", "exit-water", "submerge-underwater",
		"swim-underwater", "stand-powder-snow",
		// Things anyone can do with whatever is at hand
		"place-crouching", "break-crouching", "break-leaves", "drop-item", "swap-offhand", "ring-bell"
	);

	private static final Set<String> EASY_IDS = Set.of(
		// Blocks and items made from wood, stone or common drops
		"open-door", "open-trapdoor", "break-door", "break-bed", "break-torch", "place-sign", "toggle-campfire", "extinguish-campfire", "enter-vehicle", "exit-vehicle", "ride-boat",
		"boat-20", "climb-ladder", "climb-vines", "climb-anything", "plant-seed", "harvest-crop", "press-button-use", "pull-lever-use",
		"use-crafting-table", "open-chest", "open-barrel", "open-furnace", "open-crafting-table", "press-button",
		"pull-lever", "step-on-pressure-plate", "hold-tool", "use-hoe", "throw-snowball",
		"feed-cow", "feed-pig", "feed-sheep", "feed-chicken",
		// Pillaring about 35 blocks up from sea level
		"reach-y-100",
		// Any food, berries, saplings and flowers are all around
		"eat-any-food", "eat-sweet-berries", "place-any-sapling", "place-any-flower",
		// A wooden tool, a flower for dye, seven slabs for a composter, or a little looking around
		"earn-xp", "strip-log", "make-path", "dye-sheep", "compost-item",
		"stand-on-stone", "stand-on-sand", "stand-on-gravel", "stand-on-crafting-table", "stand-in-darkness"
	);

	private static final Set<String> MEDIUM_IDS = Set.of(
		// Iron, gold and redstone
		"milk-cow", "drink-milk",
		"use-bucket", "use-shears", "use-flint-and-steel", "use-shield",
		"block-attack-shield", "light-campfire", "fire-crossbow",
		// String, slime and other uncommon drops
		"shoot-bow", "use-fishing-rod", "use-lead", "climb-scaffolding", "eat-pufferfish",
		"eat-suspicious-stew", "drink-potion", "feed-cat",
		// A banner is six wool, a flower pot three smelted bricks; chickens lay an egg only every few minutes
		"place-banner", "place-flower-pot", "throw-egg",
		// Hard to reach or survive without gear
		"fire-damage", "lava-damage",
		// Creepers have to be killed before they explode; endermen and horses take finding; zombies and spiders
		// don't always drop flesh or an eye
		"kill-creeper", "hit-enderman", "hit-horse", "eat-rotten-flesh", "eat-spider-eye",
		// 45 to 65 blocks of digging, or 55 to 75 blocks gathered and stacked
		"reach-y-20", "reach-y-0", "reach-y-120", "reach-y-140",
		// Two chickens, and seeds from grass for both; a grindstone needs a stone slab, three smelts
		"breed-any", "breed-chicken", "open-grindstone",
		// Wheat or carrots (a village), food that takes finding, cooking, beds (three wool)
		"breed-cow", "breed-sheep", "breed-pig", "eat-apple", "eat-bread", "eat-carrot", "eat-potato",
		"eat-baked-potato", "eat-melon-slice", "eat-dried-kelp", "eat-raw-meat", "eat-cooked-meat",
		"cook-any-meat", "cook-beef", "cook-porkchop", "cook-chicken", "cook-mutton", "cook-potato", "cook-kelp",
		"cook-cod", "cook-salmon", "sleep-bed", "sleep-straw-bed", "set-spawn-bed",
		// Iron, string, paper, leather armour, pumpkins, villages, taming food, effects from mobs or food
		"earn-xp-10", "wear-armour", "open-loom", "open-stonecutter", "open-smithing-table",
		"open-cartography-table", "tame-animal", "get-poisoned", "get-hunger-effect"
	);

	private static final Set<String> HARD_IDS = Set.of(
		// Forty health and hits hard
		"kill-enderman",
		// An empty map needs a compass (iron and redstone) and eight paper
		"use-map",
		// A full bee nest and a glass bottle; a pumpkin patch and shears; emeralds or the goods a villager wants
		"consume-honey-bottle", "wear-carved-pumpkin", "trade-villager"
	);
}
