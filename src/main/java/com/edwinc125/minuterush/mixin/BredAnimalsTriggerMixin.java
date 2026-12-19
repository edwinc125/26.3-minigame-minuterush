package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.task.EntityTaskProgress;
import net.minecraft.advancements.triggers.BredAnimalsTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Records which animal a player bred; vanilla's "animals bred" stat doesn't say which. */
@Mixin(BredAnimalsTrigger.class)
abstract class BredAnimalsTriggerMixin {
	@Inject(method = "trigger", at = @At("HEAD"))
	private void minuterush$recordBred(ServerPlayer player, Animal parent, Animal partner, AgeableMob child,
			CallbackInfo ci) {
		EntityTaskProgress.record(player.getUUID(),
			"breed:" + BuiltInRegistries.ENTITY_TYPE.getKey(parent.getType()).getPath());
	}
}
