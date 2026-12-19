package com.edwinc125.minuterush.task;

import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** Stand on top of a kind of block (on the ground, not jumping over it). */
public final class StandOnTask extends EnterConditionTask {
	private final Predicate<BlockState> block;

	public StandOnTask(String prompt, Predicate<BlockState> block) {
		super(prompt);
		this.block = block;
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		return standingOn(player, block);
	}

	public static boolean standingOn(ServerPlayer player, Predicate<BlockState> block) {
		return player.onGround() && block.test(player.level().getBlockState(player.getOnPos()));
	}

	public boolean standingOn(ServerPlayer player) {
		return standingOn(player, block);
	}
}
