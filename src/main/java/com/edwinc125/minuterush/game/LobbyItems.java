package com.edwinc125.minuterush.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import java.util.ArrayList;
import java.util.List;

public final class LobbyItems {
	public enum Action {
		READY,
		UNREADY,
		SPECTATE,
		JOIN,
		/** Opens the settings book, like {@code /minute-rush config}. */
		CONFIG,
		NONE
	}

	private static final String READY = "READY TO PLAY";
	private static final String UNREADY = "UN-READY";
	private static final String SPECTATE = "SPECTATE THIS GAME";
	private static final String JOIN = "JOIN THIS GAME";
	private static final String CONFIG = "MATCH SETTINGS";
	/** The settings book always sits in the first hotbar slot. */
	static final int CONFIG_SLOT = 0;

	private LobbyItems() {}

	public static void apply(ServerPlayer player, boolean ready, boolean spectator) {
		removeControls(player);
		player.getInventory().setItem(CONFIG_SLOT, item(Items.BOOK, CONFIG, ChatFormatting.LIGHT_PURPLE,
			"Opens the match settings book.",
			"Change difficulty, PvP, points to win,",
			"time per round and bonuses.",
			"Same as /minute-rush config."));
		if (spectator) {
			player.getInventory().setItem(8, item(Items.CONCRETE.lightBlue(), JOIN, ChatFormatting.AQUA,
				"You are sitting out the next match.",
				"Use this to play in it after all."));
		} else if (ready) {
			player.getInventory().setItem(8, item(Items.CONCRETE.red(), UNREADY, ChatFormatting.RED,
				"You are marked as ready.",
				"Use this if you need more time;",
				"the countdown may get longer."));
		} else {
			player.getInventory().setItem(7, item(Items.CONCRETE.lime(), READY, ChatFormatting.GREEN,
				"Tell everyone you are ready to play.",
				"Once enough players are ready,",
				"a countdown starts the match."));
			player.getInventory().setItem(8, item(Items.CONCRETE.yellow(), SPECTATE, ChatFormatting.YELLOW,
				"Sit out the next match and",
				"watch it as a spectator instead."));
		}
		player.inventoryMenu.broadcastChanges();
	}

	public static Action action(ItemStack stack) {
		if (stack.isEmpty() || !stack.has(DataComponents.CUSTOM_NAME)) {
			return Action.NONE;
		}
		String name = stack.get(DataComponents.CUSTOM_NAME).getString();
		if (name.startsWith(READY)) return Action.READY;
		if (name.startsWith(UNREADY)) return Action.UNREADY;
		if (name.startsWith(SPECTATE)) return Action.SPECTATE;
		if (name.startsWith(JOIN)) return Action.JOIN;
		if (name.startsWith(CONFIG)) return Action.CONFIG;
		return Action.NONE;
	}

	public static boolean isControl(ItemStack stack) {
		return action(stack) != Action.NONE;
	}

	private static ItemStack item(net.minecraft.world.item.Item item, String name, ChatFormatting color,
			String... lore) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME,
			Component.literal(name).withStyle(ChatFormatting.BOLD, color)
				.append(Component.literal(" (Right click)").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY)));
		stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		stack.set(DataComponents.LORE, new ItemLore(lore(lore)));
		return stack;
	}

	/** Lore lines are italic purple by default; plain gray reads as a description. */
	static List<Component> lore(String... lines) {
		List<Component> components = new ArrayList<>();
		for (String line : lines) {
			components.add(Component.literal(line).withStyle(style -> style.withItalic(false)
				.withColor(ChatFormatting.GRAY)));
		}
		components.add(Component.literal("Right click to use").withStyle(style -> style.withItalic(false)
			.withColor(ChatFormatting.DARK_GRAY)));
		return components;
	}

	private static void removeControls(ServerPlayer player) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			if (isControl(player.getInventory().getItem(slot))) {
				player.getInventory().setItem(slot, ItemStack.EMPTY);
			}
		}
	}
}
