package com.edwinc125.minuterush.game;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/**
 * Fireworks around the winner of a match, for the first seconds of the match end. Round winners get none. They hurt
 * nobody: the mod refuses firework damage while a match is ending (see {@code MinuteRushMod}).
 */
final class WinnerFireworks {
	private static final int ROCKETS = 8;
	private static final int INTERVAL_TICKS = 10;
	private static final DyeColor[] COLOURS = {DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.LIME, DyeColor.LIGHT_BLUE,
		DyeColor.MAGENTA, DyeColor.RED, DyeColor.WHITE};

	private Set<UUID> winners = Set.of();
	private int ticks;

	void start(Collection<UUID> winners) {
		this.winners = Set.copyOf(winners);
		ticks = 0;
	}

	void stop() {
		winners = Set.of();
	}

	void tick(MinecraftServer server, Random random) {
		if (winners.isEmpty()) {
			return;
		}
		if (ticks % INTERVAL_TICKS == 0) {
			for (UUID id : winners) {
				ServerPlayer winner = server.getPlayerList().getPlayer(id);
				if (winner != null && winner.isAlive()) {
					launch(winner, random);
				}
			}
		}
		if (++ticks >= ROCKETS * INTERVAL_TICKS) {
			stop();
		}
	}

	private static void launch(ServerPlayer winner, Random random) {
		double angle = random.nextDouble() * Math.PI * 2;
		winner.level().addFreshEntity(new FireworkRocketEntity(winner.level(), winner.getX() + Math.cos(angle) * 3,
			winner.getY() + 1, winner.getZ() + Math.sin(angle) * 3, rocket(random)));
	}

	private static ItemStack rocket(Random random) {
		FireworkExplosion.Shape shape = random.nextBoolean() ? FireworkExplosion.Shape.LARGE_BALL
			: FireworkExplosion.Shape.STAR;
		FireworkExplosion explosion = new FireworkExplosion(shape, IntList.of(colour(random), colour(random)),
			IntList.of(colour(random)), true, random.nextBoolean());
		ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET);
		stack.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion)));
		return stack;
	}

	private static int colour(Random random) {
		return COLOURS[random.nextInt(COLOURS.length)].getFireworkColor();
	}
}
