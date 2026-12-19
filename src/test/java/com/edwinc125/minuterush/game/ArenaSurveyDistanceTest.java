package com.edwinc125.minuterush.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class ArenaSurveyDistanceTest {
	@Test
	void nearestBiomeIsMeasuredFromThePlayerAndStaysInsideTheBorder() {
		ArenaSurvey<String> survey = new ArenaSurvey<>();
		survey.addBiomeSample("river", 100, 0);
		survey.addBiomeSample("river", -300, 0);
		survey.addBiomeSample("plains", 0, 0);
		survey.markBiomesScanned();
		assertEquals(100.0, survey.nearestBiomeFrom("river"::equals, 0, 0, 160), 0.001);
		assertEquals(100.0, survey.nearestBiomeFrom("river"::equals, -200, 0, 400), 0.001);
		// The sample at x = -300 is outside a border of half-size 160.
		assertEquals(300.0, survey.nearestBiomeFrom("river"::equals, -200, 0, 160), 0.001);
		assertTrue(Double.isInfinite(survey.nearestBiomeFrom("desert"::equals, 0, 0, 160)));
	}
}
