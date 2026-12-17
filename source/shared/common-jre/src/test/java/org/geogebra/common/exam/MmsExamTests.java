/*
 * GeoGebra - Dynamic Mathematics for Everyone
 * Copyright (c) GeoGebra GmbH, Altenbergerstr. 69, 4040 Linz, Austria
 * https://www.geogebra.org
 *
 * This file is licensed by GeoGebra GmbH under the EUPL 1.2 licence and
 * may be used under the EUPL 1.2 in compatible projects (see Article 5
 * and the Appendix of EUPL 1.2 for details).
 * You may obtain a copy of the licence at:
 * https://interoperable-europe.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Note: The overall GeoGebra software package is free to use for
 * non-commercial purposes only.
 * See https://www.geogebra.org/license for full licensing details
 */

package org.geogebra.common.exam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.restrictions.FeatureRestriction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class MmsExamTests extends BaseExamTestSetup {

	@Test
	void onlyG3DIsDisabled() {
		setupApp(SuiteSubApp.G3D);
		startExam(ExamType.MMS);
		assertEquals(Set.of(SuiteSubApp.G3D), restrictionsController.getDisabledSubApps());
		assertEquals(SuiteSubApp.GRAPHING, getCurrentSubApp());
	}

	@ParameterizedTest
	@EnumSource(FeatureRestriction.class)
	void noFeatureIsRestricted(FeatureRestriction featureRestriction) {
		setupApp(SuiteSubApp.GRAPHING);
		startExam(ExamType.MMS);
		assertFalse(restrictionsController.isFeatureRestricted(featureRestriction));
	}

	@ParameterizedTest
	@ValueSource(strings = {"{1, 2} + 1", "Derivative(x^2)", "arg(1 + i)", "Normal(2, 0.5, 1)"})
	void inputIsAllowed(String input) {
		setupApp(SuiteSubApp.GRAPHING);
		startExam(ExamType.MMS);
		assertNotNull(evaluateGeoElement(input));
	}

	@ParameterizedTest
	@ValueSource(strings = {"SetFixed(f, false)", "CopyFreeObject(a)"})
	void commandOnUserFunctionOrEquationIsAllowed(String command) {
		setupApp(SuiteSubApp.GRAPHING);
		startExam(ExamType.MMS);
		evaluateGeoElement("f(x) = x^2");
		evaluateGeoElement("a: x + y = 3");
		errorAccumulator.resetError();
		evaluate(command);
		assertEquals("", errorAccumulator.getErrorsSinceReset());
	}

	@ParameterizedTest
	@ValueSource(
			strings = {
				"x > 0",
				"x = 0",
				"x^2 + y^2 = 4",
				"a = (1, 2)",
				"Integral(x^2, 0, 1)",
				"Curve(t, t^2, t, 0, 1)"
			})
	void graphicalInputIsVisible(String input) {
		setupApp(SuiteSubApp.GRAPHING);
		startExam(ExamType.MMS);
		GeoElement element = evaluateGeoElement(input);
		assertTrue(element.isEuclidianVisible());
	}
}
