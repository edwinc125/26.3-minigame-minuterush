package com.edwinc125.minuterush.task;

import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

/** Enter a biome (or any biome of a family), found by the biome at the player's feet. */
public final class BiomeTask extends EnterConditionTask {
	private final Predicate<Holder<Biome>> biome;

	public BiomeTask(String prompt, Predicate<Holder<Biome>> biome) {
		super(prompt);
		this.biome = biome;
	}

	public boolean matches(Holder<Biome> holder) {
		return biome.test(holder);
	}

	@Override
	protected boolean inside(ServerPlayer player) {
		return biome.test(player.level().getBiome(player.blockPosition()));
	}
}
