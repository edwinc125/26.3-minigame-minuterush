package com.edwinc125.minuterush.task;

import java.util.HashMap;
import java.util.Map;

/**
 * How hard an item is to get from scratch inside one round, scored in points. The points decide the
 * {@link TaskDifficulty} of every task that needs that item (craft, collect, mine, place, hold):
 * <b>0 to 1 is Easy, 2 to 4 is Medium, 5 or more is Hard.</b>
 *
 * <p>The score is built from the hardest thing the item needs, then adjusted for the extra work:
 * <ul>
 *   <li><b>Where the raw material is</b> ({@link Source}): on the surface everywhere (0), near the surface or in
 *       a specific biome (1), a mob drop or something underground (2), deep underground or only in villages (3),
 *       rare (5: diamonds, emeralds).</li>
 *   <li><b>Smelting</b> +1 and at least 2 (a furnace, fuel and waiting); smelting three items or more +2; seven or
 *       more +3 and at least 5, since that takes over a minute in one furnace.</li>
 *   <li><b>A lot of a scarce input</b> +1, e.g. 3 wool (three sheep), 5 or more ingots for armour, 8 terracotta;
 *       +2 for six or more iron ingots, a minute of smelting on their own.</li>
 *   <li><b>An iron pickaxe</b> +1: gold and redstone ore drop nothing without one.</li>
 *   <li><b>An extra processing step</b> +1 that is more than one more click in the crafting grid (water on
 *       concrete powder, a second trip to the furnace).</li>
 *   <li><b>Two different scarce ingredients</b>: the harder one, +1 ({@link Cost#and}). Gathering wool and a dye
 *       is harder than either alone, but not as hard as both added together.</li>
 *   <li><b>Dyes</b> ({@link #dye}): white, light gray, red, yellow and blue come from one common flower (2); orange,
 *       pink, light blue, magenta, purple and black need two flowers, a less common flower or squid (3); gray,
 *       brown, green and lime need smelting, two mob drops or a specific biome (4); cyan needs both green and
 *       blue (5). White wool needs no dye at all.</li>
 * </ul>
 *
 * <p>So a white bed (3 wool from sheep) is Medium, a red bed (wool and a poppy) is Medium, and a green bed
 * (wool and cactus from a desert, smelted) is Hard; iron tools are Medium (underground and smelted), iron armour
 * is Medium, or Hard when it takes six ingots or more, gold is Hard (deep, needs an iron pickaxe, smelted) and
 * diamonds are always Hard.
 *
 * <p>Biome and structure availability is a separate check ({@link TaskRequirements}): a jungle log is Easy, but is
 * only drawn when a jungle is inside the border.
 */
public final class Obtainability {
	private Obtainability() {}

	/** Where an item's raw material comes from. */
	public enum Source {
		/** Logs, planks, dirt, sand, gravel, flowers, cobblestone just under the grass. */
		SURFACE(0),
		/** Coal and copper in exposed stone, clay, sugar cane, flint, plants of a specific biome. */
		LOCAL(1),
		/** Sheep, cows, spiders, skeletons, squid; or found underground: iron, tuff, deepslate. */
		MOB_OR_UNDERGROUND(2),
		/** Deep ores (gold, redstone, lapis) or village-only goods (hay bales, bread). */
		DEEP_OR_VILLAGE(3),
		/** Diamonds, emeralds and other rare finds. */
		RARE(5);

		final int points;

		Source(int points) {
			this.points = points;
		}
	}

	public record Cost(int points) {
		public static Cost of(Source source) {
			return new Cost(source.points);
		}

		/** Needs a furnace: at least Medium, however common the raw material is. */
		public Cost smelt() {
			return new Cost(Math.max(points + 1, 2));
		}

		/** Needs three or more items smelted. */
		public Cost smeltMany() {
			return new Cost(points + 2);
		}

		/** Needs seven or more items smelted: over a minute in one furnace, so always Hard. */
		public Cost smeltLots() {
			return new Cost(Math.max(points + 3, 5));
		}

		/** Needs a lot of a scarce input. */
		public Cost many() {
			return new Cost(points + 1);
		}

		/** Needs an extra processing step beyond crafting. */
		public Cost step() {
			return new Cost(points + 1);
		}

		/** Also needs {@code other}: the harder of the two, plus one if both are more than trivial. */
		public Cost and(Cost other) {
			return new Cost(Math.max(points, other.points) + (Math.min(points, other.points) > 0 ? 1 : 0));
		}

		public TaskDifficulty tier() {
			if (points <= 1) return TaskDifficulty.EASY;
			if (points <= 4) return TaskDifficulty.MEDIUM;
			return TaskDifficulty.HARD;
		}
	}

	static final Cost SURFACE = Cost.of(Source.SURFACE);
	static final Cost LOCAL = Cost.of(Source.LOCAL);
	static final Cost MOB = Cost.of(Source.MOB_OR_UNDERGROUND);
	static final Cost UNDERGROUND = Cost.of(Source.MOB_OR_UNDERGROUND);
	static final Cost DEEP = Cost.of(Source.DEEP_OR_VILLAGE);
	static final Cost VILLAGE = Cost.of(Source.DEEP_OR_VILLAGE);
	static final Cost RARE = Cost.of(Source.RARE);

	static final Cost COAL = LOCAL;
	static final Cost COPPER_INGOT = LOCAL.smelt();
	static final Cost IRON_INGOT = UNDERGROUND.smelt();
	/** Gold and redstone ore also need an iron pickaxe. */
	static final Cost RAW_GOLD = DEEP.step();
	static final Cost REDSTONE = DEEP.step();
	static final Cost GOLD_INGOT = RAW_GOLD.smelt();
	static final Cost DIAMOND = RARE;
	static final Cost WOOL = MOB;
	static final Cost LEATHER = MOB;
	static final Cost STRING = MOB;
	static final Cost CLAY = LOCAL;
	static final Cost GLASS = SURFACE.smelt();
	static final Cost STONE = SURFACE.smelt();
	static final Cost SMOOTH_STONE = SURFACE.smeltMany();
	static final Cost TERRACOTTA = CLAY.smelt();

	/** Points for a dye of the given colour ({@code DyeColor#getName()}, e.g. "light_blue"). */
	public static int dyePoints(String colour) {
		return switch (colour) {
			case "white", "light_gray", "red", "yellow", "blue" -> 2;
			case "orange", "pink", "light_blue", "magenta", "purple", "black" -> 3;
			case "gray", "brown", "green", "lime" -> 4;
			case "cyan" -> 5;
			default -> throw new IllegalArgumentException("Unknown dye colour: " + colour);
		};
	}

	public static Cost dye(String colour) {
		return new Cost(dyePoints(colour));
	}

	/** A wool-based item of the given colour: white needs no dye. */
	static Cost dyedWool(Cost white, String colour) {
		return colour.equals("white") ? white : white.and(dye(colour));
	}

	/** An item of the given colour whose base material is not white wool: every colour needs a dye. */
	static Cost dyed(Cost base, String colour) {
		return base.and(dye(colour));
	}

	/** Collect, mine, place and hold tasks of {@link BasicTaskCatalog}, keyed by subject (e.g. "raw-iron"). */
	private static final Map<String, Cost> BASIC = new HashMap<>();
	/** Craft and smelt tasks, keyed by task id (e.g. "craft-iron-pickaxe"). */
	private static final Map<String, Cost> CRAFTED = new HashMap<>();
	/** Stone catalog entries, keyed by item path (e.g. "deepslate_bricks"). */
	private static final Map<String, Cost> STONE_BLOCKS = new HashMap<>();

	static {
		// Everywhere on the surface
		basic(SURFACE, "dirt", "sand", "gravel", "stone", "cobblestone", "andesite", "diorite", "granite",
			"oak-log", "spruce-log", "birch-log", "jungle-log", "acacia-log", "dark-oak-log", "mangrove-log",
			"cherry-log", "pale-oak-log", "poplar-log", "poplar-wood", "oak-planks", "spruce-planks", "birch-planks",
			"jungle-planks", "acacia-planks", "dark-oak-planks", "mangrove-planks", "cherry-planks",
			"pale-oak-planks", "poplar-planks", "bamboo-planks", "oak-sapling", "dandelion", "poppy", "oxeye-daisy");
		// A little searching, a specific biome, or an axe
		basic(LOCAL, "coarse-dirt", "mud", "red-sand", "clay", "snow-block", "cactus", "blue-orchid", "sunflower",
			"sugar-cane", "bamboo", "shelf-mushroom", "poplar-sapling", "red-shrub", "leaf-litter",
			"coal", "raw-copper", "flint", "torch");
		for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark-oak", "mangrove", "cherry",
				"pale-oak", "poplar"}) {
			basic(LOCAL, "stripped-" + wood + "-log", "stripped-" + wood + "-wood");
		}
		basic(LOCAL, "stripped-bamboo-block", "stripped-crimson-stem", "stripped-crimson-hyphae",
			"stripped-warped-stem", "stripped-warped-hyphae");
		// Breaking leaves is quick, but getting the block takes shears (see basic(String, String)).
		basic(LOCAL.and(IRON_INGOT), "red-poplar-leaves", "orange-poplar-leaves", "yellow-poplar-leaves");
		// Apples drop from about one oak leaf block in 200, so a handful takes a lot of leaves.
		BASIC.put("apple", LOCAL.many());
		// Mob drops and things found underground
		basic(MOB, "leather", "string", "bone", "feather", "ink-sac", "white-wool");
		basic(UNDERGROUND, "raw-iron", "deepslate", "cobbled-deepslate", "tuff");
		// Rooted dirt is only under azalea trees and in lush caves.
		basic(RARE, "rooted-dirt");
		BASIC.put("red-wool", dyedWool(WOOL, "red"));
		BASIC.put("blue-wool", dyedWool(WOOL, "blue"));
		// Deep ores, dark underground water, villages
		basic(DEEP, "lapis-lazuli", "glow-ink-sac");
		BASIC.put("raw-gold", RAW_GOLD);
		BASIC.put("redstone-dust", REDSTONE);
		// More mob drops: animals and fish, and hostile mobs (only offered at night)
		basic(MOB, "raw-beef", "raw-porkchop", "raw-chicken", "raw-mutton", "raw-cod", "raw-salmon", "rotten-flesh",
			"arrow", "spider-eye");
		// A creeper drops 0 to 2 gunpowder and has to be killed before it explodes.
		BASIC.put("gunpowder", MOB.many());
		// Endermen are rare and dangerous; slimes only spawn in swamps at night or deep in slime chunks.
		basic(new Cost(5), "ender-pearl", "slimeball");
		// Saplings (about 1 leaf block in 20 drops one) and flowers of one biome
		basic(LOCAL, "birch-sapling", "spruce-sapling", "jungle-sapling", "acacia-sapling", "dark-oak-sapling",
			"cherry-sapling", "pale-oak-sapling", "mangrove-propagule", "allium", "azure-bluet", "cornflower",
			"lily-of-the-valley", "red-tulip", "orange-tulip", "white-tulip", "pink-tulip", "pink-petals",
			"wildflowers");
		// Wheat in a minute means a village farm or hay bale.
		BASIC.put("bread", VILLAGE);
		basic(RARE, "diamond", "emerald");
		// Three hay bales: villages (or 27 wheat).
		BASIC.put("straw-bed", VILLAGE);
		BASIC.put("clock", GOLD_INGOT.many().and(REDSTONE));

		// Wood: planks and sticks only
		crafted(SURFACE, "craft-stick", "craft-crafting-table", "craft-oak-planks", "craft-wooden-pickaxe",
			"craft-wooden-axe", "craft-wooden-shovel", "craft-wooden-hoe", "craft-wooden-sword", "craft-wooden-spear",
			"craft-bowl", "craft-chest", "craft-barrel", "craft-composter", "craft-ladder", "craft-boat");
		// Cobblestone needs a wooden pickaxe, which is quick
		crafted(SURFACE, "craft-stone-pickaxe", "craft-stone-sword", "craft-stone-axe", "craft-stone-shovel",
			"craft-stone-hoe", "craft-stone-spear", "craft-furnace", "craft-smoker");
		crafted(COAL, "craft-torch", "craft-campfire");
		crafted(GLASS, "craft-glass");
		crafted(SURFACE.smeltMany(), "craft-glass-pane");
		// A cow drops one leather on average: four or five for boots and a helmet, seven or eight for the rest
		crafted(LEATHER.many(), "craft-leather-helmet", "craft-leather-boots");
		crafted(new Cost(5), "craft-leather-chestplate", "craft-leather-leggings");
		crafted(LEATHER, "craft-item-frame");
		crafted(WOOL, "craft-painting");
		crafted(STRING, "craft-fishing-rod");
		crafted(STRING.many(), "craft-bow");
		// Copper: near the surface, but smelted
		crafted(COPPER_INGOT, "craft-copper-sword", "craft-copper-shovel", "craft-copper-pickaxe", "craft-copper-axe",
			"craft-copper-hoe", "craft-copper-spear", "craft-lightning-rod");
		crafted(COPPER_INGOT.many(), "craft-copper-helmet", "craft-copper-boots");
		crafted(LOCAL.smeltLots(), "craft-copper-chestplate", "craft-copper-leggings");
		// Clay: bricks are smelted clay balls
		crafted(CLAY.smelt(), "craft-brick");
		crafted(CLAY.smeltMany(), "craft-bricks", "craft-flower-pot");
		crafted(SMOOTH_STONE, "craft-armor-stand");
		crafted(LOCAL.many(), "craft-mushroom-stew");
		// Iron: underground and smelted; armour and blocks need four or more ingots, some six or more
		crafted(IRON_INGOT, "craft-iron-sword", "craft-iron-pickaxe", "craft-iron-axe", "craft-iron-shovel",
			"craft-iron-hoe", "craft-iron-spear", "craft-iron-bucket", "craft-shears", "craft-flint-and-steel",
			"craft-shield", "craft-lantern", "craft-iron-chain");
		crafted(IRON_INGOT.many(), "craft-iron-helmet", "craft-iron-boots", "craft-iron-trapdoor", "craft-minecart");
		crafted(IRON_INGOT.many().many(), "craft-iron-chestplate", "craft-iron-leggings", "craft-iron-door",
			"craft-iron-bars");
		crafted(IRON_INGOT.many().and(SMOOTH_STONE), "craft-blast-furnace");
		crafted(IRON_INGOT.many().and(REDSTONE), "craft-compass");
		// Gold: deep, needs an iron pickaxe and smelted; armour needs five or more ingots
		crafted(GOLD_INGOT, "craft-golden-sword", "craft-golden-pickaxe", "craft-golden-axe", "craft-golden-shovel",
			"craft-golden-hoe", "craft-golden-spear");
		crafted(GOLD_INGOT.many(), "craft-golden-helmet", "craft-golden-chestplate", "craft-golden-leggings",
			"craft-golden-boots");
		crafted(GOLD_INGOT.many().and(REDSTONE), "craft-clock");
		crafted(DIAMOND, "craft-diamond-sword", "craft-diamond-pickaxe", "craft-diamond-axe", "craft-diamond-shovel",
			"craft-diamond-hoe", "craft-diamond-spear");
		// Villages: hay bales for straw beds, wheat for bread
		crafted(VILLAGE, "craft-straw-bed", "craft-bread");
		// Bamboo (jungle) and string
		crafted(LOCAL.and(STRING), "craft-scaffolding");
		// Five gunpowder means five creepers; three books mean three cows and nine sugar cane; an amethyst geode
		// has to be found underground; a cake needs three buckets of milk, an egg, sugar and wheat.
		crafted(new Cost(5), "craft-tnt", "craft-bookshelf", "craft-spyglass");
		crafted(new Cost(6), "craft-cake");

		// Stone catalog. Stone is smelted from cobblestone: one block is one smelt, slabs need three and stairs and
		// bricks four or more; smooth stone is smelted twice.
		stone(STONE, "stone");
		stone(SURFACE.smeltMany(), "stone_slab", "stone_stairs", "smooth_stone", "smooth_stone_slab", "stone_bricks",
			"stone_brick_slab", "stone_brick_stairs", "stone_brick_wall", "chiseled_stone_bricks");
		stone(SURFACE.smeltMany().step(), "cracked_stone_bricks");
		// Mossy: vines from jungles and swamps, cut with shears, on top of stone bricks.
		stone(SURFACE.smeltMany().and(LOCAL.and(IRON_INGOT)), "mossy_stone_bricks", "mossy_stone_brick_slab",
			"mossy_stone_brick_stairs", "mossy_stone_brick_wall");
		// Granite, diorite and andesite are in exposed stone everywhere and need no furnace.
		for (String rock : new String[] {"granite", "diorite", "andesite"}) {
			stone(LOCAL, rock + "_slab", rock + "_stairs", rock + "_wall", "polished_" + rock,
				"polished_" + rock + "_slab", "polished_" + rock + "_stairs");
		}
		// Deepslate and tuff are below about Y=8: dig down, then craft (polished, bricks, tiles are each one more
		// click in the grid). Deepslate itself and the cracked forms are smelted.
		stone(UNDERGROUND, "cobbled_deepslate_slab", "cobbled_deepslate_stairs", "cobbled_deepslate_wall",
			"polished_deepslate", "polished_deepslate_slab", "polished_deepslate_stairs", "polished_deepslate_wall",
			"deepslate_bricks", "deepslate_brick_slab", "deepslate_brick_stairs", "deepslate_brick_wall",
			"deepslate_tiles", "deepslate_tile_slab", "deepslate_tile_stairs", "deepslate_tile_wall",
			"chiseled_deepslate", "tuff_slab", "tuff_stairs", "tuff_wall", "polished_tuff", "polished_tuff_slab",
			"polished_tuff_stairs", "polished_tuff_wall", "tuff_bricks", "tuff_brick_slab", "tuff_brick_stairs",
			"tuff_brick_wall", "chiseled_tuff", "chiseled_tuff_bricks");
		stone(UNDERGROUND.smelt(), "deepslate", "cracked_deepslate_bricks", "cracked_deepslate_tiles");
		// Mud (mangrove swamp, or water on dirt) packed with wheat, then crafted into bricks.
		stone(LOCAL.and(LOCAL).step(), "mud_bricks", "mud_brick_slab", "mud_brick_stairs", "mud_brick_wall");
		// Terracotta: natural in badlands, otherwise a smelted clay block.
		crafted(TERRACOTTA, "craft-terracotta");
		basic(TERRACOTTA, "terracotta");
	}

	private static void basic(Cost cost, String... subjects) {
		for (String subject : subjects) BASIC.put(subject, cost);
	}

	private static void crafted(Cost cost, String... ids) {
		for (String id : ids) CRAFTED.put(id, cost);
	}

	private static void stone(Cost cost, String... paths) {
		for (String path : paths) STONE_BLOCKS.put(path, cost);
	}

	/** Cost of a {@link BasicTaskCatalog} task: breaking poplar leaves needs no shears, unlike having the block. */
	static Cost basic(String subject, String action) {
		return subject.endsWith("-poplar-leaves") && action.equals("mine") ? LOCAL : basic(subject);
	}

	/** Cost of a {@link BasicTaskCatalog} subject, or null if it is not listed. */
	public static Cost basic(String subject) {
		return BASIC.get(subject);
	}

	/** Cost of a stone catalog item path, or null if it is not listed. */
	public static Cost stone(String path) {
		return STONE_BLOCKS.get(path);
	}

	/** Cost of a craft or smelt task id, or null if it is not listed. */
	public static Cost crafted(String taskId) {
		Cost cost = CRAFTED.get(taskId);
		if (cost != null) return cost;
		if (taskId.startsWith("craft-bed-")) {
			// Three wool (three sheep, or one sheep sheared) and planks; a coloured bed also needs one dye.
			String colour = taskId.substring("craft-bed-".length());
			return colour.equals(ColourTaskCatalog.ANY) ? WOOL.many() : dyedWool(WOOL.many(), colour);
		}
		if (taskId.startsWith("craft-wood-") || taskId.startsWith("craft-wooden-")) {
			// Hanging signs need chains (iron); the rest is planks, sticks or stripped logs.
			return taskId.endsWith("hanging-sign") ? IRON_INGOT : SURFACE;
		}
		return null;
	}

	/** The colour families of {@link ColourTaskCatalog}, by family id (e.g. "concrete-powder"). */
	public static Cost coloured(String family, String colour) {
		boolean any = colour.equals(ColourTaskCatalog.ANY);
		return switch (family) {
			// Wool from sheep; slabs, stairs, cushions and beds need three or more wool.
			case "wool", "carpet" -> any ? WOOL : dyedWool(WOOL, colour);
			case "wool-slab", "wool-stairs", "cushion" -> any ? WOOL.many() : dyedWool(WOOL.many(), colour);
			// Four sand and four gravel are everywhere; the dye is the work. Concrete then needs water.
			case "concrete-powder" -> any ? dye("white") : dyed(SURFACE, colour);
			case "concrete", "concrete-slab", "concrete-stairs" -> (any ? dye("white") : dyed(SURFACE, colour)).step();
			// Eight smelted sand around one dye.
			case "stained-glass" -> any ? SURFACE.smeltLots() : dyed(SURFACE.smeltLots(), colour);
			// Eight terracotta (32 clay balls, smelted) around one dye; glazed terracotta is smelted again.
			case "dyed-terracotta" -> any ? CLAY.smeltLots() : dyed(CLAY.smeltLots(), colour);
			case "glazed-terracotta" -> (any ? CLAY.smeltLots() : dyed(CLAY.smeltLots(), colour))
				.smelt();
			default -> throw new IllegalArgumentException("Unknown colour family: " + family);
		};
	}
}
