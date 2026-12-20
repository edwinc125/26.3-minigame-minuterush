package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;

/** The death task events a player's death counts for, read from what killed them. */
public final class DeathCauses {
	private DeathCauses() {}

	public static List<String> events(DamageSource source) {
		List<String> events = new ArrayList<>();
		if (source.is(DamageTypes.FALL)) events.add("death:fall");
		// Any kind of falling (an ender pearl, landing on a stalagmite), for keep-inventory (see DeathRelevance).
		if (source.is(DamageTypeTags.IS_FALL)) events.add("death:any-fall");
		if (source.is(DamageTypeTags.IS_PROJECTILE)) events.add("death:projectile");
		if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)) events.add("death:suffocation");
		if (source.is(DamageTypes.DROWN)) events.add("death:drown");
		if (source.is(DamageTypes.LAVA)) events.add("death:lava");
		else if (source.is(DamageTypeTags.IS_FIRE)) events.add("death:fire");
		if (source.is(DamageTypes.CACTUS) || source.is(DamageTypes.SWEET_BERRY_BUSH)) events.add("death:pricked");
		Entity killer = source.getEntity();
		if (killer instanceof net.minecraft.world.entity.player.Player) {
			events.add("death:by-player");
		} else if (killer != null) {
			events.add("death:by-mob");
		}
		if (killer != null) {
			events.add("death:mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(killer.getType()).getPath());
			if (killer.getType().getCategory() == MobCategory.MONSTER) events.add("death:hostile");
			if (killer instanceof NeutralMob) events.add("death:neutral");
		}
		return events;
	}
}
