package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Unscramble a Minecraft word, or type one backwards, in chat. A new word is drawn for every round. */
final class WordPuzzles {
	private WordPuzzles() {}

	static final List<String> SHORT = List.of("stick", "chest", "torch", "bread", "apple", "arrow", "sword",
		"skull", "golem", "witch", "slime", "blaze", "ghast", "piston", "lever", "anvil", "bucket", "carrot",
		"cactus", "beacon", "melon", "steak", "flint", "magma", "zombie", "spider", "parrot", "turtle", "camel",
		"sheep", "horse", "llama", "panda", "honey", "trident", "saddle", "shears", "cookie", "potato", "bamboo",
		"coral", "glass", "brick", "quartz", "copper", "string", "wheat", "sugar", "paper", "frog", "goat", "wolf",
		"squid", "salmon", "rabbit", "ocelot", "allay", "warden", "breeze", "evoker", "hoglin", "shield", "clock",
		"barrel", "hopper", "cobweb", "gravel", "basalt", "ladder", "mace", "wither", "kelp", "lapis");
	static final List<String> LONG = List.of("pickaxe", "furnace", "diamond", "emerald", "creeper", "skeleton",
		"enderman", "obsidian", "redstone", "bookshelf", "crossbow", "netherite", "villager", "lantern", "compass",
		"cauldron", "beehive", "scaffolding", "elytra", "phantom", "pumpkin", "spyglass", "dropper", "observer",
		"campfire", "minecart", "shulker", "piglin", "axolotl", "stronghold", "sniffer", "strider", "lectern",
		"crafter", "armadillo", "leather", "feather", "beetroot", "jukebox", "dispenser", "composter", "grindstone",
		"stonecutter", "trapdoor", "mooshroom", "guardian", "pillager", "ravager", "vindicator", "endermite",
		"silverfish", "bedrock", "glowstone", "prismarine", "sandstone", "terracotta", "deepslate", "amethyst",
		"nautilus", "spawner", "mangrove", "lodestone");

	static List<TaskFactory.Selection> generate(Random random) {
		List<TaskFactory.Selection> tasks = new ArrayList<>();
		tasks.add(unscramble("quickfire-unscramble-short", pick(random, SHORT), random));
		tasks.add(unscramble("quickfire-unscramble-long", pick(random, LONG), random));
		String word = pick(random, random.nextBoolean() ? SHORT : LONG);
		String reversed = new StringBuilder(word).reverse().toString();
		tasks.add(new TaskFactory.Selection("quickfire-backwards", new ChatTask("Type "
			+ word.toUpperCase(Locale.ROOT) + " backwards in chat", reversed::equalsIgnoreCase), 1.0, "quickfire"));
		return tasks;
	}

	private static TaskFactory.Selection unscramble(String id, String word, Random random) {
		String scrambled = scramble(word, random);
		return new TaskFactory.Selection(id, new ChatTask("Unscramble " + scrambled.toUpperCase(Locale.ROOT)
			+ " and type the word in chat", word::equalsIgnoreCase), 1.0, "quickfire");
	}

	/** Shuffles the letters, never giving back the word itself. */
	static String scramble(String word, Random random) {
		char[] letters = word.toCharArray();
		for (int attempt = 0; attempt < 20; attempt++) {
			for (int i = letters.length - 1; i > 0; i--) {
				int j = random.nextInt(i + 1);
				char swap = letters[i];
				letters[i] = letters[j];
				letters[j] = swap;
			}
			String shuffled = new String(letters);
			if (!shuffled.equals(word)) {
				return shuffled;
			}
		}
		return new StringBuilder(word).reverse().toString();
	}

	private static String pick(Random random, List<String> words) {
		return words.get(random.nextInt(words.size()));
	}
}
