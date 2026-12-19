package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.task.EntityTaskProgress;
import net.minecraft.advancements.triggers.TameAnimalTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records a tamed animal (wolf, cat, parrot, horse, ...): vanilla has no stat for taming. */
@Mixin(TameAnimalTrigger.class)
abstract class TameAnimalTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void minuterush$recordTamed(ServerPlayer player, Animal animal, CallbackInfo ci) {
		EntityTaskProgress.record(player.getUUID(), EntityTaskProgress.TAME_ANY);
	}
}
