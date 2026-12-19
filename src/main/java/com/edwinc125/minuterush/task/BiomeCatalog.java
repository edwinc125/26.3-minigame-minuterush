package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * "Enter a biome" tasks. Each biome (or family of biomes) has three versions by how far the furthest player is from
 * their nearest patch of it when the task is chosen: near (Simple), mid (Easy) and far (Medium). The game only offers
 * the version that fits the current distances, only when nobody is in the biome already, only when the patch is
 * inside the border, and never further than a player can sprint in the round (see {@link #maxDistance}).
 */
public final class BiomeCatalog {
	private BiomeCatalog() {}

	public enum Reach {
		NEAR("biome-near:", TaskDifficulty.SIMPLE),
		MID("biome-mid:", TaskDifficulty.EASY),
		FAR("biome-far:", TaskDifficulty.MEDIUM);

		final String prefix;
		final TaskDifficulty difficulty;

		Reach(String prefix, TaskDifficulty difficulty) {
			this.prefix = prefix;
			this.difficulty = difficulty;
		}
	}

	/** Furthest a near biome can be, in blocks. */
	public static final int NEAR_BLOCKS = 100;
	/** Furthest a mid biome can be, in blocks. */
	public static final int MID_BLOCKS = 200;
	/** Blocks per second of round time a far biome may be: sprinting is about 5.6, so this leaves time for terrain. */
	public static final double BLOCKS_PER_SECOND = 3.5;
	static final double WEIGHT = 0.12;

	public record Entry(String id, String prompt, Predicate<Holder<Biome>> biome) {}

	/** Surface biomes of the Overworld. Caves, the deep dark and other dimensions are left out. */
	private static final List<ResourceKey<Biome>> SURFACE = List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS,
		Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.DESERT, Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.FOREST,
		Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.DAPPLED_FOREST, Biomes.DARK_FOREST, Biomes.PALE_GARDEN,
		Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.TAIGA,
		Biomes.SNOWY_TAIGA, Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_HILLS,
		Biomes.WINDSWEPT_GRAVELLY_HILLS, Biomes.WINDSWEPT_FOREST, Biomes.WINDSWEPT_SAVANNA, Biomes.JUNGLE,
		Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.BADLANDS, Biomes.ERODED_BADLANDS, Biomes.WOODED_BADLANDS,
		Biomes.MEADOW, Biomes.CHERRY_GROVE, Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS,
		Biomes.JAGGED_PEAKS, Biomes.STONY_PEAKS, Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.BEACH, Biomes.SNOWY_BEACH,
		Biomes.STONY_SHORE, Biomes.WARM_OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN, Biomes.OCEAN,
		Biomes.DEEP_OCEAN, Biomes.COLD_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN,
		Biomes.MUSHROOM_FIELDS);

	private static final List<Entry> ENTRIES = build();

	private static List<Entry> build() {
		List<Entry> entries = new ArrayList<>();
		for (ResourceKey<Biome> key : SURFACE) {
			String path = key.identifier().getPath();
			entries.add(new Entry(path, "Enter " + article(name(path)) + " " + name(path) + " biome",
				holder -> holder.is(key)));
		}
		family(entries, "any-forest", "forest", BiomeTags.IS_FOREST);
		family(entries, "any-taiga", "taiga", BiomeTags.IS_TAIGA);
		family(entries, "any-jungle", "jungle", BiomeTags.IS_JUNGLE);
		family(entries, "any-savanna", "savanna", BiomeTags.IS_SAVANNA);
		family(entries, "any-badlands", "badlands", BiomeTags.IS_BADLANDS);
		family(entries, "any-mountain", "mountain", BiomeTags.IS_MOUNTAIN);
		family(entries, "any-ocean", "ocean", BiomeTags.IS_OCEAN);
		family(entries, "any-river", "river", BiomeTags.IS_RIVER);
		family(entries, "any-beach", "beach", BiomeTags.IS_BEACH);
		return List.copyOf(entries);
	}

	private static void family(List<Entry> entries, String id, String name, TagKey<Biome> tag) {
		entries.add(new Entry(id, "Enter any " + name + " biome", holder -> holder.is(tag)));
	}

	/** "dark_forest" -> "Dark Forest". */
	static String name(String path) {
		StringBuilder name = new StringBuilder();
		for (String word : path.split("_")) {
			if (!name.isEmpty()) name.append(' ');
			name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
		}
		return name.toString();
	}

	private static String article(String name) {
		return "AEIOU".indexOf(name.charAt(0)) >= 0 ? "an" : "a";
	}

	public static List<Entry> entries() {
		return ENTRIES;
	}

	static List<TaskFactory.Selection> selections() {
		List<TaskFactory.Selection> selections = new ArrayList<>();
		for (Entry entry : ENTRIES) {
			for (Reach reach : Reach.values()) {
				selections.add(new TaskFactory.Selection(reach.prefix + entry.id(),
					new BiomeTask(entry.prompt(), entry.biome()), WEIGHT, "movement", reach.difficulty));
			}
		}
		return selections;
	}

	/** The biome a task id asks for, or null if it isn't a biome task. */
	public static Entry entry(String taskId) {
		Reach reach = reach(taskId);
		if (reach == null) return null;
		String id = taskId.substring(reach.prefix.length());
		for (Entry entry : ENTRIES) {
			if (entry.id().equals(id)) return entry;
		}
		return null;
	}

	public static Reach reach(String taskId) {
		if (taskId == null) return null;
		for (Reach reach : Reach.values()) {
			if (taskId.startsWith(reach.prefix)) return reach;
		}
		return null;
	}

	/** The furthest a biome can be for a round of this length, in blocks. */
	public static double maxDistance(int roundSeconds) {
		return BLOCKS_PER_SECOND * roundSeconds;
	}

	/**
	 * Whether a version fits: {@code furthest} is the furthest any player is from their nearest patch, in blocks.
	 * Exactly one version fits any distance up to {@link #maxDistance}.
	 */
	public static boolean fits(Reach reach, double furthest, int roundSeconds) {
		double max = maxDistance(roundSeconds);
		if (furthest > max) return false;
		return switch (reach) {
			case NEAR -> furthest <= NEAR_BLOCKS;
			case MID -> furthest > NEAR_BLOCKS && furthest <= MID_BLOCKS;
			case FAR -> furthest > MID_BLOCKS;
		};
	}
}
