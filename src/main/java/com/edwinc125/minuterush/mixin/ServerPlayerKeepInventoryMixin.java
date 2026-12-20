package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.game.DeathProtection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Copies the inventory and XP of a protected death to the respawned player, as keepInventory would. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerKeepInventoryMixin {
	@WrapOperation(method = "restoreFrom", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object minuterush$keepInventory(GameRules rules, GameRule<?> rule, Operation<Object> original) {
		// The respawned player has the same UUID as the one that died.
		if (rule == GameRules.KEEP_INVENTORY && DeathProtection.keepsInventory(((ServerPlayer) (Object) this).getUUID())) {
			return Boolean.TRUE;
		}
		return original.call(rules, rule);
	}
}
