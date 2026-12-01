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

package org.geogebra.common.euclidian.plot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class GeneralPathClippedForCurvePlotterTest extends BaseUnitTest {

	@Issue("APPS-8231")
	@ParameterizedTest
	@EnumSource(
			value = Gap.class,
			names = {"RESET_XMIN", "RESET_XMAX", "RESET_YMIN", "RESET_YMAX"})
	void firstPointWithResetGapOnEmptyPathStartsAtPoint(Gap gap) {
		EuclidianView view = getApp().getActiveEuclidianView();
		GeneralPathClippedForCurvePlotter path = new GeneralPathClippedForCurvePlotter(view);

		path.firstPoint(new double[] {1, 2}, gap);

		GPoint2D currentPoint = path.getCurrentPoint();
		assertNotNull(currentPoint);
		assertEquals(view.toScreenCoordXd(1), currentPoint.getX(), 1E-8);
		assertEquals(view.toScreenCoordYd(2), currentPoint.getY(), 1E-8);
	}
}
