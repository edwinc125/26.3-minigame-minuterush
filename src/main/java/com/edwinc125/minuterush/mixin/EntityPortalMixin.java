package com.edwinc125.minuterush.mixin;

import com.edwinc125.minuterush.game.MatchWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Portal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks Nether and End portals in a match world. Vanilla would send them to the server's real Nether or End, and
 * from there back to the real overworld, which is the lobby.
 */
@Mixin(Entity.class)
abstract class EntityPortalMixin {
	@Inject(method = "setAsInsidePortal", at = @At("HEAD"), cancellable = true)
	private void minuterush$blockMatchPortals(Portal portal, BlockPos pos, CallbackInfo ci) {
		Entity entity = (Entity) (Object) this;
		if (!MatchWorld.isMatchLevel(entity.level())) {
			return;
		}
		ci.cancel();
		if (entity instanceof ServerPlayer player && !player.isOnPortalCooldown()) {
			player.setPortalCooldown();
			player.sendSystemMessage(Component.literal("Portals are disabled during Minute Rush matches."));
		}
	}
}
