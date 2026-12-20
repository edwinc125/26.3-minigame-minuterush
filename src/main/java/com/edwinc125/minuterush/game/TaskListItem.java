package com.edwinc125.minuterush.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The any-order Gauntlet's task list, kept in the last hotbar slot. Right click opens the same book as
 * {@code /minute-rush tasks}. It is a knowledge book so it can't be crafted into bookshelves, lecterns or enchanting
 * tables; a dropped copy (by Q or on death) disappears and the player gets it back.
 */
public final class TaskListItem {
	private static final String NAME = "TASK LIST";
	static final int SLOT = 8;

	private TaskListItem() {}

	static ItemStack stack() {
		return LobbyItems.item(Items.KNOWLEDGE_BOOK, NAME, ChatFormatting.GOLD,
			"Every Gauntlet task, with what you",
			"have done and what is left.",
			"Replace a task from here too.",
			"Same as /minute-rush tasks.");
	}

	public static boolean is(ItemStack stack) {
		return !stack.isEmpty() && stack.is(Items.KNOWLEDGE_BOOK) && stack.has(DataComponents.CUSTOM_NAME)
			&& stack.get(DataComponents.CUSTOM_NAME).getString().startsWith(NAME);
	}

	/** Gives the player the book unless they already have it: in the inventory, on the cursor or in the crafting grid. */
	static void ensure(ServerPlayer player) {
		if (has(player)) {
			return;
		}
		Inventory inventory = player.getInventory();
		int slot = inventory.getItem(SLOT).isEmpty() ? SLOT : inventory.getFreeSlot();
		if (slot < 0) {
			return;
		}
		inventory.setItem(slot, stack());
		player.inventoryMenu.broadcastChanges();
	}

	private static boolean has(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (is(inventory.getItem(slot))) {
				return true;
			}
		}
		if (is(player.containerMenu.getCarried())) {
			return true;
		}
		var craft = player.inventoryMenu.getCraftSlots();
		for (int slot = 0; slot < craft.getContainerSize(); slot++) {
			if (is(craft.getItem(slot))) {
				return true;
			}
		}
		return false;
	}

	static void remove(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		boolean changed = false;
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (is(inventory.getItem(slot))) {
				inventory.setItem(slot, ItemStack.EMPTY);
				changed = true;
			}
		}
		if (is(player.containerMenu.getCarried())) {
			player.containerMenu.setCarried(ItemStack.EMPTY);
			changed = true;
		}
		if (changed) {
			player.inventoryMenu.broadcastChanges();
		}
	}

	/** Dropped copies vanish, so the book can't be left lying around or picked up by someone else. */
	static void discardDropped(MinecraftServer server) {
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof ItemEntity item && is(item.getItem())) {
					item.discard();
				}
			}
		}
	}
}
