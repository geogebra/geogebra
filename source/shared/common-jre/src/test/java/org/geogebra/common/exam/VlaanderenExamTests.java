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

import static org.geogebra.common.contextmenu.MathTemplateContextMenuItem.Matrix;
import static org.geogebra.common.contextmenu.MathTemplateContextMenuItem.PiecewiseFunction;
import static org.geogebra.common.contextmenu.MathTemplateContextMenuItem.Product;
import static org.geogebra.common.contextmenu.MathTemplateContextMenuItem.Sum;
import static org.geogebra.common.contextmenu.MathTemplateContextMenuItem.Vector;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.contextmenu.ContextMenuFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

final class VlaanderenExamTests extends BaseExamTestSetup {
	@BeforeEach
	void setupVlaanderenExam() {
		setupApp(SuiteSubApp.GRAPHING);
		examController.startExam(ExamType.VLAANDEREN, null);
	}

	@Test
	void testDerivativeOperationRestriction() {
		evaluate("f(x) = x^2");
		assertNull(evaluate("f'"));
		assertEquals("Please check your input", errorAccumulator.getErrorsSinceReset());
		errorAccumulator.resetError();
	}

	@ParameterizedTest
	@ValueSource(
			strings = {
				"Solve(x^2 = 0)",
				"Solutions(x^2 = 0)",
				"CSolve(x^2 = 0)",
				"CSolutions(x^2 = 0)",
				"NSolve(x^2 = 0)",
				"NSolutions(x^2 = 0)",
			})
	void testRestrictedCommands(String command) {
		assertNull(evaluate(command));
	}

	@Test
	void testRestrictedMathTemplateContextMenuItems() {
		assertEquals(
				List.of(Vector, Matrix, Sum, Product, PiecewiseFunction),
				ContextMenuFactory.makeMathTemplatesContextMenu(
						restrictionsController.getContextMenuItemFilters()));
	}
}
