package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Quickfire trivia, answered in chat. Hand-written questions each have their own task id, so one answered in a
 * match is not asked again in that match (and MinuteRushGame keeps the last few across matches too). Two
 * families are generated fresh each round from game data: stack sizes and recipe amounts.
 */
public final class TriviaCatalog {
	private TriviaCatalog() {}

	/** Ids of the hand-written questions start with this. */
	public static final String QUESTION_PREFIX = "quickfire-trivia:";
	/** All trivia together comes up about as often as two ordinary quickfire tasks. */
	static final double HAND_WRITTEN_WEIGHT = 1.4;
	static final double TEMPLATE_WEIGHT = 0.3;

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
		// Villagers
		q("librarian", "Which block does a librarian work at?", "lectern"),
		q("farmer", "Which block does a farmer work at?", "composter"),
		q("fletcher", "Which block does a fletcher work at?", "fletching table"),
		q("cleric", "Which block does a cleric work at?", "brewing stand"),
		q("armorer", "Which block does an armorer work at?", "blast furnace"),
		q("butcher", "Which block does a butcher work at?", "smoker"),
		q("cartographer", "Which block does a cartographer work at?", "cartography table"),
		q("toolsmith", "Which block does a toolsmith work at?", "smithing table"),
		q("weaponsmith", "Which block does a weaponsmith work at?", "grindstone"),
		q("mason", "Which block does a mason work at?", "stonecutter"),
		q("shepherd", "Which block does a shepherd work at?", "loom"),
		q("leatherworker", "Which block does a leatherworker work at?", "cauldron"),
		q("fisherman", "Which block does a fisherman work at?", "barrel"),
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
		q("smelt-sand", "What do you get when you smelt sand?", "glass"),
		q("smelt-cobblestone", "What do you get when you smelt cobblestone?", "stone"),
		q("smelt-clay", "What do you get when you smelt a clay ball?", "brick"),
		q("smelt-log", "What do you get when you smelt a log?", "charcoal"),
		q("smelt-iron", "What do you get when you smelt raw iron?", "iron ingot", "iron"),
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
		q("sharpness-max", "What is the highest level of Sharpness?", "5", "v"),
		q("fortune-max", "What is the highest level of Fortune?", "3", "iii"),
		q("protection-max", "What is the highest level of Protection?", "4", "iv"),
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
		return tasks;
	}

	static ChatTask ask(String question, List<String> answers) {
		return new ChatTask("Trivia: " + question + " (answer in chat)", typed -> ChatAnswers.matches(typed, answers));
	}
}
