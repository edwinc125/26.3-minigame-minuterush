package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class ObtainabilityTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static TaskDifficulty of(String id) {
		return TaskDifficulty.of(id);
	}

	@Test
	void pointsMapToTiers() {
		assertEquals(TaskDifficulty.EASY, new Obtainability.Cost(1).tier());
		assertEquals(TaskDifficulty.MEDIUM, new Obtainability.Cost(2).tier());
		assertEquals(TaskDifficulty.MEDIUM, new Obtainability.Cost(4).tier());
		assertEquals(TaskDifficulty.HARD, new Obtainability.Cost(5).tier());
	}

	@Test
	void twoScarceIngredientsAddOneToTheHarder() {
		assertEquals(3, new Obtainability.Cost(2).and(new Obtainability.Cost(2)).points());
		assertEquals(5, new Obtainability.Cost(4).and(new Obtainability.Cost(1)).points());
		assertEquals(2, new Obtainability.Cost(0).and(new Obtainability.Cost(2)).points());
	}

	@Test
	void bedsAreNoLongerEasy() {
		assertEquals(TaskDifficulty.MEDIUM, of("craft-bed-white"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-bed-red"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-bed-orange"));
		assertEquals(TaskDifficulty.HARD, of("craft-bed-green"));
		assertEquals(TaskDifficulty.HARD, of("craft-bed-cyan"));
		assertEquals(TaskDifficulty.HARD, of("craft-bed-brown"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-bed-any"));
	}

	@Test
	void examplesFromTheGuideline() {
		// Easy: everywhere, one-step crafting, one smelt, coal
		assertEquals(TaskDifficulty.EASY, of("basic:oak-log:mine"));
		assertEquals(TaskDifficulty.EASY, of("basic:coal:collect"));
		assertEquals(TaskDifficulty.EASY, of("basic:stripped-oak-log:collect"));
		assertEquals(TaskDifficulty.EASY, of("craft-stone-pickaxe"));
		assertEquals(TaskDifficulty.EASY, of("craft-campfire"));
		assertEquals(TaskDifficulty.EASY, of("basic:cobblestone:collect"));
		// Medium: common ores, smelted; mob drops; dyes; deepslate; villages
		assertEquals(TaskDifficulty.MEDIUM, of("craft-copper-pickaxe"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-iron-pickaxe"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-iron-helmet"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-leather-boots"));
		assertEquals(TaskDifficulty.MEDIUM, of("basic:white-wool:collect"));
		assertEquals(TaskDifficulty.MEDIUM, of("basic:cobbled-deepslate:collect"));
		assertEquals(TaskDifficulty.MEDIUM, of("stone:deepslate_tiles:craft"));
		assertEquals(TaskDifficulty.MEDIUM, of("stone:stone_bricks:craft"));
		// Anything smelted is at least Medium
		assertEquals(TaskDifficulty.MEDIUM, of("stone:stone:craft"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-glass"));
		assertEquals(TaskDifficulty.MEDIUM, of("craft-straw-bed"));
		assertEquals(TaskDifficulty.MEDIUM, of("colour:concrete-powder:red:craft"));
		assertEquals(TaskDifficulty.MEDIUM, of("colour:wool-stairs:white:craft"));
		// Hard: rare minerals, gold armour, hard dyes on top of other work
		assertEquals(TaskDifficulty.HARD, of("basic:diamond:collect"));
		assertEquals(TaskDifficulty.HARD, of("basic:emerald:hold"));
		assertEquals(TaskDifficulty.HARD, of("craft-diamond-sword"));
		assertEquals(TaskDifficulty.HARD, of("craft-golden-chestplate"));
		// Gold ore needs an iron pickaxe first; a chestplate is eight smelts or about eight cows
		assertEquals(TaskDifficulty.HARD, of("craft-golden-pickaxe"));
		assertEquals(TaskDifficulty.HARD, of("craft-iron-chestplate"));
		assertEquals(TaskDifficulty.HARD, of("craft-leather-chestplate"));
		assertEquals(TaskDifficulty.HARD, of("craft-copper-chestplate"));
		assertEquals(TaskDifficulty.HARD, of("colour:stained-glass:red:craft"));
		assertEquals(TaskDifficulty.HARD, of("craft-blast-furnace"));
		assertEquals(TaskDifficulty.HARD, of("craft-compass"));
		assertEquals(TaskDifficulty.HARD, of("colour:concrete:green:mine"));
		assertEquals(TaskDifficulty.HARD, of("colour:glazed-terracotta:red:place"));
	}

	@Test
	void poplarLeavesNeedShearsOnlyToHaveThem() {
		assertEquals(TaskDifficulty.EASY, of("basic:red-poplar-leaves:mine"));
		assertEquals(TaskDifficulty.MEDIUM, of("basic:red-poplar-leaves:collect"));
		assertEquals(TaskDifficulty.MEDIUM, of("basic:red-poplar-leaves:place"));
	}

	@Test
	void everyItemTaskHasAnObtainabilityScore() {
		for (TaskFactory.Selection selection : TaskFactory.all(null)) {
			String id = selection.id();
			if (id.startsWith("basic:") || id.startsWith("stone:") || id.startsWith("colour:")
					|| (id.startsWith("craft-") && !id.startsWith("craft-wood"))) {
				assertNotNull(TaskDifficulty.cost(id), id + " has no obtainability score");
			}
		}
	}

	@Test
	void everyColourFamilyHasAllSixteenColours() {
		Map<String, Set<String>> colours = new TreeMap<>();
		for (ColourTaskCatalog.Entry entry : ColourTaskCatalog.entries()) {
			if (entry.action().equals("place")) {
				colours.computeIfAbsent(entry.family().id(), ignored -> new HashSet<>()).add(entry.colour());
				assertTrue(entry.item() instanceof BlockItem, entry.id() + " is not a block");
				assertTrue(entry.block() != Blocks.AIR, entry.id() + " has no block");
			}
		}
		colours.forEach((family, set) -> assertEquals(DyeColor.values().length, set.size(), family));
		assertTrue(colours.containsKey("concrete-stairs"));
		assertTrue(colours.containsKey("wool-slab"));
	}

	@Test
	void colouredTasksNeedTheirDyeBiome() {
		assertNotNull(TaskRequirements.of("colour:concrete-powder:green:craft"));
		assertNotNull(TaskRequirements.of("colour:wool:black:place"));
		assertNull(TaskRequirements.of("colour:wool-slab:white:craft"));
		assertNull(TaskRequirements.of("colour:carpet:any:craft"));
		assertNull(TaskRequirements.of("colour:stained-glass:red:craft"));
		assertNull(TaskRequirements.of("craft-bed-any"));
		assertTrue(TaskRequirements.of("craft-straw-bed").village());
	}

	@Test
	void descriptionsUseArticlesOnlyForCountableNames() {
		// Item and block names need the client language, so check the wording rule on names directly.
		assertEquals("red wool stairs", TaskText.withArticle("red wool stairs"));
		assertEquals("a white bed", TaskText.withArticle("white bed"));
		assertEquals("an orange cushion", TaskText.withArticle("orange cushion"));
		assertEquals("red concrete", TaskText.withArticle("red concrete"));
		assertEquals("stone bricks", TaskText.withArticle("stone bricks"));
		assertEquals("an oak wood button", TaskText.withArticle("oak wood button"));
	}

	@Test
	void taskIdsAreUnique() {
		Set<String> ids = new HashSet<>();
		for (TaskFactory.Selection selection : TaskFactory.all(null)) {
			assertTrue(ids.add(selection.id()), selection.id() + " is listed twice");
		}
	}
}
