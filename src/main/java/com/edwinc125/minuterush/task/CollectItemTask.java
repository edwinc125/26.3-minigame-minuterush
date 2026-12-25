package com.edwinc125.minuterush.task;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CollectItemTask implements MinuteRushTask {
	private final Item item;
	private final int count;
	private final java.util.Map<java.util.UUID, Integer> baselines = new java.util.HashMap<>();

	public CollectItemTask(Item item, int count) {
		this.item = item;
		this.count = count;
	}

	@Override
	public String description() {
		return "Collect " + count + " " + TaskText.plural(TaskText.lowerItemName(item), count);
	}

	@Override
	public void begin(ServerPlayer player) {
		TaskMessages.send(player, Component.literal(description()).withStyle(net.minecraft.ChatFormatting.GOLD));
		baselines.put(player.getUUID(), held(player));
	}

	@Override
	public boolean isComplete(ServerPlayer player) {
		return collected(player) >= count;
	}

	@Override
	public TaskProgress progress(ServerPlayer player) {
		return TaskProgress.of(collected(player), count, TaskText.plural(TaskText.lowerItemName(item), count));
	}

	/**
	 * Items gained since the task began. Only what the player has now counts: the picked-up stat also goes up when
	 * they throw an item and pick it up again.
	 */
	private int collected(ServerPlayer player) {
		return CollectProgress.gained(baselines.getOrDefault(player.getUUID(), 0), held(player));
	}

	/** Everything the player has, including items on the cursor or in the inventory's crafting grid. */
	private int held(ServerPlayer player) {
		int held = player.getInventory().countItem(item) + player.inventoryMenu.getCraftSlots().countItem(item);
		ItemStack carried = player.containerMenu.getCarried();
		return carried.is(item) ? held + carried.getCount() : held;
	}
}
