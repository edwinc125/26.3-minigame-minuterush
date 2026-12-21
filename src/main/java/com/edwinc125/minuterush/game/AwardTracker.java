package com.edwinc125.minuterush.game;

import com.edwinc125.minuterush.game.BonusAwards.Award;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Collects what the Bonus Awards are judged on during a Time Attack: the change in each player's vanilla statistics
 * since the start, plus height walked up and down (vanilla has no statistic for that). What only the run knows (time
 * on a task, skips, points) is added by {@link GauntletRun}.
 */
final class AwardTracker {
	private static final Set<String> DIGGABLE = Set.of("dirt", "coarse_dirt", "rooted_dirt", "grass_block", "podzol",
		"mycelium", "sand", "red_sand", "suspicious_sand", "gravel", "suspicious_gravel", "mud", "clay", "soul_sand",
		"soul_soil");
	/** A ground-to-ground height change bigger than this is a teleport, not a hike. */
	private static final double MAX_HIKE_STEP = 64.0;

	private final Map<UUID, Map<Award, Long>> start = new HashMap<>();
	private final Map<UUID, Double> hikeBlocks = new HashMap<>();
	private final Map<UUID, Double> lastGroundY = new HashMap<>();

	/** Records where a player's statistics stand, the first time they're seen. */
	void begin(ServerPlayer player) {
		start.computeIfAbsent(player.getUUID(), id -> read(player));
	}

	/** Each tick: adds the height between two places the player stood on the ground. */
	void tick(ServerPlayer player) {
		UUID id = player.getUUID();
		if (!player.onGround() || player.isPassenger()) {
			return;
		}
		double y = player.getY();
		Double last = lastGroundY.put(id, y);
		if (last != null) {
			double step = Math.abs(y - last);
			if (step <= MAX_HIKE_STEP) {
				hikeBlocks.merge(id, step, Double::sum);
			}
		}
	}

	/** Forgets the last ground height, e.g. after a respawn, so the jump to the spawn point isn't counted. */
	void resetGround(UUID player) {
		lastGroundY.remove(player);
	}

	/** Each statistic-based award's value for this player: now minus the start. */
	Map<Award, Long> values(ServerPlayer player) {
		Map<Award, Long> now = read(player);
		Map<Award, Long> before = start.getOrDefault(player.getUUID(), Map.of());
		Map<Award, Long> values = new EnumMap<>(Award.class);
		for (Map.Entry<Award, Long> entry : now.entrySet()) {
			values.put(entry.getKey(), Math.max(0, entry.getValue() - before.getOrDefault(entry.getKey(), 0L)));
		}
		values.put(Award.HIKER, Math.round(hikeBlocks.getOrDefault(player.getUUID(), 0.0) * 100));
		return values;
	}

	private static Map<Award, Long> read(ServerPlayer player) {
		ServerStatsCounter stats = player.getStats();
		Map<Award, Long> values = new EnumMap<>(Award.class);
		long walk = custom(stats, Stats.WALK_ONE_CM) + custom(stats, Stats.SPRINT_ONE_CM);
		long swim = custom(stats, Stats.SWIM_ONE_CM) + custom(stats, Stats.WALK_UNDER_WATER_ONE_CM);
		long boat = custom(stats, Stats.BOAT_ONE_CM);
		long ride = sum(stats, Stats.HORSE_ONE_CM, Stats.PIG_ONE_CM, Stats.STRIDER_ONE_CM, Stats.HAPPY_GHAST_ONE_CM,
			Stats.NAUTILUS_ONE_CM);
		long climb = custom(stats, Stats.CLIMB_ONE_CM);
		long crouch = custom(stats, Stats.CROUCH_ONE_CM);
		values.put(Award.RUNNER, walk);
		values.put(Award.SWIMMER, swim);
		values.put(Award.SAILOR, boat);
		values.put(Award.RIDER, ride);
		values.put(Award.CLIMBER, climb);
		values.put(Award.SNEAKY, crouch);
		values.put(Award.EXPLORER, walk + swim + boat + ride + climb + crouch
			+ sum(stats, Stats.WALK_ON_WATER_ONE_CM, Stats.MINECART_ONE_CM, Stats.AVIATE_ONE_CM));
		long mined = 0;
		long logs = 0;
		long dug = 0;
		long ores = 0;
		for (Block block : BuiltInRegistries.BLOCK) {
			int count = stats.getValue(Stats.BLOCK_MINED, block);
			if (count == 0) {
				continue;
			}
			mined += count;
			String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
			if (block.defaultBlockState().is(BlockTags.LOGS)) logs += count;
			if (DIGGABLE.contains(path)) dug += count;
			if (path.endsWith("_ore") || path.equals("ancient_debris")) ores += count;
		}
		values.put(Award.MINER, mined);
		values.put(Award.LUMBERJACK, logs);
		values.put(Award.DIGGER, dug);
		values.put(Award.PROSPECTOR, ores);
		values.put(Award.HUNTER, custom(stats, Stats.MOB_KILLS));
		long monsters = 0;
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			if (type.getCategory() == MobCategory.MONSTER) {
				monsters += stats.getValue(Stats.ENTITY_KILLED, type);
			}
		}
		values.put(Award.MONSTER_SLAYER, monsters);
		long deaths = custom(stats, Stats.DEATHS);
		values.put(Award.DAREDEVIL, deaths);
		values.put(Award.SURVIVOR, deaths);
		values.put(Award.PUNCHING_BAG, custom(stats, Stats.DAMAGE_TAKEN));
		long crafted = 0;
		long eaten = 0;
		long picked = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			crafted += stats.getValue(Stats.ITEM_CRAFTED, item);
			picked += stats.getValue(Stats.ITEM_PICKED_UP, item);
			int used = stats.getValue(Stats.ITEM_USED, item);
			if (used > 0 && item.components().has(DataComponents.FOOD)) {
				eaten += used;
			}
		}
		values.put(Award.CRAFTER, crafted);
		values.put(Award.GLUTTON, eaten);
		values.put(Award.HOARDER, picked);
		values.put(Award.BUNNY, custom(stats, Stats.JUMP));
		values.put(Award.FISHER, custom(stats, Stats.FISH_CAUGHT));
		values.put(Award.FARMER, custom(stats, Stats.ANIMALS_BRED));
		values.put(Award.TRADER, custom(stats, Stats.TRADED_WITH_VILLAGER));
		return values;
	}

	private static long custom(ServerStatsCounter stats, Identifier stat) {
		return stats.getValue(Stats.CUSTOM.get(stat));
	}

	private static long sum(ServerStatsCounter stats, Identifier... custom) {
		long total = 0;
		for (Identifier stat : custom) {
			total += custom(stats, stat);
		}
		return total;
	}

	static List<Award> statAwards() {
		return List.of(Award.EXPLORER, Award.RUNNER, Award.SWIMMER, Award.SAILOR, Award.RIDER, Award.CLIMBER,
			Award.HIKER, Award.MINER, Award.LUMBERJACK, Award.DIGGER, Award.PROSPECTOR, Award.HUNTER,
			Award.MONSTER_SLAYER, Award.DAREDEVIL, Award.SURVIVOR, Award.PUNCHING_BAG, Award.CRAFTER, Award.GLUTTON,
			Award.BUNNY, Award.SNEAKY, Award.FISHER, Award.FARMER, Award.TRADER, Award.HOARDER);
	}
}
