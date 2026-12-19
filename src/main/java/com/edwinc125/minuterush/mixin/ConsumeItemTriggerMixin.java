package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.task.EntityTaskProgress;
import net.minecraft.advancements.triggers.ConsumeItemTrigger;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records what a player finished eating or drinking, from the trigger behind the "consume item" advancements. The
 * "item used" stat can't tell eating a carrot or potato from planting one; this can.
 */
@Mixin(ConsumeItemTrigger.class)
abstract class ConsumeItemTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void minuterush$recordConsumed(ServerPlayer player, ItemStack stack, CallbackInfo ci) {
		EntityTaskProgress.record(player.getUUID(), EntityTaskProgress.eatEvent(
			BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()));
		if (stack.has(DataComponents.FOOD)) {
			EntityTaskProgress.record(player.getUUID(), EntityTaskProgress.EAT_ANY_FOOD);
		}
	}
}
