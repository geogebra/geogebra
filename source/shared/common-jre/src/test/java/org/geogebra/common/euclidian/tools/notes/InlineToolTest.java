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

package org.geogebra.common.euclidian.tools.notes;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.tools.BaseToolTest;
import org.geogebra.common.kernel.geos.GeoInline;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class InlineToolTest extends BaseToolTest {

	@BeforeEach
	void setup() {
		getApp().setNotesConfig();
	}

	@ParameterizedTest(name = "Tool {1}")
	@CsvSource({
		EuclidianConstants.MODE_EQUATION + ",Equation",
		EuclidianConstants.MODE_MIND_MAP + ",Mind map"
	})
	@Issue("MOW-1945")
	void inlineToolsKeepDraggedSizeWhenZoomed(int mode, String name) {
		getApp().getActiveEuclidianView().setCoordSystem(0, 0, 25, 25);
		setMode(mode);
		dragStart(50, 30);
		dragEnd(350, 130);

		GeoInline geo = (GeoInline) getApp().getKernel().getConstruction().getLastGeoElement();
		assertDraggedSize(geo, 300, 100, 25);
	}
}
