package com.edwinc125.minuterush.task;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class TaskText {
	private TaskText() {}

	public static Component item(Item item) {
		return item.getName(new ItemStack(item)).copy().withStyle(ChatFormatting.GOLD);
	}

	public static Component block(Block block) {
		return block.getName().copy().withStyle(ChatFormatting.AQUA);
	}

	public static String itemName(Item item) {
		return item.getName(new ItemStack(item)).getString();
	}

	/** An item's name for task text: lower case, except acronyms such as TNT ("Craft TNT", "minecart with TNT"). */
	public static String lowerItemName(Item item) {
		return lower(itemName(item));
	}

	public static String lowerBlockName(Block block) {
		return lower(blockName(block));
	}

	/** Lower-cases a game name, keeping words that are all capitals (acronyms such as TNT) as they are. */
	public static String lower(String name) {
		StringBuilder out = new StringBuilder();
		for (String word : name.split(" ", -1)) {
			if (out.length() > 0) out.append(' ');
			boolean acronym = word.length() > 1 && word.chars().allMatch(Character::isUpperCase);
			out.append(acronym ? word : word.toLowerCase(java.util.Locale.ROOT));
		}
		return out.toString();
	}

	public static String blockName(Block block) {
		return block.getName().getString();
	}

	/** Words that end a name that takes no article: plurals and materials ("Place stone bricks", "Mine tuff"). */
	private static final java.util.List<String> NO_ARTICLE = java.util.List.of("stairs", "wool", "powder", "glass",
		"terracotta", "concrete", "bricks", "tiles", "planks", "dirt", "sand", "gravel", "clay", "mud", "stone",
		"cobblestone", "deepslate", "tuff", "granite", "diorite", "andesite", "litter", "bamboo", "cane", "wood",
		"snow", "boots", "leggings", "pants", "shears", "petals", "leaves", "wildflowers", "hyphae");

	/** Last words that are already plural or don't take one ("Collect 12 coal", "Collect 5 oak planks"). */
	private static final java.util.Set<String> NO_PLURAL = java.util.Set.of("planks", "wool", "dirt", "sand", "gravel",
		"mud", "tuff", "andesite", "diorite", "granite", "cobblestone", "deepslate", "coal", "flint", "gunpowder",
		"leather", "lazuli", "dust", "flesh", "string", "cane", "bamboo", "terracotta", "litter", "beef", "chicken",
		"cod", "mutton", "salmon", "iron", "gold", "copper", "bread", "wood", "cactus", "glass", "concrete", "stone",
		"snow", "clay", "hyphae");

	/** "12 dandelions", "5 torches", "2 lilies of the valley", "12 coal": the name for {@code count} of the item. */
	public static String plural(String name, int count) {
		if (count == 1) return name;
		int of = name.indexOf(" of ");
		if (of > 0) return plural(name.substring(0, of), count) + name.substring(of);
		int space = name.lastIndexOf(' ');
		String head = name.substring(0, space + 1);
		String last = name.substring(space + 1);
		if (NO_PLURAL.contains(last) || last.endsWith("s") && !last.endsWith("ss")) return name;
		if (last.matches(".*(s|x|ch|sh)")) return head + last + "es";
		if (last.matches(".*[^aeiou]y")) return head + last.substring(0, last.length() - 1) + "ies";
		return head + last + "s";
	}

	/** "red concrete" stays as it is, "bed" becomes "a bed" and "oak log" becomes "an oak log". */
	public static String withArticle(String name) {
		String lastWord = name.substring(name.lastIndexOf(' ') + 1);
		if (NO_ARTICLE.contains(lastWord) || name.equals("TNT")) return name;
		return (!name.isEmpty() && "aeiou".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
	}
}
