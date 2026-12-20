package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.game.DeathProtection;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Treats keepInventory as on for a player whose death the game protects (see {@link DeathProtection}): their items
 * and XP don't drop. {@link ServerPlayerKeepInventoryMixin} copies them to the respawned player.
 */
@Mixin(Player.class)
abstract class PlayerKeepInventoryMixin {
	@WrapOperation(method = {"dropEquipment", "getBaseExperienceReward"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/gamerules/GameRules;get(Lnet/minecraft/world/level/gamerules/GameRule;)Ljava/lang/Object;"))
	private Object minuterush$keepInventory(GameRules rules, GameRule<?> rule, Operation<Object> original) {
		if (rule == GameRules.KEEP_INVENTORY && DeathProtection.keepsInventory(((Player) (Object) this).getUUID())) {
			return Boolean.TRUE;
		}
		return original.call(rules, rule);
	}
}
