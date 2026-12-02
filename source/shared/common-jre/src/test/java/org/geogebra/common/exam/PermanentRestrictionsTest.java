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

import static org.geogebra.common.BaseUnitTest.hasValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.SuiteSubApp;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@Issue("APPS-8153")
class PermanentRestrictionsTest extends BaseExamTestSetup {

	private PermanentRestrictions permanentRestrictions;

	@BeforeEach
	void setUp() {
		setupApp(SuiteSubApp.GRAPHING);
		getApp().getSettings().getGeneral().setCoordFormat(Kernel.COORD_STYLE_DEFAULT);
		getApp().getSettings().getEuclidian(1).setGridType(EuclidianView.GRID_ISOMETRIC);
		permanentRestrictions =
				new PermanentRestrictions(ExamType.BAYERN_GR, restrictionsController, getApp()::setSaved);
		examController.addListener(permanentRestrictions);
	}

	@Test
	void testRestrictionsAppliedOutsideOfExam() {
		permanentRestrictions.apply();

		assertTrue(permanentRestrictions.isApplied());
		assertTrue(examController.isIdle());
		restrictionsShouldBeApplied();
	}

	@Test
	void testRemoveRestoresUnrestrictedState() {
		permanentRestrictions.apply();
		permanentRestrictions.remove();

		assertFalse(permanentRestrictions.isApplied());
		assertNull(restrictionsController.getRestrictions());
		unrestrictedStateShouldBeRestored();
	}

	@Test
	void testRestrictionsDuringExam() {
		permanentRestrictions.apply();
		permanentRestrictions.startExam(examController, null);

		assertTrue(examController.isExamActive());
		assertEquals(ExamType.BAYERN_GR, examController.getExamType());
		assertFalse(permanentRestrictions.isApplied());
		restrictionsShouldBeApplied();
	}

	@Test
	void testRestrictionsAppliedAgainAfterExam() {
		permanentRestrictions.apply();
		permanentRestrictions.startExam(examController, null);
		examController.finishExam();
		examController.exitExam();

		assertTrue(examController.isIdle());
		assertTrue(permanentRestrictions.isApplied());
		restrictionsShouldBeApplied();
	}

	@Test
	void testExamRestrictionsNotStackedOnPermanentRestrictions() {
		permanentRestrictions.apply();
		permanentRestrictions.startExam(examController, null);
		examController.finishExam();
		examController.exitExam();
		permanentRestrictions.remove();

		// if the exam restrictions were applied on top of the permanent ones, they would have
		// saved (and restored) the restricted settings
		unrestrictedStateShouldBeRestored();
	}

	@Test
	void testSettingsRestrictionsReappliedAfterReset() {
		permanentRestrictions.apply();

		// emulating "New file" (e.g., AppA.fileNew()), which is not reachable from common
		getApp().getSettings().getEuclidian(1).reset();
		getApp().getSettings().getGeneral().setCoordFormat(Kernel.COORD_STYLE_DEFAULT);
		permanentRestrictions.reapplySettingsRestrictions();

		restrictionsShouldBeApplied();
	}

	@Test
	void testReapplyingSettingsRestrictionsWhileRemovedHasNoEffect() {
		permanentRestrictions.apply();
		permanentRestrictions.remove();
		permanentRestrictions.reapplySettingsRestrictions();

		unrestrictedStateShouldBeRestored();
	}

	@Test
	void testAppStaysSavedWhenRestrictionsAreApplied() {
		getApp().setSaved();
		permanentRestrictions.apply();
		assertTrue(getApp().isSaved());

		permanentRestrictions.startExam(examController, null);
		examController.finishExam();
		getApp().setSaved();
		examController.exitExam();
		assertTrue(getApp().isSaved());
	}

	private void restrictionsShouldBeApplied() {
		assertNull(evaluate("abs((1,2))"));
		assertEquals(
				Kernel.COORD_STYLE_AUSTRIAN, getApp().getSettings().getGeneral().getCoordFormat());
		assertEquals(
				EuclidianView.GRID_CARTESIAN, getApp().getSettings().getEuclidian(1).getGridType());
	}

	private void unrestrictedStateShouldBeRestored() {
		assertThat(evaluateGeoElement("abs((3,4))"), hasValue("5"));
		assertEquals(Kernel.COORD_STYLE_DEFAULT, getApp().getSettings().getGeneral().getCoordFormat());
		assertEquals(
				EuclidianView.GRID_ISOMETRIC, getApp().getSettings().getEuclidian(1).getGridType());
	}
}
