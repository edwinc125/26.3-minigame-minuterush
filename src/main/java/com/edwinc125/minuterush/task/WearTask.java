package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Put on something that goes in an armour slot. Anyone already wearing it has to take it off and put it back on. */
public final class WearTask extends EnterConditionTask {
	private static final List<EquipmentSlot> ARMOUR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
		EquipmentSlot.LEGS, EquipmentSlot.FEET);
	private final List<EquipmentSlot> slots;
	private final Predicate<ItemStack> item;

	public WearTask(String prompt, Predicate<ItemStack> item) {
		this(prompt, ARMOUR, item);
	}

	public WearTask(String prompt, List<EquipmentSlot> slots, Predicate<ItemStack> item) {
		super(prompt);
		this.slots = slots;
		this.item = item;
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		for (EquipmentSlot slot : slots) {
			ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty() && item.test(stack)) {
				return true;
			}
		}
		return false;
	}
}
