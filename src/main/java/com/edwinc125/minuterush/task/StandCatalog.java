package com.edwinc125.minuterush.task;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** "Stand on a block" tasks. The game skips one while any player is already standing on that block. */
public final class StandCatalog {
	private StandCatalog() {}

	public record Entry(String id, String prompt, Predicate<BlockState> block) {}

	static final List<Entry> ENTRIES = List.of(
		new Entry("quickfire-stand-grass", "Stand on a grass block", state -> state.is(Blocks.GRASS_BLOCK)),
		new Entry("quickfire-stand-leaves", "Stand on top of leaves (climb a tree)", state -> state.is(BlockTags.LEAVES)),
		new Entry("quickfire-stand-log", "Stand on a log", state -> state.is(BlockTags.LOGS)),
		new Entry("stand-on-stone", "Stand on stone", state -> state.is(Blocks.STONE)),
		new Entry("stand-on-sand", "Stand on sand", state -> state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)),
		new Entry("stand-on-gravel", "Stand on gravel", state -> state.is(Blocks.GRAVEL)),
		new Entry("stand-on-crafting-table", "Stand on a crafting table", state -> state.is(Blocks.CRAFTING_TABLE)));

	public static List<Entry> entries() {
		return ENTRIES;
	}

	/** The block a stand task asks for, or null if the id isn't one. */
	public static Predicate<BlockState> block(String taskId) {
		for (Entry entry : ENTRIES) {
			if (entry.id().equals(taskId)) return entry.block();
		}
		return null;
	}
}
