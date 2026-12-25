package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

/**
 * What must exist inside the world border for a task to be possible: a biome (e.g. jungle for jungle logs) and/or
 * a village (e.g. villagers, bells). Tasks without an entry are always possible.
 */
public final class TaskRequirements {
	private TaskRequirements() {}

	/**
	 * @param biomes  biome checks that must ALL be present (e.g. cyan dye needs a blue and a green source);
	 *                empty if no biome satisfies the task on its own
	 * @param village whether a village alone satisfies the task
	 */
	public record Requirement(List<Predicate<Holder<Biome>>> biomes, boolean village) {
		/** Met if a village is present and accepted, or every required biome check finds a biome. */
		public boolean isMet(Predicate<Predicate<Holder<Biome>>> biomeWithin, boolean villageWithin) {
			return (village && villageWithin) || (!biomes.isEmpty() && biomes.stream().allMatch(biomeWithin));
		}
	}

	private static final Requirement VILLAGE = new Requirement(List.of(), true);

	// Dye sources. White wool comes from sheep anywhere; a coloured bed needs its dye (on the wool or the bed).
	private static final Predicate<Holder<Biome>> CACTUS = tag(BiomeTags.IS_BADLANDS).or(keys(Biomes.DESERT));
	/** Vines hang in jungles and swamps. */
	private static final Predicate<Holder<Biome>> VINES = tag(BiomeTags.IS_JUNGLE)
		.or(keys(Biomes.SWAMP, Biomes.MANGROVE_SWAMP));
	private static final Predicate<Holder<Biome>> SQUID = tag(BiomeTags.IS_RIVER).or(tag(BiomeTags.IS_OCEAN));

	/** Returns the requirement for a task id, or null if the task is possible anywhere. */
	public static Requirement of(String taskId) {
		String[] colour = ColourTaskCatalog.familyAndColour(taskId);
		if (colour != null) {
			// White wool needs no dye; every other colour needs its dye's source.
			boolean undyed = colour[1].equals(ColourTaskCatalog.ANY)
				|| (colour[1].equals("white") && ColourTaskCatalog.WOOL_BASED.contains(colour[0]));
			return undyed ? null : dye(colour[1]);
		}
		if (taskId != null && taskId.startsWith("craft-bed-")) {
			return dye(taskId.substring("craft-bed-".length()));
		}
		String subject = subject(taskId);
		if (subject.startsWith("stone:mossy_")) {
			return biome(VINES);
		}
		if (subject.startsWith("craft-wood-")) {
			String wood = subject.substring("craft-wood-".length()).split(":")[0];
			subject = wood + "-log";
		} else if (subject.startsWith("stripped-")) {
			subject = subject.substring("stripped-".length());
		} else if (subject.endsWith("-sapling") && !subject.equals("poplar-sapling")) {
			// A sapling grows where its tree does.
			subject = subject.substring(0, subject.length() - "-sapling".length()) + "-log";
		} else if (subject.equals("mangrove-propagule")) {
			subject = "mangrove-log";
		}
		return switch (subject) {
			// The arena survey covers the overworld; do not assume Nether wood is reachable there.
			case "crimson-log", "warped-log", "crimson-stem", "crimson-hyphae", "warped-stem", "warped-hyphae" ->
				new Requirement(List.of(), false);
			case "death-medium-pricked" -> biome(CACTUS.or(tag(BiomeTags.IS_TAIGA)));
			case "jungle-log", "jungle-wood", "jungle-planks", "bamboo", "bamboo-log", "bamboo-block", "bamboo-planks" -> biome(tag(BiomeTags.IS_JUNGLE));
			case "acacia-log", "acacia-wood", "acacia-planks" -> biome(tag(BiomeTags.IS_SAVANNA));
			case "dark-oak-log", "dark-oak-wood", "dark-oak-planks" -> biome(keys(Biomes.DARK_FOREST));
			case "mangrove-log", "mangrove-wood", "mangrove-planks", "mud" -> biome(keys(Biomes.MANGROVE_SWAMP));
			case "cherry-log", "cherry-wood", "cherry-planks" -> biome(keys(Biomes.CHERRY_GROVE));
			case "pale-oak-log", "pale-oak-wood", "pale-oak-planks" -> biome(keys(Biomes.PALE_GARDEN));
			case "poplar-log", "poplar-wood", "poplar-planks", "poplar-sapling", "red-poplar-leaves",
				"orange-poplar-leaves", "yellow-poplar-leaves", "shelf-mushroom", "red-shrub", "leaf-litter" ->
				biome(keys(Biomes.DAPPLED_FOREST));
			// Bamboo for scaffolding; squid for ink sacs
			case "craft-scaffolding", "climb-scaffolding" -> biome(tag(BiomeTags.IS_JUNGLE));
			case "ink-sac" -> biome(SQUID);
			case "spruce-log", "spruce-wood", "spruce-planks" ->
				biome(tag(BiomeTags.IS_TAIGA).or(keys(Biomes.GROVE, Biomes.WINDSWEPT_FOREST)));
			case "climb-vines" -> biome(VINES);
			case "sweet-berry-damage" -> biome(tag(BiomeTags.IS_TAIGA));
			case "birch-log", "birch-wood", "birch-planks" -> biome(keys(Biomes.FOREST, Biomes.FLOWER_FOREST,
				Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST));
			case "red-sand" -> biome(tag(BiomeTags.IS_BADLANDS));
			case "cactus", "cactus-damage" -> biome(tag(BiomeTags.IS_BADLANDS).or(keys(Biomes.DESERT)));
			case "snow-block", "throw-snowball" -> biome(keys(Biomes.SNOWY_PLAINS, Biomes.ICE_SPIKES, Biomes.SNOWY_TAIGA,
				Biomes.GROVE, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS, Biomes.JAGGED_PEAKS,
				Biomes.SNOWY_BEACH, Biomes.FROZEN_RIVER));
			case "blue-orchid" -> biome(keys(Biomes.SWAMP));
			case "sunflower" -> biome(keys(Biomes.SUNFLOWER_PLAINS));
			case "hit-horse" -> biome(tag(BiomeTags.IS_SAVANNA).or(keys(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS)));
			case "hit-villager", "kill-villager", "ring-bell", "feed-cat" -> VILLAGE;
			// Wheat, carrots and potatoes in a minute: a village farm. Crops don't grow wild.
			case "harvest-crop", "breed-cow", "breed-sheep", "breed-pig", "eat-bread", "eat-carrot", "eat-potato",
				"eat-baked-potato", "cook-potato", "trade-villager", "sleep-straw-bed" -> VILLAGE;
			case "eat-melon-slice" -> new Requirement(List.of(tag(BiomeTags.IS_JUNGLE)), true);
			case "eat-sweet-berries" -> biome(tag(BiomeTags.IS_TAIGA));
			case "eat-dried-kelp", "cook-kelp" -> biome(tag(BiomeTags.IS_OCEAN));
			case "raw-cod", "raw-salmon", "cook-cod", "cook-salmon" -> biome(SQUID);
			case "eat-pufferfish" -> biome(keys(Biomes.WARM_OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN));
			case "stand-powder-snow" -> biome(keys(Biomes.GROVE, Biomes.SNOWY_SLOPES));
			case "consume-honey-bottle" -> biome(keys(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW,
				Biomes.FLOWER_FOREST, Biomes.CHERRY_GROVE));
			case "stand-on-sand" -> biome(tag(BiomeTags.IS_BEACH).or(tag(BiomeTags.IS_RIVER))
				.or(tag(BiomeTags.IS_BADLANDS)).or(keys(Biomes.DESERT)));
			// Flowers of one or a few biomes
			case "allium" -> biome(keys(Biomes.FLOWER_FOREST, Biomes.MEADOW));
			case "lily-of-the-valley" -> biome(keys(Biomes.FLOWER_FOREST));
			case "azure-bluet", "cornflower" -> biome(keys(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.FLOWER_FOREST,
				Biomes.MEADOW));
			case "red-tulip", "orange-tulip", "white-tulip", "pink-tulip" -> biome(keys(Biomes.PLAINS,
				Biomes.SUNFLOWER_PLAINS, Biomes.FLOWER_FOREST));
			case "pink-petals" -> biome(keys(Biomes.CHERRY_GROVE));
			case "wildflowers" -> biome(keys(Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.MEADOW));
			// Hay bales and wheat in a minute: a village
			case "straw-bed", "craft-straw-bed", "bread", "craft-bread", "craft-cake" -> VILLAGE;
			// Emeralds come from villager trades or from ore in mountains/hills.
			case "emerald" -> new Requirement(List.of(tag(BiomeTags.IS_MOUNTAIN).or(tag(BiomeTags.IS_HILL))), true);
			default -> null;
		};
	}

	/**
	 * Where a dye can be found, for coloured beds, wool, concrete, terracotta and glass. White, light gray (bluet,
	 * daisy, tulip), red (poppy), yellow (dandelion), orange (red + yellow) and pink (red + bone meal) dyes are
	 * available almost anywhere, so need nothing. Blue dye also comes from lapis, which is underground in every
	 * biome, so blue, light blue (blue + white), purple (red + blue) and magenta (purple + pink) need nothing either.
	 */
	static Requirement dye(String colour) {
		return switch (colour) {
			case "green" -> biome(CACTUS); // smelted cactus
			case "lime" -> biome(CACTUS.or(keys(Biomes.WARM_OCEAN))); // green + white, or sea pickle
			case "cyan" -> biome(CACTUS); // blue (lapis, anywhere) + green (cactus)
			case "brown" -> biome(tag(BiomeTags.IS_JUNGLE)); // cocoa beans
			case "black", "gray" -> biome(SQUID); // ink sac; gray = black + white
			default -> null;
		};
	}

	/** "basic:jungle-log:mine" -> "jungle-log"; other ids are returned unchanged. */
	static String subject(String taskId) {
		if (taskId != null && taskId.startsWith("basic:")) {
			int end = taskId.indexOf(':', "basic:".length());
			return end < 0 ? taskId.substring("basic:".length()) : taskId.substring("basic:".length(), end);
		}
		return taskId == null ? "" : taskId;
	}

	private static Requirement biome(Predicate<Holder<Biome>> predicate) {
		return new Requirement(List.of(predicate), false);
	}

	private static Predicate<Holder<Biome>> tag(TagKey<Biome> tag) {
		return holder -> holder.is(tag);
	}

	@SafeVarargs
	private static Predicate<Holder<Biome>> keys(ResourceKey<Biome>... keys) {
		return holder -> {
			for (ResourceKey<Biome> key : keys) {
				if (holder.is(key)) {
					return true;
				}
			}
			return false;
		};
	}
}
