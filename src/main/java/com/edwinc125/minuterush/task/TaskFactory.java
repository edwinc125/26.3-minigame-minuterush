package com.edwinc125.minuterush.task;

import java.util.Random;
import java.util.Set;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.stats.Stats;

public final class TaskFactory {
	private TaskFactory() {}

	public static MinuteRushTask next(ServerLevel level, Random random) {
		return next(level, random, Set.of()).task();
	}

	public static Selection next(ServerLevel level, Random random, Set<String> recent) {
		return next(level, random, recent, true);
	}

	public static Selection next(ServerLevel level, Random random, Set<String> recent, boolean allowPlayerInteraction) {
		return next(level, random, recent, allowPlayerInteraction, id -> true);
	}

	public static Selection next(ServerLevel level, Random random, Set<String> recent, boolean allowPlayerInteraction,
			java.util.function.Predicate<String> possible) {
		return next(level, random, recent, allowPlayerInteraction, possible, null);
	}

	/**
	 * @param possible whether a task can be done in the current arena (see TaskRequirements)
	 * @param mix      how likely each difficulty tier is; null picks from the whole pool by task weight alone
	 */
	public static Selection next(ServerLevel level, Random random, Set<String> recent, boolean allowPlayerInteraction,
			java.util.function.Predicate<String> possible, DifficultyMix mix) {
		return next(level, random, recent, Set.of(), allowPlayerInteraction, possible, mix);
	}

	public static Selection next(ServerLevel level, Random random, Set<String> recent, Set<String> completed,
			boolean allowPlayerInteraction, java.util.function.Predicate<String> possible, DifficultyMix mix) {
		return nextMatching(level, random, recent, completed, allowPlayerInteraction,
			selection -> possible.test(selection.id()), mix);
	}

	/** As {@link #next}, with a test that can also look at a task's difficulty. */
	public static Selection nextMatching(ServerLevel level, Random random, Set<String> recent, Set<String> completed,
			boolean allowPlayerInteraction, java.util.function.Predicate<Selection> possible, DifficultyMix mix) {
		return nextMatching(level, random, recent, completed, allowPlayerInteraction, possible, mix, id -> 0);
	}

	/**
	 * As above, picking from the tasks that resemble their neighbours least.
	 *
	 * @param recent    keys ({@link TaskVariety#key}) of tasks to avoid while others are left
	 * @param completed keys of tasks to avoid even when that means giving a recent one
	 * @param clash     how much a task resembles its neighbours (see {@link TaskVariety#clash}); the lowest are picked from
	 */
	public static Selection nextMatching(ServerLevel level, Random random, Set<String> recent, Set<String> completed,
			boolean allowPlayerInteraction, java.util.function.Predicate<Selection> possible, DifficultyMix mix,
			java.util.function.ToIntFunction<String> clash) {
		List<Selection> candidates = all(level, random);
		if (!allowPlayerInteraction) {
			candidates.removeIf(selection -> isPlayerTask(selection.id()));
		}
		candidates.removeIf(selection -> !possible.test(selection));
		List<Selection> available = TaskSelection.eligible(candidates,
			selection -> TaskVariety.key(selection.id()), completed, recent);
		if (mix == null) {
			return chooseVaried(random, available, clash);
		}
		// Pick a tier by the mix's percentages, then a task inside it by the usual weights. Tiers with no
		// available task drop out and the others share their percentage.
		java.util.Map<DifficultyMix.Tier, List<Selection>> byTier = new java.util.EnumMap<>(DifficultyMix.Tier.class);
		for (Selection selection : available) {
			DifficultyMix.Tier tier = DifficultyMix.Tier.of(selection.difficulty());
			if (mix.share(tier) > 0) {
				byTier.computeIfAbsent(tier, ignored -> new ArrayList<>()).add(selection);
			}
		}
		if (byTier.isEmpty()) {
			return chooseVaried(random, available, clash);
		}
		DifficultyMix.Tier tier = TaskSelection.chooseWeighted(random, List.copyOf(byTier.keySet()), mix::share);
		return chooseVaried(random, byTier.get(tier), clash);
	}

	private static Selection chooseVaried(Random random, List<Selection> candidates,
			java.util.function.ToIntFunction<String> clash) {
		return TaskSelection.chooseWeighted(random,
			TaskSelection.leastClashing(candidates, selection -> clash.applyAsInt(selection.id())));
	}

	/** Every task in the pool, before arena, player-count, recency and difficulty filtering. */
	static List<Selection> all(ServerLevel level) {
		return all(level, new Random());
	}

	private static List<Selection> all(ServerLevel level, Random random) {
		List<Selection> candidates = new ArrayList<>();
		addBasicTasks(level, candidates, random);
		addLegacyTasks(level, candidates);
		addDeathTasks(candidates);
		addQuickfireTasks(candidates, random);
		addMathTasks(candidates, random);
		addSurvivalTasks(candidates);
		candidates.addAll(BiomeCatalog.selections());
		return candidates;
	}

	/**
	 * Tasks that need another player (hit, kill, interact, hit with a tool, hook). They turn on glowing and
	 * keepInventory for the round, and are skipped when only one player is in the match.
	 */
	public static boolean isPlayerTask(String id) {
		return id != null && id.contains("-player");
	}

	public static List<Selection> category(ServerLevel level, String category) {
		List<Selection> selections = new ArrayList<>();
		switch (category) {
			case "basic" -> addBasicTasks(level, selections, new Random());
			case "movement" -> movement(selections);
			case "crafting" -> {
				addLegacyTasks(level, selections);
				selections.removeIf(selection -> !"crafting".equals(selection.actionType()));
			}
			case "combat" -> {
				addLegacyTasks(level, selections);
				selections.removeIf(selection -> !isCombat(selection.id()));
			}
			case "interactive" -> {
				addLegacyTasks(level, selections);
				selections.removeIf(selection -> !"interactive".equals(selection.actionType()));
			}
			case "death" -> addDeathTasks(selections);
			case "quickfire" -> addQuickfireTasks(selections, new Random());
			case "survival" -> addSurvivalTasks(selections);
			case "biomes" -> selections.addAll(BiomeCatalog.selections());
			case "maths" -> addMathTasks(selections, new Random());
			default -> {
				return List.of();
			}
		}
		return List.copyOf(selections);
	}

	private static boolean isCombat(String id) {
		return id.startsWith("hit-") || id.startsWith("kill-")
			|| id.equals("critical-hit") || id.endsWith("-damage")
			|| id.equals("block-attack-shield") || id.endsWith("-hit");
	}

	private static void addBasicTasks(ServerLevel level, List<Selection> candidates, Random random) {
		for (BasicTaskCatalog.Entry entry : BasicTaskCatalog.entries()) {
			if (entry.block() != null) {
				if (entry.mine()) {
					candidates.add(new Selection("basic:" + entry.id() + ":mine",
						new DigBlockTask(entry.block()), entry.rarityWeight(), "mine"));
				}
				if (entry.place() && entry.placeBlock() != null) {
					candidates.add(new Selection("basic:" + entry.id() + ":place",
						new PlaceBlockTask(entry.placeBlock()), entry.rarityWeight(), "place"));
				}
			}
			if (entry.collect()) {
				String id = "basic:" + entry.id() + ":collect";
				candidates.add(new Selection(id,
					new CollectItemTask(entry.item(), CollectCount.roll(random, TaskDifficulty.of(id))),
					entry.rarityWeight(), "collect"));
			}
			if (entry.hold()) {
				candidates.add(new Selection("basic:" + entry.id() + ":hold",
					new HoldItemTask("Hold " + TaskText.withArticle(entry.id().replace('-', ' ')),
						stack -> stack.is(entry.item())), entry.rarityWeight(), "hold"));
			}
		}
		addColourBlockTasks(candidates);
		for (StoneTaskCatalog.Entry entry : StoneTaskCatalog.entries()) {
			String id = stoneTaskId(entry);
			if (entry.mine()) {
				candidates.add(new Selection(id + ":mine", new DigBlockTask(entry.block()), entry.rarityWeight(), "mine",
					entry.difficulty()));
			}
			if (entry.place()) {
				candidates.add(new Selection(id + ":place", new PlaceBlockTask(entry.block()), entry.rarityWeight(), "place",
					entry.difficulty()));
			}
		}
	}

	private static void addColourBlockTasks(List<Selection> candidates) {
		for (ColourTaskCatalog.Entry entry : ColourTaskCatalog.entries()) {
			switch (entry.action()) {
				case "mine" -> candidates.add(new Selection(entry.id(), new DigBlockTask(entry.block()),
					ColourTaskCatalog.COLOUR_WEIGHT, "mine", entry.difficulty()));
				case "place" -> candidates.add(new Selection(entry.id(), new PlaceBlockTask(entry.block()),
					ColourTaskCatalog.COLOUR_WEIGHT, "place", entry.difficulty()));
				default -> { }
			}
		}
	}

	private static void addColourCraftTasks(List<Selection> candidates) {
		for (ColourTaskCatalog.Entry entry : ColourTaskCatalog.entries()) {
			if (entry.action().equals("craft")) {
				candidates.add(new Selection(entry.id(), new CraftItemTask(entry.item(), entry.family().craft()),
					ColourTaskCatalog.COLOUR_WEIGHT, "crafting", entry.difficulty()));
			}
		}
		for (ColourTaskCatalog.Family family : ColourTaskCatalog.families()) {
			if (family.craft() == null) continue;
			List<Item> items = new ArrayList<>(family.items().asList());
			if (!family.craftWhite()) items.remove(family.items().white());
			String name = family.anyName();
			String prompt = family.craft() + " " + (name.endsWith("stairs") ? name : TaskText.withArticle(name))
				+ " of any colour";
			String id = "colour:" + family.id() + ":" + ColourTaskCatalog.ANY + ":craft";
			candidates.add(new Selection(id, new CraftAnyItemTask(prompt, items), family.anyWeight(),
				"crafting"));
		}
	}

	private static void addStoneCraftTasks(List<Selection> candidates) {
		for (StoneTaskCatalog.Entry entry : StoneTaskCatalog.entries()) {
			if (entry.craft()) {
				candidates.add(new Selection(stoneTaskId(entry) + ":craft",
					new CraftItemTask(entry.item(), entry.make().verb()), entry.rarityWeight(), "crafting",
					entry.difficulty()));
			}
		}
	}

	private static String stoneTaskId(StoneTaskCatalog.Entry entry) {
		return "stone:" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(entry.item()).getPath();
	}

	private static void addLegacyTasks(ServerLevel level, List<Selection> candidates) {
		craft(candidates, "craft-stick", Items.STICK, 1.25);
		craft(candidates, "craft-crafting-table", Items.CRAFTING_TABLE, 1.25);
		craft(candidates, "craft-oak-planks", Items.OAK_PLANKS, 1.25);
		craft(candidates, "craft-wooden-pickaxe", Items.WOODEN_PICKAXE, 1.25);
		craft(candidates, "craft-wooden-axe", Items.WOODEN_AXE, 1.25);
		craft(candidates, "craft-wooden-shovel", Items.WOODEN_SHOVEL, 1.25);
		craft(candidates, "craft-wooden-hoe", Items.WOODEN_HOE, 1.0);
		craft(candidates, "craft-wooden-sword", Items.WOODEN_SWORD, 1.0);
		craft(candidates, "craft-wooden-spear", Items.WOODEN_SPEAR, 1.0);
		craft(candidates, "craft-bowl", Items.BOWL, 1.0);
		craft(candidates, "craft-chest", Items.CHEST, 1.0);
		craft(candidates, "craft-torch", Items.TORCH, 1.25);
		craft(candidates, "craft-stone-pickaxe", Items.STONE_PICKAXE, 1.0);
		craft(candidates, "craft-stone-sword", Items.STONE_SWORD, 1.0);
		craft(candidates, "craft-stone-axe", Items.STONE_AXE, 1.0);
		craft(candidates, "craft-stone-shovel", Items.STONE_SHOVEL, 1.0);
		craft(candidates, "craft-stone-hoe", Items.STONE_HOE, 1.0);
		craft(candidates, "craft-stone-spear", Items.STONE_SPEAR, 1.0);
		craft(candidates, "craft-furnace", Items.FURNACE, 1.0);
		craft(candidates, "craft-leather-helmet", Items.LEATHER_HELMET, 1.0);
		craft(candidates, "craft-leather-chestplate", Items.LEATHER_CHESTPLATE, 1.0);
		craft(candidates, "craft-leather-leggings", Items.LEATHER_LEGGINGS, 1.0);
		craft(candidates, "craft-leather-boots", Items.LEATHER_BOOTS, 1.0);
		craft(candidates, "craft-iron-helmet", Items.IRON_HELMET, 0.75);
		craft(candidates, "craft-iron-chestplate", Items.IRON_CHESTPLATE, 0.75);
		craft(candidates, "craft-iron-leggings", Items.IRON_LEGGINGS, 0.75);
		craft(candidates, "craft-iron-boots", Items.IRON_BOOTS, 0.75);
		craft(candidates, "craft-iron-sword", Items.IRON_SWORD, 0.75);
		craft(candidates, "craft-iron-pickaxe", Items.IRON_PICKAXE, 0.75);
		craft(candidates, "craft-iron-axe", Items.IRON_AXE, 0.75);
		craft(candidates, "craft-iron-shovel", Items.IRON_SHOVEL, 0.75);
		craft(candidates, "craft-iron-hoe", Items.IRON_HOE, 0.75);
		craft(candidates, "craft-iron-spear", Items.IRON_SPEAR, 0.75);
		craft(candidates, "craft-iron-bucket", Items.BUCKET, 0.75);
		craft(candidates, "craft-shears", Items.SHEARS, 0.75);
		craft(candidates, "craft-flint-and-steel", Items.FLINT_AND_STEEL, 0.75);
		craft(candidates, "craft-copper-sword", Items.COPPER_SWORD, 0.75);
		craft(candidates, "craft-copper-shovel", Items.COPPER_SHOVEL, 0.75);
		craft(candidates, "craft-copper-pickaxe", Items.COPPER_PICKAXE, 0.75);
		craft(candidates, "craft-copper-axe", Items.COPPER_AXE, 0.75);
		craft(candidates, "craft-copper-hoe", Items.COPPER_HOE, 0.75);
		craft(candidates, "craft-copper-spear", Items.COPPER_SPEAR, 0.75);
		craft(candidates, "craft-golden-sword", Items.GOLDEN_SWORD, 0.50);
		craft(candidates, "craft-golden-pickaxe", Items.GOLDEN_PICKAXE, 0.50);
		craft(candidates, "craft-golden-axe", Items.GOLDEN_AXE, 0.50);
		craft(candidates, "craft-golden-shovel", Items.GOLDEN_SHOVEL, 0.50);
		craft(candidates, "craft-golden-hoe", Items.GOLDEN_HOE, 0.50);
		craft(candidates, "craft-golden-spear", Items.GOLDEN_SPEAR, 0.50);
		craft(candidates, "craft-golden-helmet", Items.GOLDEN_HELMET, 0.50);
		craft(candidates, "craft-golden-chestplate", Items.GOLDEN_CHESTPLATE, 0.50);
		craft(candidates, "craft-golden-leggings", Items.GOLDEN_LEGGINGS, 0.50);
		craft(candidates, "craft-golden-boots", Items.GOLDEN_BOOTS, 0.50);
		craft(candidates, "craft-diamond-sword", Items.DIAMOND_SWORD, 0.30);
		craft(candidates, "craft-diamond-pickaxe", Items.DIAMOND_PICKAXE, 0.30);
		craft(candidates, "craft-diamond-axe", Items.DIAMOND_AXE, 0.30);
		craft(candidates, "craft-diamond-shovel", Items.DIAMOND_SHOVEL, 0.30);
		craft(candidates, "craft-diamond-hoe", Items.DIAMOND_HOE, 0.30);
		craft(candidates, "craft-diamond-spear", Items.DIAMOND_SPEAR, 0.30);
		craft(candidates, "craft-smoker", Items.SMOKER, 0.75);
		craft(candidates, "craft-blast-furnace", Items.BLAST_FURNACE, 0.50);
		craft(candidates, "craft-campfire", Items.CAMPFIRE, 0.75);
		craft(candidates, "craft-barrel", Items.BARREL, 1.0);
		craft(candidates, "craft-composter", Items.COMPOSTER, 1.0);
		craft(candidates, "craft-copper-helmet", Items.COPPER_HELMET, 0.75);
		craft(candidates, "craft-copper-chestplate", Items.COPPER_CHESTPLATE, 0.75);
		craft(candidates, "craft-copper-leggings", Items.COPPER_LEGGINGS, 0.75);
		craft(candidates, "craft-copper-boots", Items.COPPER_BOOTS, 0.75);
		craft(candidates, "craft-lightning-rod", Items.LIGHTNING_ROD.asList().get(0), 0.75);
		craft(candidates, "craft-iron-door", Items.IRON_DOOR, 0.75);
		craft(candidates, "craft-iron-trapdoor", Items.IRON_TRAPDOOR, 0.75);
		craft(candidates, "craft-iron-bars", Items.IRON_BARS, 0.75);
		craft(candidates, "craft-minecart", Items.MINECART, 0.75);
		// Ids by colour (e.g. "craft-bed-light_blue") so TaskRequirements can require each dye's biome. Each
		// colour is rare; "any colour" carries most of the weight, so beds don't crowd out other tasks.
		for (net.minecraft.world.item.DyeColor color : net.minecraft.world.item.DyeColor.values()) {
			craft(candidates, "craft-bed-" + color.getName(), Items.BED.pick(color), 0.10);
		}
		candidates.add(new Selection("craft-bed-any", new CraftAnyItemTask("Craft a bed of any colour",
			Items.BED.asList()), 0.60, "crafting"));
		craft(candidates, "craft-straw-bed", Items.STRAW_BED, 0.50);
		// More everyday crafting and smelting
		craft(candidates, "craft-ladder", Items.LADDER, 1.0);
		candidates.add(new Selection("craft-boat", new CraftAnyItemTask("Craft a boat or raft of any type", List.of(
			Items.OAK_BOAT, Items.SPRUCE_BOAT, Items.BIRCH_BOAT, Items.JUNGLE_BOAT, Items.ACACIA_BOAT,
			Items.CHERRY_BOAT, Items.DARK_OAK_BOAT, Items.PALE_OAK_BOAT, Items.MANGROVE_BOAT, Items.POPLAR_BOAT,
			Items.BAMBOO_RAFT)), 0.75, "crafting"));
		candidates.add(new Selection("craft-glass", new CraftItemTask(Items.GLASS, "Smelt"), 0.75, "crafting"));
		craft(candidates, "craft-glass-pane", Items.GLASS_PANE, 0.50);
		candidates.add(new Selection("craft-brick", new CraftItemTask(Items.BRICK, "Smelt"), 0.50, "crafting"));
		craft(candidates, "craft-bricks", Items.BRICKS, 0.40);
		craft(candidates, "craft-flower-pot", Items.FLOWER_POT, 0.40);
		candidates.add(new Selection("craft-terracotta", new CraftItemTask(Items.TERRACOTTA, "Smelt"), 0.40,
			"crafting"));
		craft(candidates, "craft-mushroom-stew", Items.MUSHROOM_STEW, 0.50);
		craft(candidates, "craft-painting", Items.PAINTING, 0.50);
		craft(candidates, "craft-item-frame", Items.ITEM_FRAME, 0.50);
		craft(candidates, "craft-fishing-rod", Items.FISHING_ROD, 0.50);
		craft(candidates, "craft-bow", Items.BOW, 0.50);
		craft(candidates, "craft-armor-stand", Items.ARMOR_STAND, 0.40);
		craft(candidates, "craft-shield", Items.SHIELD, 0.50);
		craft(candidates, "craft-lantern", Items.LANTERN, 0.50);
		craft(candidates, "craft-iron-chain", Items.IRON_CHAIN, 0.40);
		craft(candidates, "craft-bread", Items.BREAD, 0.50);
		craft(candidates, "craft-scaffolding", Items.SCAFFOLDING, 0.40);
		craft(candidates, "craft-compass", Items.COMPASS, 0.30);
		craft(candidates, "craft-clock", Items.CLOCK, 0.30);
		craft(candidates, "craft-tnt", Items.TNT, 0.30);
		craft(candidates, "craft-bookshelf", Items.BOOKSHELF, 0.30);
		craft(candidates, "craft-spyglass", Items.SPYGLASS, 0.30);
		craft(candidates, "craft-cake", Items.CAKE, 0.30);

		craftWoodVariants(candidates);
		addStoneCraftTasks(candidates);
		addColourCraftTasks(candidates);
		candidates.add(new Selection("hit-cow", new EntityEventTask("hit:cow", "Hit a cow")));
		candidates.add(new Selection("hit-player", new EntityEventTask("hit:player", "Hit another player")));
		// Lower weight so the seven variants together don't crowd out other tasks.
		playerToolHit(candidates, "sword", "Hit another player with a sword");
		playerToolHit(candidates, "axe", "Hit another player with an axe");
		playerToolHit(candidates, "shovel", "Hit another player with a shovel");
		playerToolHit(candidates, "pickaxe", "Hit another player with a pickaxe");
		playerToolHit(candidates, "hoe", "Hit another player with a hoe");
		playerToolHit(candidates, "spear", "Hit another player with a spear");
		candidates.add(new Selection("hit-player-fishing-rod",
			new EntityEventTask("hook:player", "Hook another player with a fishing rod"), 0.4, "interactive"));
		candidates.add(new Selection("hit-pig", new EntityEventTask("hit:pig", "Hit a pig")));
		candidates.add(new Selection("hit-sheep", new EntityEventTask("hit:sheep", "Hit a sheep")));
		candidates.add(new Selection("hit-chicken", new EntityEventTask("hit:chicken", "Hit a chicken")));
		candidates.add(new Selection("hit-zombie", new EntityEventTask("hit:zombie", "Hit a zombie")));
		candidates.add(new Selection("hit-skeleton", new EntityEventTask("hit:skeleton", "Hit a skeleton")));
		candidates.add(new Selection("hit-creeper", new EntityEventTask("hit:creeper", "Hit a creeper")));
		candidates.add(new Selection("critical-hit", new EntityEventTask("combat:critical", "Land a critical hit (attack while falling)")));
		candidates.add(new Selection("fall-damage", new EntityEventTask("damage:fall", "Take fall damage")));
		candidates.add(new Selection("cactus-damage", new EntityEventTask("damage:cactus", "Take cactus damage")));
		candidates.add(new Selection("kill-hostile-mob", new EntityEventTask("kill:hostile", "Kill any hostile mob")));
		candidates.add(new Selection("kill-animal", new EntityEventTask("kill:animal", "Kill any animal")));
		candidates.add(new Selection("milk-cow", new EntityEventTask("use:milk-cow", "Milk a cow")));
		candidates.add(new Selection("block-attack-shield",
			new EntityEventTask("combat:shield-block", "Block an attack with a shield")));
		event(candidates, "projectile-damage", "damage:projectile", "Take projectile damage");
		event(candidates, "fire-damage", "damage:fire", "Take fire damage");
		event(candidates, "lava-damage", "damage:lava", "Take lava damage and survive");
		event(candidates, "sweet-berry-damage", "damage:sweet-berry", "Take sweet berry bush damage");
		event(candidates, "sprint-hit", "combat:sprint-hit", "Hit a mob or player while sprinting");
		event(candidates, "crouch-hit", "combat:crouch-hit", "Hit a mob or player while crouching");
		event(candidates, "kill-zombie", "kill:zombie", "Kill a zombie");
		event(candidates, "kill-skeleton", "kill:skeleton", "Kill a skeleton");
		event(candidates, "kill-creeper", "kill:creeper", "Kill a creeper");
		event(candidates, "kill-cow", "kill:cow", "Kill a cow");
		event(candidates, "kill-player", "kill:player", "Kill another player");
		event(candidates, "kill-pig", "kill:pig", "Kill a pig");
		event(candidates, "kill-sheep", "kill:sheep", "Kill a sheep");
		event(candidates, "kill-chicken", "kill:chicken", "Kill a chicken");
		event(candidates, "hit-spider", "hit:spider", "Hit a spider");
		event(candidates, "hit-enderman", "hit:enderman", "Hit an enderman");
		event(candidates, "hit-villager", "hit:villager", "Hit a villager");
		event(candidates, "feed-cow", "feed:cow", "Feed a cow");
		event(candidates, "feed-pig", "feed:pig", "Feed a pig");
		event(candidates, "feed-sheep", "feed:sheep", "Feed a sheep");
		event(candidates, "feed-chicken", "feed:chicken", "Feed a chicken");
		event(candidates, "feed-cat", "feed:cat", "Feed a cat");
		event(candidates, "place-crouching", "block:place:crouch", "Place a block while crouching");
		event(candidates, "break-crouching", "block:break:crouch", "Break a block while crouching");
		event(candidates, "open-door", "block:open:door", "Open a door");
		event(candidates, "open-trapdoor", "block:open:trapdoor", "Open a trapdoor");
		event(candidates, "toggle-campfire", "block:use:campfire", "Right-click a campfire");
		event(candidates, "enter-vehicle", "vehicle:enter", "Enter a vehicle");
		event(candidates, "exit-vehicle", "vehicle:exit", "Exit a vehicle");
		event(candidates, "climb-ladder", "climb:ladder", "Climb a ladder");
		event(candidates, "climb-scaffolding", "climb:scaffolding", "Climb scaffolding");
		event(candidates, "climb-vines", "climb:vines", "Climb vines");
		event(candidates, "drop-item", "inventory:drop", "Drop an item");
		event(candidates, "swap-offhand", "inventory:swap-offhand", "Swap an item to the offhand");
		// Item tasks count vanilla's "item used" stat, which only rises when the item actually works
		// (arrow fired, projectile thrown, block tilled/lit, map created, ...) and also counts in creative.
		// The event key covers uses that vanilla does not track as a stat (see MinuteRushMod).
		itemUse(candidates, "shoot-bow", "Shoot a bow", null, Items.BOW);
		itemUse(candidates, "fire-crossbow", "Fire a crossbow", null, Items.CROSSBOW);
		itemUse(candidates, "throw-snowball", "Throw a snowball", null, Items.SNOWBALL);
		itemUse(candidates, "throw-egg", "Throw an egg", null, Items.EGG, Items.BLUE_EGG, Items.BROWN_EGG);
		itemUse(candidates, "use-fishing-rod", "Use a fishing rod", null, Items.FISHING_ROD);
		itemUse(candidates, "use-flint-and-steel", "Use flint and steel", "use:flint-and-steel", Items.FLINT_AND_STEEL);
		itemUse(candidates, "use-shears", "Use shears", "use:shears", Items.SHEARS);
		itemUse(candidates, "use-hoe", "Till dirt or grass with a hoe", "use:hoe", Items.WOODEN_HOE, Items.STONE_HOE,
			Items.COPPER_HOE, Items.IRON_HOE, Items.GOLDEN_HOE, Items.DIAMOND_HOE, Items.NETHERITE_HOE);
		itemUse(candidates, "use-bucket", "Fill or empty a bucket", "use:bucket", Items.BUCKET, Items.WATER_BUCKET,
			Items.LAVA_BUCKET);
		itemUse(candidates, "use-lead", "Use a lead", "use:lead", Items.LEAD);
		itemUse(candidates, "use-map", "Make a new map (use an empty map)", null, Items.MAP);
		event(candidates, "use-shield", "use:shield", "Raise a shield");
		event(candidates, "break-leaves", "block:break:leaves", "Break leaves");
		event(candidates, "break-torch", "block:break:torch", "Break a torch");
		event(candidates, "break-door", "block:break:door", "Break a door");
		event(candidates, "break-bed", "block:break:bed", "Break a bed");
		event(candidates, "place-sign", "block:place:sign", "Place a sign");
		event(candidates, "place-banner", "block:place:banner", "Place a banner");
		event(candidates, "place-flower-pot", "block:place:flower-pot", "Place a flower pot");
		// Seeds only have one use (planting), so their "item used" stat counts plantings. Carrots and potatoes
		// can also be eaten, which raises the same stat, so those are detected by MinuteRushMod instead.
		itemUse(candidates, "plant-seed", "Plant a seed, carrot or potato", "block:place:seed", Items.WHEAT_SEEDS,
			Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD);
		event(candidates, "harvest-crop", "block:break:crop", "Harvest a fully grown crop");
		event(candidates, "ring-bell", "block:use:bell", "Ring a bell");
		event(candidates, "press-button-use", "block:use:button", "Press a button");
		event(candidates, "pull-lever-use", "block:use:lever", "Pull a lever");
		event(candidates, "use-crafting-table", "block:use:crafting_table", "Use a crafting table");
		event(candidates, "hit-horse", "hit:horse", "Hit a horse");
		event(candidates, "kill-spider", "kill:spider", "Kill a spider");
		event(candidates, "kill-enderman", "kill:enderman", "Kill an enderman");
		event(candidates, "kill-villager", "kill:villager", "Kill a villager");
		event(candidates, "light-campfire", "block:campfire:light", "Light a campfire");
		event(candidates, "extinguish-campfire", "block:campfire:extinguish", "Extinguish a campfire");
		event(candidates, "enter-water", "environment:enter-water", "Enter water");
		event(candidates, "exit-water", "environment:exit-water", "Exit water");
		event(candidates, "stand-powder-snow", "environment:powder-snow", "Stand in powder snow");
		stat(candidates, "submerge-underwater", "Move while fully underwater", Stats.CUSTOM, Stats.WALK_UNDER_WATER_ONE_CM, 1);
		// Sprint-swimming counts as swimming, not as moving underwater, in vanilla's stats; accept both.
		candidates.add(new Selection("swim-underwater", new StatTask("Swim 1 block underwater", blocks(1),
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.WALK_UNDER_WATER_ONE_CM)
				+ (player.isUnderWater() ? player.getStats().getValue(Stats.CUSTOM, Stats.SWIM_ONE_CM) : 0)),
			1.0, "movement"));
		stat(candidates, "crouch-walk", "Crouch-walk 10 blocks", Stats.CUSTOM, Stats.CROUCH_ONE_CM, 1000);
		stat(candidates, "fall-five-blocks", "Fall 5 blocks in total", Stats.CUSTOM, Stats.FALL_ONE_CM, 500);
		stat(candidates, "ride-boat", "Row a boat", Stats.CUSTOM, Stats.BOAT_ONE_CM, 1);
		// Vanilla's climb stat only counts ladders, vines, scaffolding and other climbable blocks.
		stat(candidates, "climb-anything", "Climb 5 blocks up a ladder, vines or scaffolding", Stats.CUSTOM,
			Stats.CLIMB_ONE_CM, 500);
		candidates.add(new Selection("eat-rotten-flesh", new ConsumeItemTask(Items.ROTTEN_FLESH)));
		candidates.add(new Selection("eat-spider-eye", new ConsumeItemTask(Items.SPIDER_EYE)));
		candidates.add(new Selection("eat-suspicious-stew", new ConsumeItemTask(Items.SUSPICIOUS_STEW)));
		candidates.add(new Selection("eat-poisonous-potato", new ConsumeItemTask(Items.POISONOUS_POTATO)));
		candidates.add(new Selection("eat-pufferfish", new ConsumeItemTask(Items.PUFFERFISH)));
		candidates.add(new Selection("drink-milk", new ConsumeItemTask(Items.MILK_BUCKET)));
		candidates.add(new Selection("drink-potion", new ConsumeItemTask(Items.POTION, true)));
		candidates.add(new Selection("consume-honey-bottle", new ConsumeItemTask(Items.HONEY_BOTTLE)));
		candidates.add(new Selection("open-chest", new InteractionTask(InteractionTask.Kind.BLOCK, "chest", 1)));
		candidates.add(new Selection("open-barrel", new InteractionTask(InteractionTask.Kind.BLOCK, "barrel", 1)));
		candidates.add(new Selection("open-furnace", new InteractionTask(InteractionTask.Kind.BLOCK, "furnace", 1)));
		candidates.add(new Selection("open-crafting-table", new InteractionTask(InteractionTask.Kind.BLOCK, "crafting_table", 1)));
		candidates.add(new Selection("press-button", new InteractionTask(InteractionTask.Kind.BLOCK, "button", 1)));
		candidates.add(new Selection("pull-lever", new InteractionTask(InteractionTask.Kind.BLOCK, "lever", 1)));
		candidates.add(new Selection("step-on-pressure-plate",
			new InteractionTask(InteractionTask.Kind.BLOCK, "pressure_plate", 1)));
		candidates.add(new Selection("jump", new JumpTask(), 1.0, "movement"));
		candidates.add(new Selection("jump-count", new StatTask("Jump 3 times", 3,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.JUMP)).counted("jumps", 1), 1.0, "movement"));
		candidates.add(new Selection("hold-tool", new HoldItemTask("Hold a pickaxe", stack ->
			stack.is(Items.WOODEN_PICKAXE) || stack.is(Items.STONE_PICKAXE) || stack.is(Items.IRON_PICKAXE)
				|| stack.is(Items.GOLDEN_PICKAXE) || stack.is(Items.DIAMOND_PICKAXE)
				|| stack.is(Items.NETHERITE_PICKAXE))));
		candidates.add(new Selection("interact-player", new InteractionTask(InteractionTask.Kind.PLAYER, "player", 1), 1.0, "interactive"));
		candidates.add(new Selection("interact-mob", new InteractionTask(InteractionTask.Kind.MOB, "any-mob", 1), 1.0, "interactive"));
		candidates.add(new Selection("interact-block", new InteractionTask(InteractionTask.Kind.BLOCK, "any-block", 1), 1.0, "interactive"));
		movement(candidates);
	}

	private static void addDeathTasks(List<Selection> candidates) {
		death(candidates, "easy-fall", "fall", "Fall to your death");
		death(candidates, "easy-suffocation", "suffocation", "Die by suffocation");
		death(candidates, "easy-drown", "drown", "Drown");
		death(candidates, "easy-fire", "fire", "Die from fire damage");
		death(candidates, "easy-lava", "lava", "Die from lava");
		death(candidates, "easy-hostile", "hostile", "Be killed by a hostile mob");
		for (String mob : List.of("creeper", "zombie", "spider", "skeleton")) {
			death(candidates, "easy-" + mob, "mob:" + mob, "Be killed by a " + mob);
		}
		death(candidates, "medium-enderman", "mob:enderman", "Be killed by an enderman");
		death(candidates, "medium-neutral", "neutral", "Be killed by a neutral mob");
		death(candidates, "medium-pricked", "pricked", "Be pricked to death");
		death(candidates, "hard-warden", "mob:warden", "Be killed by a warden");
		death(candidates, "hard-breeze", "mob:breeze", "Be killed by a breeze");
	}

	private static void death(List<Selection> candidates, String id, String event, String prompt) {
		candidates.add(new Selection("death-" + id, new DeathTask("death:" + event, prompt), 0.5, "death"));
	}

	private static void addQuickfireTasks(List<Selection> candidates, Random random) {
		candidates.add(new Selection("quickfire-look-up", new LookTask(true), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-look-down", new LookTask(false), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-crouch-3", new CrouchTask(3), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-crouch-5", new CrouchTask(5), 0.85, "quickfire"));
		candidates.add(new Selection("quickfire-crouch-7", new CrouchTask(7), 0.70, "quickfire"));
		String number = randomString(random, "0123456789", 10);
		String letters = randomString(random, "abcdefghijklmnopqrstuvwxyz", 10);
		String mixed;
		do {
			mixed = randomString(random, "abcdefghijklmnopqrstuvwxyz0123456789", 10);
		} while (!mixed.matches(".*[a-z].*") || !mixed.matches(".*[0-9].*"));
		String mixedTarget = mixed;
		candidates.add(new Selection("quickfire-type-any", new ChatTask("Type at least 10 characters in chat",
			value -> value.length() >= 10), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-type-number", new ChatTask("Type " + number + " in chat",
			number::equals), 1.0, "quickfire", TaskDifficulty.SIMPLE));
		candidates.add(new Selection("quickfire-type-letters", new ChatTask("Type " + letters + " in chat",
			value -> letters.equalsIgnoreCase(value)), 1.0, "quickfire", TaskDifficulty.SIMPLE));
		candidates.add(new Selection("quickfire-type-alphanumeric", new ChatTask("Type " + mixedTarget + " in chat",
			value -> mixedTarget.equalsIgnoreCase(value)), 1.0, "quickfire", TaskDifficulty.SIMPLE));
		candidates.addAll(TriviaCatalog.generate(random));
		candidates.addAll(WordPuzzles.generate(random));
		candidates.add(new Selection("quickfire-type-biome", new ChatTask(
			"Type the name of the biome you're in (F3 shows it)", (player, typed) -> ChatAnswers.matches(typed,
				List.of(player.level().getBiome(player.blockPosition()).unwrapKey()
					.map(key -> key.identifier().getPath()).orElse("")))), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-type-y", new ChatTask("Type your Y level in chat (F3 shows it)",
			(player, typed) -> {
				// You may move while typing, so one block either way still counts.
				String answer = ChatAnswers.normalise(typed);
				return answer.matches("-?[0-9]{1,3}")
					&& Math.abs(Integer.parseInt(answer) - net.minecraft.util.Mth.floor(player.getY())) <= 1;
			}), 1.0, "quickfire"));
		for (String direction : List.of("north", "south", "east", "west")) {
			candidates.add(new Selection("quickfire-face-" + direction, new FacingTask(direction), 0.4, "quickfire"));
		}
		for (int turns : new int[] {2, 3}) {
			candidates.add(new Selection("quickfire-spin-" + turns + "-cw", new SpinTask(turns, true), 0.35,
				"quickfire"));
			candidates.add(new Selection("quickfire-spin-" + turns + "-ccw", new SpinTask(turns, false), 0.35,
				"quickfire"));
		}
		candidates.add(new Selection("quickfire-look-up-crouch", new LookCrouchTask(), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-enter-other-biome", new BiomeChangeTask(), 1.0, "quickfire"));
		candidates.add(new Selection("quickfire-near-player", new NearPlayerTask(3), 1.0, "quickfire"));
		for (StandCatalog.Entry entry : StandCatalog.entries()) {
			if (entry.id().startsWith("quickfire-")) {
				candidates.add(new Selection(entry.id(), new StandOnTask(entry.prompt(), entry.block()), 0.6,
					"quickfire"));
			}
		}
	}

	/**
	 * Animals, food, sleep, plants and small jobs around the world: breeding, eating and cooking, beds, saplings
	 * and flowers, XP, workstations, villagers and taming.
	 */
	private static void addSurvivalTasks(List<Selection> candidates) {
		// Breeding. Chickens take seeds from grass; cows, sheep and pigs need wheat or carrots (a village).
		candidates.add(new Selection("breed-any", new StatTask("Breed two animals", 1,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.ANIMALS_BRED))));
		event(candidates, "breed-chicken", "breed:chicken", "Breed two chickens");
		event(candidates, "breed-cow", "breed:cow", "Breed two cows");
		event(candidates, "breed-sheep", "breed:sheep", "Breed two sheep");
		event(candidates, "breed-pig", "breed:pig", "Breed two pigs");
		// Eating, from the consume trigger (planting a carrot or potato does not count).
		event(candidates, "eat-any-food", EntityTaskProgress.EAT_ANY_FOOD, "Eat any food");
		eat(candidates, "eat-apple", Items.APPLE, "Eat an apple");
		eat(candidates, "eat-bread", Items.BREAD, "Eat bread");
		eat(candidates, "eat-carrot", Items.CARROT, "Eat a carrot");
		eat(candidates, "eat-potato", Items.POTATO, "Eat a raw potato");
		eat(candidates, "eat-baked-potato", Items.BAKED_POTATO, "Eat a baked potato");
		eat(candidates, "eat-sweet-berries", Items.SWEET_BERRIES, "Eat sweet berries");
		eat(candidates, "eat-melon-slice", Items.MELON_SLICE, "Eat a melon slice");
		eat(candidates, "eat-dried-kelp", Items.DRIED_KELP, "Eat dried kelp");
		candidates.add(new Selection("eat-raw-meat", new EventCountTask("Eat any raw meat", eatEvents(RAW_MEAT))));
		candidates.add(new Selection("eat-cooked-meat", new EventCountTask("Eat any cooked meat",
			eatEvents(COOKED_MEAT))));
		// Cooking: taking cooked food out of a furnace, smoker or blast furnace counts it as crafted.
		candidates.add(new Selection("cook-any-meat", new CraftAnyItemTask(
			"Cook any meat in a furnace or smoker", COOKED_MEAT), 1.0, "crafting"));
		cook(candidates, "cook-beef", Items.COOKED_BEEF, "raw beef");
		cook(candidates, "cook-porkchop", Items.COOKED_PORKCHOP, "raw porkchop");
		cook(candidates, "cook-chicken", Items.COOKED_CHICKEN, "raw chicken");
		cook(candidates, "cook-mutton", Items.COOKED_MUTTON, "raw mutton");
		cook(candidates, "cook-potato", Items.BAKED_POTATO, "potato");
		cook(candidates, "cook-kelp", Items.DRIED_KELP, "kelp");
		cook(candidates, "cook-cod", Items.COOKED_COD, "raw cod");
		cook(candidates, "cook-salmon", Items.COOKED_SALMON, "raw salmon");
		// Beds: sleeping only comes up at night, setting a spawn point only by day (see TaskTiming).
		candidates.add(new Selection("sleep-bed", new StatTask("Sleep in a bed", 1,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.SLEEP_IN_BED))));
		candidates.add(new Selection("sleep-straw-bed", new StatTask("Sleep in a straw bed", 1,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.SLEEP_IN_STRAW_BED))));
		candidates.add(new Selection("set-spawn-bed", new SpawnPointTask()));
		// Plants. The items are found from tags when the task runs, since tags are loaded with the world.
		candidates.add(new Selection("place-any-sapling", new StatTask("Place any sapling", 1,
			player -> itemUseCount(player, null, taggedItems(item -> item.builtInRegistryHolder()
				.is(net.minecraft.tags.ItemTags.SAPLINGS)))), 1.0, "place"));
		candidates.add(new Selection("place-any-flower", new StatTask("Place any flower", 1,
			player -> itemUseCount(player, null, taggedItems(item -> item instanceof net.minecraft.world.item.BlockItem block
				&& block.getBlock().defaultBlockState().is(net.minecraft.tags.BlockTags.SMALL_FLOWERS)))), 1.0, "place"));
		// Experience
		candidates.add(new Selection("earn-xp", new StatTask("Earn any experience", 1,
			player -> player.totalExperience)));
		candidates.add(new Selection("earn-xp-10", new StatTask("Earn 10 experience points", 10,
			player -> player.totalExperience).counted("XP", 1)));
		// Tools on blocks: an axe's or shovel's "used" stat only rises when it changes the block.
		itemUse(candidates, "strip-log", "Strip a log with an axe", null, Items.WOODEN_AXE, Items.STONE_AXE,
			Items.COPPER_AXE, Items.IRON_AXE, Items.GOLDEN_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE);
		itemUse(candidates, "make-path", "Make a dirt path with a shovel", null, Items.WOODEN_SHOVEL,
			Items.STONE_SHOVEL, Items.COPPER_SHOVEL, Items.IRON_SHOVEL, Items.GOLDEN_SHOVEL, Items.DIAMOND_SHOVEL,
			Items.NETHERITE_SHOVEL);
		// Wearing
		candidates.add(new Selection("wear-armour", new WearTask("Put on any piece of armour",
			stack -> stack.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)
				&& !stack.is(Items.CARVED_PUMPKIN) && !stack.is(Items.ELYTRA)
				&& !(stack.getItem() instanceof net.minecraft.world.item.BlockItem))));
		candidates.add(new Selection("wear-carved-pumpkin", new WearTask("Wear a carved pumpkin on your head",
			List.of(net.minecraft.world.entity.EquipmentSlot.HEAD), stack -> stack.is(Items.CARVED_PUMPKIN))));
		// Workstations: vanilla counts opening each one.
		workstation(candidates, "open-loom", "Open a loom", Stats.INTERACT_WITH_LOOM);
		workstation(candidates, "open-grindstone", "Open a grindstone", Stats.INTERACT_WITH_GRINDSTONE);
		workstation(candidates, "open-stonecutter", "Open a stonecutter", Stats.INTERACT_WITH_STONECUTTER);
		workstation(candidates, "open-smithing-table", "Open a smithing table", Stats.INTERACT_WITH_SMITHING_TABLE);
		workstation(candidates, "open-cartography-table", "Open a cartography table",
			Stats.INTERACT_WITH_CARTOGRAPHY_TABLE);
		// Animals and villagers
		event(candidates, "dye-sheep", "use:dye-sheep", "Dye a sheep");
		event(candidates, "compost-item", "block:compost", "Put an item in a composter");
		candidates.add(new Selection("trade-villager", new StatTask("Trade with a villager", 1,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.TRADED_WITH_VILLAGER))));
		event(candidates, "tame-animal", EntityTaskProgress.TAME_ANY, "Tame any animal");
		// Effects from food or mobs
		candidates.add(new Selection("get-poisoned", new EffectTask(
			"Get poisoned (spider eye, poisonous potato or pufferfish)",
			net.minecraft.world.effect.MobEffects.POISON)));
		candidates.add(new Selection("get-hunger-effect", new EffectTask(
			"Get the Hunger effect (rotten flesh or raw chicken)", net.minecraft.world.effect.MobEffects.HUNGER)));
		// Standing on blocks that take a little finding, and darkness
		for (StandCatalog.Entry entry : StandCatalog.entries()) {
			if (!entry.id().startsWith("quickfire-")) {
				candidates.add(new Selection(entry.id(), new StandOnTask(entry.prompt(), entry.block()), 0.6,
					"movement"));
			}
		}
		candidates.add(new Selection("stand-in-darkness", new DarknessTask(), 1.0, "movement"));
	}

	static final List<Item> RAW_MEAT = List.of(Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT,
		Items.COD, Items.SALMON);
	static final List<Item> COOKED_MEAT = List.of(Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN,
		Items.COOKED_MUTTON, Items.COOKED_RABBIT, Items.COOKED_COD, Items.COOKED_SALMON);

	private static List<String> eatEvents(List<Item> items) {
		return items.stream().map(item -> EntityTaskProgress.eatEvent(
			net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath())).toList();
	}

	private static void eat(List<Selection> candidates, String id, Item item, String prompt) {
		candidates.add(new Selection(id, new EntityEventTask(EntityTaskProgress.eatEvent(
			net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath()), prompt)));
	}

	private static void cook(List<Selection> candidates, String id, Item cooked, String raw) {
		candidates.add(new Selection(id, new CraftItemTask(cooked, "Cook", raw), 1.0, "crafting"));
	}

	private static void workstation(List<Selection> candidates, String id, String prompt,
			net.minecraft.resources.Identifier stat) {
		candidates.add(new Selection(id, new StatTask(prompt, 1, player -> player.getStats().getValue(Stats.CUSTOM, stat)),
			1.0, "interactive"));
	}

	/** Every item that passes {@code test}, looked up when called (tags are only bound once a world is loaded). */
	private static List<Item> taggedItems(java.util.function.Predicate<Item> test) {
		List<Item> items = new ArrayList<>();
		for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
			if (test.test(item)) items.add(item);
		}
		return items;
	}

	private static void addMathTasks(List<Selection> candidates, Random random) {
		candidates.addAll(MathCatalog.generate(random));
	}

	private static String randomString(Random random, String alphabet, int length) {
		StringBuilder value = new StringBuilder(length);
		for (int i = 0; i < length; i++) {
			value.append(alphabet.charAt(random.nextInt(alphabet.length())));
		}
		return value.toString();
	}

	private static void craft(List<Selection> candidates, String id, net.minecraft.world.item.Item item, double weight) {
		candidates.add(new Selection(id, new CraftItemTask(item), weight, "crafting"));
	}

	private static void craftWoodVariants(List<Selection> candidates) {
		List<String> woods = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
			"mangrove", "cherry", "pale_oak", "poplar", "bamboo", "crimson", "warped");
		for (String kind : List.of("fence", "fence_gate", "sign", "pressure_plate", "button",
				"slab", "stairs", "door", "trapdoor", "shelf", "hanging_sign")) {
			List<Item> variants = new ArrayList<>();
			String label = kind.replace('_', ' ');
			for (String wood : woods) {
				String registryId = wood + "_" + kind;
				Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM
					.getOptional(net.minecraft.resources.Identifier.withDefaultNamespace(registryId))
					.orElseThrow(() -> new IllegalStateException("Missing wood item: " + registryId));
				variants.add(item);
				String woodName = wood.replace('_', '-');
				candidates.add(new Selection("craft-wood-" + woodName + ":" + kind.replace('_', '-'),
					new CraftItemTask(item),
					0.10, "crafting"));
			}
			String prompt = kind.equals("stairs") ? "Craft wooden stairs of any type"
				: "Craft a wooden " + label + " of any type";
			candidates.add(new Selection("craft-wooden-" + kind.replace('_', '-'),
				new CraftAnyItemTask(prompt, variants), 0.75, "crafting"));
		}
	}

	private static void addDirectionalTravel(List<Selection> candidates) {
		addDirectional(candidates, "north", 0, -1);
		addDirectional(candidates, "south", 0, 1);
		addDirectional(candidates, "east", 1, 0);
		addDirectional(candidates, "west", -1, 0);
	}

	private static void addDirectional(List<Selection> candidates, String direction, double x, double z) {
		candidates.add(new Selection("travel-" + direction + "-15",
			new TravelTask(direction, x, z, 15), 1.0, "movement"));
		candidates.add(new Selection("travel-" + direction + "-30",
			new TravelTask(direction, x, z, 30), 1.0, "movement"));
	}

	private static int blocks(int distance) {
		return distance * 100;
	}

	private static void movement(List<Selection> candidates) {
		candidates.add(new Selection("walk-25", new StatTask("Walk 25 blocks (no sprinting or crouching)", 2500,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.WALK_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("walk-50", new StatTask("Walk 50 blocks (no sprinting or crouching)", 5000,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.WALK_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("sprint-15", new SprintTask(15), 1.0, "movement"));
		candidates.add(new Selection("sprint-25", new SprintTask(25), 1.0, "movement"));
		candidates.add(new Selection("swim-20", new StatTask("Sprint-swim 20 blocks", blocks(20),
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.SWIM_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("swim-40", new StatTask("Sprint-swim 40 blocks", blocks(40),
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.SWIM_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("crouch-walk-10", new StatTask("Crouch-walk 10 blocks", 1000,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.CROUCH_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("crouch-walk-15", new StatTask("Crouch-walk 15 blocks", 1500,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.CROUCH_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		// Going up by any means (pillaring, stairs, a hill, ...); the ladder version is "climb-anything".
		candidates.add(new Selection("climb-8", new RiseTask(8), 1.0, "movement"));
		candidates.add(new Selection("climb-15", new RiseTask(15), 1.0, "movement"));
		candidates.add(new Selection("travel-24", new TravelTask(24), 1.0, "movement"));
		candidates.add(new Selection("travel-40", new TravelTask(40), 1.0, "movement"));
		addDirectionalTravel(candidates);
		candidates.add(new Selection("boat-20", new StatTask("Row a boat 20 blocks", 2000,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.BOAT_ONE_CM)).counted("blocks", 100), 1.0, "movement"));
		candidates.add(new Selection("jump-5", new StatTask("Jump 5 times", 5,
			player -> player.getStats().getValue(Stats.CUSTOM, Stats.JUMP)).counted("jumps", 1), 1.0, "movement"));
		candidates.add(new Selection("reach-y-100", new YLevelTask(100), 0.75, "movement"));
		candidates.add(new Selection("reach-y-50", new YLevelTask(50), 0.75, "movement"));
		candidates.add(new Selection("reach-y-120", new YLevelTask(120), 0.5, "movement"));
		candidates.add(new Selection("reach-y-140", new YLevelTask(140), 0.25, "movement"));
		candidates.add(new Selection("reach-y-20", new YLevelTask(20), 0.5, "movement"));
		candidates.add(new Selection("reach-y-0", new YLevelTask(0), 0.25, "movement"));
		candidates.add(new Selection("fall-water", new WaterLandingTask(), 0.75, "movement"));
	}

	private static void playerToolHit(List<Selection> candidates, String tool, String prompt) {
		candidates.add(new Selection("hit-player-" + tool,
			new EntityEventTask("hit:player:" + tool, prompt), 0.4, "interactive"));
	}

	private static void event(List<Selection> candidates, String id, String key, String prompt) {
		candidates.add(new Selection(id, new EntityEventTask(key, prompt)));
	}

	private static void itemUse(List<Selection> candidates, String id, String prompt, String eventKey, Item... items) {
		List<Item> tracked = List.of(items);
		candidates.add(new Selection(id, new StatTask(prompt, 1, player -> itemUseCount(player, eventKey, tracked))));
	}

	static int itemUseCount(ServerPlayer player, String eventKey, List<Item> items) {
		int total = eventKey == null ? 0 : EntityTaskProgress.count(player.getUUID(), eventKey);
		for (Item item : items) {
			total += player.getStats().getValue(Stats.ITEM_USED, item);
		}
		return total;
	}

	private static void stat(List<Selection> candidates, String id, String prompt,
			net.minecraft.stats.StatType<net.minecraft.resources.Identifier> type,
			net.minecraft.resources.Identifier stat, int required) {
		// Every stat used here is a distance in centimetres; a 1 cm target has no progress to show.
		candidates.add(new Selection(id, new StatTask(prompt, required,
			player -> player.getStats().getValue(type, stat)).counted("blocks", 100), 1.0, "movement"));
	}

	public record Selection(String id, MinuteRushTask task, double rarityWeight, String actionType,
		TaskDifficulty difficulty) implements TaskSelection.Weighted {
		public Selection(String id, MinuteRushTask task) {
			this(id, task, 1.0, "interactive");
		}

		public Selection(String id, MinuteRushTask task, double rarityWeight, String actionType) {
			this(id, task, rarityWeight, actionType, TaskDifficulty.of(id));
		}

		@Override
		public double weight() {
			return rarityWeight * switch (actionType) {
				case "crafting" -> 1.50;
				case "movement" -> 1.40;
				case "interactive" -> 1.25;
				case "mine", "place", "collect" -> 0.80;
				case "hold" -> 0.40;
				default -> 1.0;
			};
		}
	}
}
