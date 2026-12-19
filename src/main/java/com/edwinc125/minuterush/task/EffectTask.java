package com.edwinc125.minuterush.task;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;

/** Get a status effect. Anyone who already has it when the task starts must lose it and get it again. */
public final class EffectTask extends EnterConditionTask {
	private final Holder<MobEffect> effect;

	public EffectTask(String prompt, Holder<MobEffect> effect) {
		super(prompt);
		this.effect = effect;
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		return player.hasEffect(effect);
	}
}
