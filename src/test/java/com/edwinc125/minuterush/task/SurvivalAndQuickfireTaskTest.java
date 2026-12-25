package com.edwinc125.minuterush.task;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SurvivalAndQuickfireTaskTest {
	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void chatAnswersIgnoreCaseSpacingPrefixesAndPlurals() {
		assertTrue(ChatAnswers.matches("Dark Forest", List.of("dark_forest")));
		assertTrue(ChatAnswers.matches("minecraft:dark_forest", List.of("dark_forest")));
		assertTrue(ChatAnswers.matches("bones", List.of("bone")));
		assertTrue(ChatAnswers.matches("four", List.of("4")));
		assertTrue(ChatAnswers.matches("-64", List.of("-64")));
		assertTrue(ChatAnswers.matches("minus 64", List.of("-64")));
		assertFalse(ChatAnswers.matches("64", List.of("-64")));
		assertFalse(ChatAnswers.matches("", List.of("bone")));
		assertFalse(ChatAnswers.matches("forest", List.of("dark_forest")));
	}

	@Test
	void triviaQuestionsHaveUniqueIdsAndAnswers() {
		Set<String> ids = new HashSet<>();
		for (TriviaCatalog.Question question : TriviaCatalog.QUESTIONS) {
			assertTrue(ids.add(question.id()), question.id());
			assertFalse(question.answers().isEmpty(), question.id());
			assertTrue(question.id().startsWith(TriviaCatalog.QUESTION_PREFIX));
		}
		assertTrue(TriviaCatalog.QUESTIONS.size() >= 60);
	}

	@Test
	void generatedTriviaAcceptsItsOwnAnswer() {
		for (int seed = 0; seed < 20; seed++) {
			for (TaskFactory.Selection selection : TriviaCatalog.generate(new Random(seed))) {
				if (!selection.id().startsWith("quickfire-trivia-")) continue;
				ChatTask task = (ChatTask) selection.task();
				String answer = selection.id().endsWith("stack")
					? (task.description().contains("swords") ? "1" : null) : null;
				if (answer != null) assertTrue(task.matches(answer), task.description());
			}
		}
		TaskFactory.Selection recipe = TriviaCatalog.generate(new Random(1)).stream()
			.filter(selection -> selection.id().equals("quickfire-trivia-recipe")).findFirst().orElseThrow();
		assertFalse(((ChatTask) recipe.task()).matches("0"));
	}

	@Test
	void ingredientQuestionsAcceptTheirMaterialsButNotTheExcludedOnes() {
		for (TriviaCatalog.Ingredients recipe : TriviaCatalog.INGREDIENTS) {
			ChatTask task = TriviaCatalog.ingredientQuestion(recipe);
			for (String answer : recipe.answers()) assertTrue(task.matches(answer), recipe.output() + ": " + answer);
			for (String common : recipe.common()) {
				assertFalse(task.matches(common), recipe.output() + ": " + common);
				assertTrue(task.description().contains(common), task.description());
			}
		}
		assertEquals("Trivia: Name one material apart from planks needed to craft a jukebox. (answer in chat)",
			TriviaCatalog.ingredientQuestion(TriviaCatalog.INGREDIENTS.stream()
				.filter(recipe -> recipe.output().equals("a jukebox")).findFirst().orElseThrow()).description());
	}

	@Test
	void enchantmentQuestionsTakeDigitsWordsOrNumerals() {
		ChatTask sharpness = TriviaCatalog.enchantmentQuestion(new TriviaCatalog.Enchantment("Sharpness", 5));
		assertTrue(sharpness.matches("5"));
		assertTrue(sharpness.matches("five"));
		assertTrue(sharpness.matches("V"));
		assertFalse(sharpness.matches("4"));
		for (TriviaCatalog.Enchantment enchantment : TriviaCatalog.ENCHANTMENTS) {
			assertTrue(TriviaCatalog.enchantmentQuestion(enchantment).matches(String.valueOf(enchantment.maxLevel())));
		}
	}

	@Test
	void everyTemplateComesUpEachRound() {
		Set<String> ids = new HashSet<>();
		for (TaskFactory.Selection selection : TriviaCatalog.generate(new Random(3))) ids.add(selection.id());
		for (String id : List.of("stack", "recipe", "ingredient", "enchant", "workstation", "smelt")) {
			assertTrue(ids.contains("quickfire-trivia-" + id), id);
		}
	}

	@Test
	void scrambledWordsAreNeverTheWordItself() {
		Random random = new Random(7);
		for (String word : WordPuzzles.SHORT) {
			String scrambled = WordPuzzles.scramble(word, random);
			assertNotEquals(word, scrambled);
			assertEquals(sorted(word), sorted(scrambled));
		}
	}

	private static String sorted(String word) {
		char[] letters = word.toCharArray();
		java.util.Arrays.sort(letters);
		return new String(letters);
	}

	@Test
	void facingAllowsTenDegreesEitherWay() {
		float north = FacingTask.yawOf("north");
		assertTrue(FacingTask.facing(-175.0f, north));
		assertTrue(FacingTask.facing(171.0f, north));
		assertFalse(FacingTask.facing(160.0f, north));
		assertTrue(FacingTask.facing(275.0f, FacingTask.yawOf("east")));
	}

	@Test
	void spinningCountsOneDirectionAndTurningBackUndoesIt() {
		SpinTask.Spin spin = new SpinTask.Spin(0.0f);
		float yaw = 0.0f;
		for (int i = 0; i < 8; i++) {
			yaw += 45.0f;
			spin.turn(yaw, true);
		}
		assertEquals(360.0f, spin.turn(yaw, true), 0.01f);
		assertEquals(270.0f, spin.turn(yaw - 90.0f, true), 0.01f);
		SpinTask.Spin left = new SpinTask.Spin(10.0f);
		assertEquals(0.0f, left.turn(40.0f, false), 0.01f);
		assertEquals(90.0f, left.turn(-50.0f, false), 0.01f);
	}

	@Test
	void enteringNeedsToStartOutside() {
		EnterConditionTask.Progress alreadyInside = new EnterConditionTask.Progress(true);
		assertFalse(alreadyInside.update(true));
		assertFalse(alreadyInside.update(false));
		assertTrue(alreadyInside.update(true));
		assertTrue(alreadyInside.update(false));
		EnterConditionTask.Progress outside = new EnterConditionTask.Progress(false);
		assertTrue(outside.update(true));
	}

	@Test
	void timingRules() {
		assertFalse(TaskTiming.fitsRound("reach-y-0", 45, 0));
		assertFalse(TaskTiming.fitsRound("reach-y-0", 60, 0));
		assertTrue(TaskTiming.fitsRound("reach-y-0", 75, 0));
		assertTrue(TaskTiming.fitsRound("reach-y-120", 60, 0));
		assertFalse(TaskTiming.fitsRound("reach-y-140", 60, 0));
		assertFalse(TaskTiming.fitsTimeOfDay("basic:string:collect", 6000, false, 1300));
		assertFalse(TaskTiming.fitsRound("reach-y-20", 30, 0));
		assertFalse(TaskTiming.fitsRound("throw-egg", 60, 5 * 60 * 20));
		assertTrue(TaskTiming.fitsRound("throw-egg", 60, 10 * 60 * 20));
		assertFalse(TaskTiming.fitsTimeOfDay("kill-zombie", 6000, false, 1300));
		assertTrue(TaskTiming.fitsTimeOfDay("kill-zombie", 6000, true, 1300));
		assertTrue(TaskTiming.fitsTimeOfDay("kill-zombie", 24000 * 3 + 15000, false, 1300));
		assertTrue(TaskTiming.fitsTimeOfDay("sleep-bed", 15000, false, 1300));
		assertFalse(TaskTiming.fitsTimeOfDay("sleep-bed", 22500, false, 1300));
		assertFalse(TaskTiming.fitsTimeOfDay("sleep-bed", 6000, false, 1300));
		assertTrue(TaskTiming.fitsTimeOfDay("set-spawn-bed", 6000, false, 1300));
		assertFalse(TaskTiming.fitsTimeOfDay("set-spawn-bed", 15000, false, 1300));
		assertTrue(TaskTiming.fitsTimeOfDay("walk-25", 15000, false, 1300));
	}

	@Test
	void exactlyOneBiomeDistanceFitsUpToTheSprintLimit() {
		for (double distance : new double[] {0, 50, 100, 150, 200, 201, 209}) {
			int fits = 0;
			for (BiomeCatalog.Reach reach : BiomeCatalog.Reach.values()) {
				if (BiomeCatalog.fits(reach, distance, 60)) fits++;
			}
			assertEquals(1, fits, "distance " + distance);
		}
		for (BiomeCatalog.Reach reach : BiomeCatalog.Reach.values()) {
			assertFalse(BiomeCatalog.fits(reach, 211, 60));
		}
		assertTrue(BiomeCatalog.fits(BiomeCatalog.Reach.FAR, 300, 90));
		assertEquals("Dark Forest", BiomeCatalog.name("dark_forest"));
		assertNotNull(BiomeCatalog.entry("biome-mid:dark_forest"));
		assertEquals(TaskDifficulty.MEDIUM, TaskDifficulty.of("biome-far:any-ocean"));
	}

	@Test
	void newTasksAreInThePoolWithTheirTiers() {
		Set<String> ids = new HashSet<>();
		for (TaskFactory.Selection selection : TaskFactory.all(null)) ids.add(selection.id());
		for (String id : List.of("breed-any", "breed-cow", "eat-any-food", "cook-beef", "sleep-bed",
				"set-spawn-bed", "place-any-sapling", "place-any-flower", "basic:birch-sapling:place",
				"basic:raw-beef:collect", "quickfire-type-biome", "quickfire-face-north", "quickfire-spin-3-ccw",
				"quickfire-near-player", "stand-in-darkness", "earn-xp", "strip-log", "trade-villager",
				"tame-animal", "get-poisoned", "biome-near:river")) {
			assertTrue(ids.contains(id), id);
		}
		assertEquals(TaskDifficulty.SIMPLE, TaskDifficulty.of("quickfire-trivia:hearts"));
		assertEquals(TaskDifficulty.MEDIUM, TaskDifficulty.of("breed-chicken"));
		assertEquals(TaskDifficulty.HARD, TaskDifficulty.of("use-map"));
		assertEquals(TaskDifficulty.MEDIUM, TaskDifficulty.of("reach-y-0"));
		assertTrue(TaskFactory.isPlayerTask("quickfire-near-player"));
		assertNotNull(TaskRequirements.of("breed-cow"));
		assertNotNull(TaskRequirements.of("basic:birch-sapling:place"));
		assertNotNull(TaskRequirements.of("harvest-crop"));
	}
}
