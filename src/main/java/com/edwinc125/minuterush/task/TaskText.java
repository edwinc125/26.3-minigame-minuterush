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

	public static String blockName(Block block) {
		return block.getName().getString();
	}

	/** Words that end a name that takes no article: plurals and materials ("Place stone bricks", "Mine tuff"). */
	private static final java.util.List<String> NO_ARTICLE = java.util.List.of("stairs", "wool", "powder", "glass",
		"terracotta", "concrete", "bricks", "tiles", "planks", "dirt", "sand", "gravel", "clay", "mud", "stone",
		"cobblestone", "deepslate", "tuff", "granite", "diorite", "andesite", "litter", "bamboo", "cane", "wood",
		"snow");

	/** "red concrete" stays as it is, "bed" becomes "a bed" and "oak log" becomes "an oak log". */
	public static String withArticle(String name) {
		String lastWord = name.substring(name.lastIndexOf(' ') + 1);
		if (NO_ARTICLE.contains(lastWord)) return name;
		return (!name.isEmpty() && "aeiou".indexOf(name.charAt(0)) >= 0 ? "an " : "a ") + name;
	}
}
