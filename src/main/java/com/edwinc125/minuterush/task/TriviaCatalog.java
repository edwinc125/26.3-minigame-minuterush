package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Quickfire trivia, answered in chat. Hand-written questions each have their own task id, so one answered in a
 * match is not asked again in that match (and MinuteRushGame keeps the last few across matches too). Questions that
 * share one shape (stack sizes, recipe amounts, crafting ingredients, enchantment levels, villager workstations and
 * smelting) are templates instead: each round fills one in from the tables below.
 */
public final class TriviaCatalog {
	private TriviaCatalog() {}

	/** Ids of the hand-written questions start with this. */
	public static final String QUESTION_PREFIX = "quickfire-trivia:";
	/** All trivia together comes up about as often as two ordinary quickfire tasks. */
	static final double HAND_WRITTEN_WEIGHT = 1.1;
	/** Per template; there are six. */
	static final double TEMPLATE_WEIGHT = 0.15;

	record Question(String id, String question, List<String> answers) {}

	static final List<Question> QUESTIONS = List.of(
		// Mobs
		q("wolf-tame", "What do you feed a wolf to tame it?", "bone"),
		q("cat-tame", "What do you feed a cat to tame it?", "cod", "raw cod", "salmon", "raw salmon", "fish"),
		q("parrot-tame", "What do you feed a parrot to tame it?", "seeds", "wheat seeds", "melon seeds",
			"pumpkin seeds", "beetroot seeds", "torchflower seeds", "pitcher pod"),
		q("ender-pearl-mob", "Which mob drops ender pearls?", "enderman", "endermen"),
		q("blaze-rod-mob", "Which mob drops blaze rods?", "blaze"),
		q("ink-sac-mob", "Which mob drops ink sacs?", "squid"),
		q("gunpowder-mob", "Name a mob that drops gunpowder.", "creeper", "ghast", "witch"),
		q("pig-lightning", "What does a pig turn into when struck by lightning?", "zombified piglin",
			"zombie pigman", "zombie piglin"),
		q("villager-lightning", "What does a villager turn into when struck by lightning?", "witch"),
		q("creeper-colour", "What colour is a creeper?", "green"),
		q("phantom", "Which flying mob attacks players who haven't slept for days?", "phantom"),
		q("monument", "Which mob guards ocean monuments?", "guardian", "elder guardian"),
		q("end-boss", "What is the boss of the End called?", "ender dragon", "the ender dragon", "dragon"),
		q("chicken-lays", "What does a chicken lay?", "egg"),
		q("shear-drop", "What does a sheep drop when you shear it?", "wool"),
		q("panda-food", "What do pandas eat?", "bamboo"),
		q("fox-food", "Which berries do foxes love?", "sweet berries", "sweet berry", "glow berries"),
		q("cow-breed", "What do you feed cows to breed them?", "wheat"),
		q("pig-breed", "Name a food that breeds pigs.", "carrot", "potato", "beetroot"),
		q("chicken-breed", "What do you feed chickens to breed them?", "seeds", "wheat seeds", "melon seeds",
			"pumpkin seeds", "beetroot seeds", "torchflower seeds", "pitcher pod"),
		q("snow-golem", "What mob do you get by putting a pumpkin on two snow blocks?", "snow golem", "snowman"),
		q("iron-golem", "Four iron blocks and what make an iron golem?", "pumpkin", "carved pumpkin",
			"jack o lantern", "jack o'lantern"),
		q("skeleton-sun", "Which arrow-shooting mob burns in sunlight?", "skeleton"),
		q("cow-bucket", "What do you get from a cow with an empty bucket?", "milk", "milk bucket"),
		q("trident-mob", "Which mob can drop a trident?", "drowned"),
		q("totem-mob", "Which mob drops a totem of undying?", "evoker"),
		q("slimeball-mob", "Name a mob that drops slimeballs.", "slime"),
		q("shulker-shell-mob", "Which mob drops shulker shells?", "shulker"),
		q("nether-star-mob", "Which boss drops a nether star?", "wither", "the wither"),
		q("membrane-mob", "Which mob drops phantom membranes?", "phantom"),
		q("prismarine-mob", "Which mob drops prismarine shards?", "guardian", "elder guardian"),
		q("wither-build", "Which boss do you build from soul sand and three wither skeleton skulls?", "wither",
			"the wither"),
		q("creeper-lightning", "What does a creeper become when struck by lightning?", "charged creeper"),
		q("deep-dark-mob", "Which blind mob guards ancient cities in the Deep Dark?", "warden"),
		q("axolotl-breed", "What do you feed axolotls to breed them?", "tropical fish", "bucket of tropical fish",
			"tropical fish bucket"),
		q("llama-breed", "What do you feed llamas to breed them?", "hay bale", "hay", "hay block"),
		q("turtle-breed", "What do you feed turtles to breed them?", "seagrass"),
		q("frog-breed", "What do you feed frogs to breed them?", "slimeball", "slime ball"),
		q("sniffer-breed", "What do you feed sniffers to breed them?", "torchflower seeds", "torchflower seed"),
		q("armadillo-breed", "What do you feed armadillos to breed them?", "spider eye"),
		q("armadillo-brush", "Which tool gets scutes off an armadillo?", "brush"),
		q("bee-breed", "What do you feed bees to breed them?", "flower", "flowers"),
		q("zombie-villager", "Which potion do you throw at a zombie villager before giving it a golden apple?",
			"weakness", "potion of weakness", "splash potion of weakness"),
		q("piglin-barter", "What do you give a piglin to barter with it?", "gold", "gold ingot"),
		q("piglin-armor", "Armour made of which material stops piglins attacking you?", "gold", "golden"),
		q("villager-currency", "Which item do villagers trade with?", "emerald"),
		// World and numbers
		q("bottom-y", "What Y level is the bottom of the Overworld?", "-64"),
		q("day-length", "How many real minutes long is a Minecraft day?", "20"),
		q("max-light", "What is the highest light level?", "15"),
		q("ticks", "How many game ticks are in one second?", "20"),
		q("portal-obsidian", "What is the fewest obsidian blocks a Nether portal frame needs?", "10"),
		q("mooshroom-biome", "Which biome do mooshrooms live in?", "mushroom fields", "mushroom field",
			"mushroom island"),
		q("blaze-dimension", "Which dimension do blazes live in?", "nether", "the nether"),
		q("hotbar", "How many slots are in the hotbar?", "9"),
		q("inventory", "How many slots does your main inventory have, hotbar included?", "36"),
		q("hearts", "How many hearts does a player have at full health?", "10"),
		q("hunger", "How many drumsticks are on a full hunger bar?", "10"),
		q("stack", "What is the most items that fit in one normal stack?", "64"),
		q("enchant-level", "What is the highest level an enchanting table offers?", "30"),
		q("bookshelves", "How many bookshelves give the best enchanting table offers?", "15"),
		q("stronghold", "What do you throw to find a stronghold?", "eye of ender", "eyes of ender", "ender eye"),
		q("portal-block", "Which block is a Nether portal frame made of?", "obsidian"),
		q("obsidian-lava", "Lava turns into obsidian when it meets what?", "water"),
		q("bedrock", "Which unbreakable block forms the bottom of the Overworld?", "bedrock"),
		q("nether-scale", "One block in the Nether equals how many blocks in the Overworld?", "8"),
		q("ancient-debris", "Which Nether ore gives netherite scrap?", "ancient debris"),
		q("netherite-scrap", "How many netherite scraps go into one netherite ingot?", "4"),
		q("end-portal-eyes", "How many eyes of ender does a full End portal frame hold?", "12"),
		q("cake-slices", "How many slices can you eat from one cake?", "7"),
		q("diamond-armor", "How many diamonds does a full set of diamond armour take?", "24"),
		q("enchanting-diamonds", "How many diamonds does an enchanting table need?", "2"),
		q("panda-biome", "Which biome do pandas live in?", "jungle", "bamboo jungle"),
		q("camel-biome", "In which biome's villages do camels spawn?", "desert"),
		q("warden-biome", "Which underground biome does the warden live in?", "deep dark", "the deep dark"),
		q("elytra-structure", "Which End structure can have an elytra in it?", "end city", "end ship"),
		q("warped-forest", "Which Nether forest is blue and full of endermen?", "warped forest", "warped"),
		// Survival
		q("obsidian-pickaxe", "What is the weakest pickaxe that can mine obsidian?", "diamond", "diamond pickaxe"),
		q("honey", "What do you use to collect honey from a beehive?", "glass bottle", "bottle"),
		q("shears-wool", "Which tool takes wool off a sheep without hurting it?", "shears"),
		q("bone-meal", "What do you use on crops to make them grow instantly?", "bone meal", "bonemeal"),
		q("brewing", "Which block do you brew potions in?", "brewing stand"),
		q("repair", "Which block repairs tools and adds enchanted books?", "anvil"),
		q("best-fuel", "Which fuel smelts the most items?", "lava bucket", "lava", "bucket of lava"),
		q("coal-smelts", "How many items does one piece of coal smelt?", "8"),
		q("compass", "Which item always points to the world spawn?", "compass"),
		q("recovery-compass", "Which item points to where you last died?", "recovery compass"),
		q("respawn-anchor", "Which block sets your respawn point in the Nether?", "respawn anchor"),
		q("anchor-charge", "Which block charges a respawn anchor?", "glowstone"),
		q("light-portal", "Name an item that lights a Nether portal.", "flint and steel", "fire charge"),
		q("golden-apple", "What do you surround with eight gold ingots to craft a golden apple?", "apple"),
		q("turtle-helmet", "Which helmet lets you breathe underwater for longer?", "turtle shell", "turtle helmet"),
		q("beacon-payment", "Name an item that pays for a beacon's power.", "iron ingot", "gold ingot", "emerald",
			"diamond", "netherite ingot"),
		// Enchanting and brewing
		q("silk-touch", "Which enchantment lets you mine a block and keep the block itself?", "silk touch"),
		q("mending", "Which enchantment repairs gear with experience orbs?", "mending"),
		q("infinity", "Which bow enchantment means you only need one arrow?", "infinity"),
		q("riptide", "Which trident enchantment launches you through water and rain?", "riptide"),
		q("awkward-potion", "Which Nether plant turns a water bottle into an awkward potion?", "nether wart"),
		q("brewing-fuel", "Which item fuels a brewing stand?", "blaze powder"),
		q("splash-potion", "Which ingredient makes a potion a splash potion?", "gunpowder"),
		q("lingering-potion", "Which ingredient makes a splash potion lingering?", "dragon's breath",
			"dragon breath"),
		q("longer-potion", "Which ingredient makes a potion last longer?", "redstone", "redstone dust"),
		q("fire-resistance", "Which ingredient brews a potion of fire resistance?", "magma cream"),
		q("night-vision", "Which ingredient brews a potion of night vision?", "golden carrot"),
		q("water-breathing", "Which ingredient brews a potion of water breathing?", "pufferfish")
	);

	private static Question q(String id, String question, String... answers) {
		return new Question(QUESTION_PREFIX + id, question, List.of(answers));
	}

	/** Items whose stack size players should know (1, 16 or 64), named in the plural. */
	record Stack(String name, int size) {}

	static final List<Stack> STACKS = List.of(new Stack("ender pearls", 16), new Stack("eggs", 16),
		new Stack("snowballs", 16), new Stack("empty buckets", 16), new Stack("signs", 16),
		new Stack("honey bottles", 16), new Stack("armor stands", 16), new Stack("banners", 16),
		new Stack("eyes of ender", 16), new Stack("diamond swords", 1), new Stack("iron pickaxes", 1),
		new Stack("saddles", 1), new Stack("cakes", 1), new Stack("potions", 1), new Stack("boats", 1),
		new Stack("water buckets", 1), new Stack("bowls of mushroom stew", 1), new Stack("totems of undying", 1),
		new Stack("books and quills", 1), new Stack("torches", 64), new Stack("cobblestone blocks", 64),
		new Stack("arrows", 64), new Stack("books", 64), new Stack("tridents", 1), new Stack("bows", 1),
		new Stack("shields", 1), new Stack("beds", 1), new Stack("minecarts", 1), new Stack("enchanted books", 1),
		new Stack("written books", 16), new Stack("hanging signs", 16), new Stack("wind charges", 64),
		new Stack("bottles o' enchanting", 64));

	/** A crafting recipe with one output and a fixed amount of one ingredient. */
	record Recipe(String output, String outputs, int amount, String ingredient) {}

	static final List<Recipe> RECIPES = List.of(
		new Recipe("crafting table", "crafting tables", 4, "planks"),
		new Recipe("chest", "chests", 8, "planks"),
		new Recipe("furnace", "furnaces", 8, "cobblestone"),
		new Recipe("barrel", "barrels", 6, "planks"),
		new Recipe("bucket", "buckets", 3, "iron ingots"),
		new Recipe("cauldron", "cauldrons", 7, "iron ingots"),
		new Recipe("hopper", "hoppers", 5, "iron ingots"),
		new Recipe("minecart", "minecarts", 5, "iron ingots"),
		new Recipe("iron pickaxe", "iron pickaxes", 3, "iron ingots"),
		new Recipe("iron sword", "iron swords", 2, "iron ingots"),
		new Recipe("iron helmet", "iron helmets", 5, "iron ingots"),
		new Recipe("iron chestplate", "iron chestplates", 8, "iron ingots"),
		new Recipe("pair of iron leggings", "pairs of iron leggings", 7, "iron ingots"),
		new Recipe("pair of iron boots", "pairs of iron boots", 4, "iron ingots"),
		new Recipe("stone pickaxe", "stone pickaxes", 3, "cobblestone"),
		new Recipe("bed", "beds", 3, "wool"),
		new Recipe("bookshelf", "bookshelves", 3, "books"),
		new Recipe("shield", "shields", 6, "planks"),
		new Recipe("compass", "compasses", 4, "iron ingots"),
		new Recipe("pair of shears", "pairs of shears", 2, "iron ingots"),
		new Recipe("blast furnace", "blast furnaces", 5, "iron ingots"),
		new Recipe("golden apple", "golden apples", 8, "gold ingots"),
		new Recipe("diamond chestplate", "diamond chestplates", 8, "diamonds"),
		new Recipe("diamond pickaxe", "diamond pickaxes", 3, "diamonds"),
		new Recipe("stone sword", "stone swords", 2, "cobblestone"));

	/**
	 * A crafting recipe for "name one of the materials". {@code common} materials are named in the question as not
	 * counting, so the answer takes some thought; {@code answers} are the rest, with other names players use.
	 */
	record Ingredients(String output, List<String> common, List<String> answers) {}

	static final List<Ingredients> INGREDIENTS = List.of(
		new Ingredients("an enchanting table", List.of(), List.of("book", "diamond", "obsidian")),
		new Ingredients("an anvil", List.of(), List.of("iron block", "block of iron", "iron ingot", "iron")),
		new Ingredients("a beacon", List.of(), List.of("glass", "nether star", "obsidian")),
		new Ingredients("a piston", List.of("planks", "cobblestone"), List.of("iron ingot", "iron", "redstone",
			"redstone dust")),
		new Ingredients("a bookshelf", List.of("planks"), List.of("book")),
		new Ingredients("TNT", List.of(), List.of("gunpowder", "sand", "red sand")),
		new Ingredients("a jukebox", List.of("planks"), List.of("diamond")),
		new Ingredients("a hopper", List.of(), List.of("iron ingot", "iron", "chest")),
		new Ingredients("an observer", List.of("cobblestone"), List.of("redstone", "redstone dust", "quartz",
			"nether quartz")),
		new Ingredients("a dispenser", List.of("cobblestone"), List.of("bow", "redstone", "redstone dust")),
		new Ingredients("a lantern", List.of(), List.of("iron nugget", "torch")),
		new Ingredients("a cake", List.of(), List.of("milk", "milk bucket", "bucket of milk", "sugar", "egg",
			"wheat")),
		new Ingredients("a clock", List.of(), List.of("gold ingot", "gold", "redstone", "redstone dust")),
		new Ingredients("a compass", List.of(), List.of("iron ingot", "iron", "redstone", "redstone dust")),
		new Ingredients("a brewing stand", List.of("cobblestone"), List.of("blaze rod")),
		new Ingredients("a campfire", List.of("sticks"), List.of("coal", "charcoal", "log", "wood")),
		new Ingredients("a bow", List.of("sticks"), List.of("string")),
		new Ingredients("a fishing rod", List.of("sticks"), List.of("string")),
		new Ingredients("a lead", List.of(), List.of("string", "slimeball", "slime ball")),
		new Ingredients("a book", List.of(), List.of("paper", "leather")),
		new Ingredients("a crossbow", List.of("sticks", "string"), List.of("iron ingot", "iron", "tripwire hook")),
		new Ingredients("a painting", List.of("sticks"), List.of("wool")),
		new Ingredients("an item frame", List.of("sticks"), List.of("leather")),
		new Ingredients("an end crystal", List.of(), List.of("glass", "eye of ender", "ender eye", "ghast tear")),
		new Ingredients("a respawn anchor", List.of(), List.of("crying obsidian", "glowstone")),
		new Ingredients("a golden carrot", List.of(), List.of("carrot", "gold nugget")),
		new Ingredients("scaffolding", List.of(), List.of("bamboo", "string")),
		new Ingredients("a spyglass", List.of(), List.of("amethyst shard", "amethyst", "copper ingot", "copper")),
		new Ingredients("a conduit", List.of(), List.of("heart of the sea", "nautilus shell")),
		new Ingredients("a shield", List.of("planks"), List.of("iron ingot", "iron")),
		new Ingredients("a map", List.of(), List.of("paper", "compass")),
		new Ingredients("a daylight detector", List.of("glass"), List.of("quartz", "nether quartz", "wooden slab",
			"slab")));

	/** Enchantments by highest level. Single-level ones (Mending, Silk Touch...) are left out. */
	record Enchantment(String name, int maxLevel) {}

	static final List<Enchantment> ENCHANTMENTS = List.of(new Enchantment("Sharpness", 5),
		new Enchantment("Smite", 5), new Enchantment("Bane of Arthropods", 5), new Enchantment("Efficiency", 5),
		new Enchantment("Power", 5), new Enchantment("Impaling", 5), new Enchantment("Density", 5),
		new Enchantment("Protection", 4), new Enchantment("Fire Protection", 4),
		new Enchantment("Blast Protection", 4), new Enchantment("Projectile Protection", 4),
		new Enchantment("Feather Falling", 4), new Enchantment("Piercing", 4), new Enchantment("Breach", 4),
		new Enchantment("Unbreaking", 3), new Enchantment("Fortune", 3), new Enchantment("Looting", 3),
		new Enchantment("Respiration", 3), new Enchantment("Depth Strider", 3), new Enchantment("Thorns", 3),
		new Enchantment("Loyalty", 3), new Enchantment("Riptide", 3), new Enchantment("Quick Charge", 3),
		new Enchantment("Lure", 3), new Enchantment("Luck of the Sea", 3), new Enchantment("Soul Speed", 3),
		new Enchantment("Swift Sneak", 3), new Enchantment("Sweeping Edge", 3), new Enchantment("Wind Burst", 3),
		new Enchantment("Knockback", 2), new Enchantment("Fire Aspect", 2), new Enchantment("Punch", 2),
		new Enchantment("Frost Walker", 2));

	private static final List<String> ROMAN = List.of("", "i", "ii", "iii", "iv", "v");

	/** Villager professions and the block each works at. */
	record Workstation(String profession, List<String> answers) {}

	static final List<Workstation> WORKSTATIONS = List.of(new Workstation("librarian", List.of("lectern")),
		new Workstation("farmer", List.of("composter")), new Workstation("fletcher", List.of("fletching table")),
		new Workstation("cleric", List.of("brewing stand")), new Workstation("armorer", List.of("blast furnace")),
		new Workstation("butcher", List.of("smoker")),
		new Workstation("cartographer", List.of("cartography table")),
		new Workstation("toolsmith", List.of("smithing table")), new Workstation("weaponsmith", List.of("grindstone")),
		new Workstation("mason", List.of("stonecutter")), new Workstation("shepherd", List.of("loom")),
		new Workstation("leatherworker", List.of("cauldron")), new Workstation("fisherman", List.of("barrel")));

	/** What goes in a furnace, and what comes out. */
	record Smelt(String input, List<String> answers) {}

	static final List<Smelt> SMELTS = List.of(new Smelt("sand", List.of("glass")),
		new Smelt("cobblestone", List.of("stone")), new Smelt("stone", List.of("smooth stone")),
		new Smelt("a clay ball", List.of("brick")), new Smelt("a clay block", List.of("terracotta")),
		new Smelt("a log", List.of("charcoal")), new Smelt("raw iron", List.of("iron ingot", "iron")),
		new Smelt("raw gold", List.of("gold ingot", "gold")), new Smelt("raw copper", List.of("copper ingot", "copper")),
		new Smelt("ancient debris", List.of("netherite scrap")), new Smelt("a cactus", List.of("green dye")),
		new Smelt("kelp", List.of("dried kelp")), new Smelt("netherrack", List.of("nether brick")),
		new Smelt("a potato", List.of("baked potato")), new Smelt("wet sponge", List.of("sponge")),
		new Smelt("a chorus fruit", List.of("popped chorus fruit")), new Smelt("sea pickle", List.of("lime dye")),
		new Smelt("raw beef", List.of("steak", "cooked beef")));

	static List<TaskFactory.Selection> generate(Random random) {
		List<TaskFactory.Selection> tasks = new ArrayList<>();
		double weight = HAND_WRITTEN_WEIGHT / QUESTIONS.size();
		for (Question question : QUESTIONS) {
			tasks.add(new TaskFactory.Selection(question.id(), ask(question.question(), question.answers()), weight,
				"quickfire"));
		}
		Stack stack = STACKS.get(random.nextInt(STACKS.size()));
		tasks.add(new TaskFactory.Selection("quickfire-trivia-stack", ask("How many " + stack.name()
			+ " fit in one stack?", List.of(String.valueOf(stack.size()))), TEMPLATE_WEIGHT, "quickfire"));
		Recipe recipe = RECIPES.get(random.nextInt(RECIPES.size()));
		int count = 2 + random.nextInt(4);
		tasks.add(new TaskFactory.Selection("quickfire-trivia-recipe", ask("How many " + recipe.ingredient()
			+ " do you need to craft " + count + " " + recipe.outputs() + "?",
			List.of(String.valueOf(recipe.amount() * count))), TEMPLATE_WEIGHT, "quickfire"));
		tasks.add(template("quickfire-trivia-ingredient", ingredientQuestion(pick(random, INGREDIENTS))));
		tasks.add(template("quickfire-trivia-enchant", enchantmentQuestion(pick(random, ENCHANTMENTS))));
		Workstation workstation = pick(random, WORKSTATIONS);
		tasks.add(template("quickfire-trivia-workstation", ask("Which block does "
			+ TaskText.withArticle(workstation.profession()) + " work at?", workstation.answers())));
		Smelt smelt = pick(random, SMELTS);
		tasks.add(template("quickfire-trivia-smelt", ask("What do you get when you smelt " + smelt.input() + "?",
			smelt.answers())));
		return tasks;
	}

	static ChatTask ingredientQuestion(Ingredients recipe) {
		String apart = recipe.common().isEmpty() ? "" : " apart from " + String.join(" and ", recipe.common());
		return ask("Name one material" + apart + " needed to craft " + recipe.output() + ".", recipe.answers());
	}

	static ChatTask enchantmentQuestion(Enchantment enchantment) {
		return ask("What is the highest level of " + enchantment.name() + "?",
			List.of(String.valueOf(enchantment.maxLevel()), ROMAN.get(enchantment.maxLevel())));
	}

	private static TaskFactory.Selection template(String id, ChatTask task) {
		return new TaskFactory.Selection(id, task, TEMPLATE_WEIGHT, "quickfire");
	}

	private static <T> T pick(Random random, List<T> options) {
		return options.get(random.nextInt(options.size()));
	}

	static ChatTask ask(String question, List<String> answers) {
		return new ChatTask("Trivia: " + question + " (answer in chat)", typed -> ChatAnswers.matches(typed, answers));
	}
}
