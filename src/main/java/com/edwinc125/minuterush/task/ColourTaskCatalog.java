package com.edwinc125.minuterush.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ColorCollection;

/**
 * Tasks for the 16-colour block families: wool (blocks, and 26.3's stairs, slabs and cushions), carpets,
 * concrete powder, concrete (and 26.3's concrete stairs and slabs), dyed and glazed terracotta, and stained glass.
 *
 * <p>Ids are {@code colour:<family>:<colour>:<action>}, e.g. {@code colour:concrete-stairs:light_blue:craft}, and
 * {@code colour:<family>:any:craft} for the "of any colour" craft task. Each colour has a low weight so that a
 * family does not crowd out other tasks; the "any colour" task carries most of the family's weight. Difficulty
 * comes from {@link Obtainability#coloured} and each colour's dye biome from {@link TaskRequirements}.
 */
public final class ColourTaskCatalog {
	public static final String ANY = "any";
	static final double COLOUR_WEIGHT = 0.025;
	static final double ANY_WEIGHT = 0.40;

	/** Families made of white wool, where white needs no dye. */
	public static final Set<String> WOOL_BASED = Set.of("wool", "wool-stairs", "wool-slab", "carpet", "cushion");

	private ColourTaskCatalog() {}

	/**
	 * @param craft "Craft" or "Smelt" for a task made in a crafting table or furnace; null for none
	 * @param mine  whether there is a mine task for each colour
	 * @param place whether there is a place task for each colour
	 * @param craftWhite whether white can be crafted (white wool is sheared, not crafted)
	 * @param anyName how the "of any colour" task names the family, e.g. "concrete stairs"
	 */
	public record Family(String id, ColorCollection<Item> items, String craft, boolean mine, boolean place,
		boolean craftWhite, String anyName) {
		/** Glazed terracotta is Hard in every colour; keep it from crowding the small Hard pool. */
		public double anyWeight() {
			return id.equals("glazed-terracotta") ? ANY_WEIGHT / 2 : ANY_WEIGHT;
		}
	}

	public record Entry(Family family, String colour, Item item, String action) {
		public String id() {
			return "colour:" + family.id() + ":" + colour + ":" + action;
		}

		public Block block() {
			return Block.byItem(item);
		}

		public TaskDifficulty difficulty() {
			return Obtainability.coloured(family.id(), colour).tier();
		}
	}

	public static List<Family> families() {
		return List.of(
			new Family("wool", Items.WOOL, "Craft", false, true, false, "dyed wool"),
			new Family("wool-stairs", Items.WOOL_STAIRS, "Craft", false, true, true, "wool stairs"),
			new Family("wool-slab", Items.WOOL_SLAB, "Craft", false, true, true, "wool slab"),
			new Family("carpet", Items.CARPET, "Craft", false, true, true, "carpet"),
			new Family("cushion", Items.CUSHION, "Craft", false, false, true, "cushion"),
			new Family("concrete-powder", Items.CONCRETE_POWDER, "Craft", false, true, true, "concrete powder"),
			// Concrete is not crafted: powder hardens when it touches water. Mining it shows it was made.
			new Family("concrete", Items.CONCRETE, null, true, true, true, "concrete"),
			new Family("concrete-slab", Items.CONCRETE_SLAB, "Craft", false, true, true, "concrete slab"),
			new Family("concrete-stairs", Items.CONCRETE_STAIRS, "Craft", false, true, true, "concrete stairs"),
			new Family("dyed-terracotta", Items.DYED_TERRACOTTA, "Craft", false, true, true, "dyed terracotta"),
			new Family("glazed-terracotta", Items.GLAZED_TERRACOTTA, "Smelt", false, true, true, "glazed terracotta"),
			new Family("stained-glass", Items.STAINED_GLASS, "Craft", false, true, true, "stained glass")
		);
	}

	/** One entry per colour and action. "Any colour" craft tasks are built by {@link TaskFactory}. */
	public static List<Entry> entries() {
		List<Entry> entries = new ArrayList<>();
		for (Family family : families()) {
			for (DyeColor color : DyeColor.values()) {
				String colour = color.getName();
				Item item = family.items().pick(color);
				if (family.craft() != null && (family.craftWhite() || color != DyeColor.WHITE)) {
					entries.add(new Entry(family, colour, item, "craft"));
				}
				if (family.mine()) entries.add(new Entry(family, colour, item, "mine"));
				if (family.place()) entries.add(new Entry(family, colour, item, "place"));
			}
		}
		return List.copyOf(entries);
	}

	/** "colour:concrete-stairs:light_blue:craft" -> {"concrete-stairs", "light_blue"}; null for other ids. */
	public static String[] familyAndColour(String taskId) {
		if (taskId == null || !taskId.startsWith("colour:")) return null;
		String[] parts = taskId.split(":");
		return parts.length < 3 ? null : new String[] {parts[1], parts[2]};
	}
}
