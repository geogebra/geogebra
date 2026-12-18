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

package org.geogebra.common.kernel.algos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.test.BaseAppTestSetup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AlgoAngleBisectorPointsTest extends BaseAppTestSetup {

	@BeforeEach
	void setup() {
		setupClassicApp();
	}

	@Test
	void testCorrectSide() {
		evaluate("clean = {(8, -8), (8, -2), (6, -4), (2, -2), (2, -8), (5, -5)}");
		evaluate("l = Rotate(clean,1E-12)");
		evaluate("lPrev = Append(l(Length(l)), l)");
		evaluate("lNext = Append(Take(l, 2), l(1))");
		evaluate(
				"pos=Zip(Intersect(Circle(Q, 0.7), AngleBisector(P, Q, R)), P, lPrev, Q, l, R, lNext)");
		GeoElement first = evaluateGeoElement("First(pos,2)");
		assertEquals(
				"{(8.26788, -8.64672), (8.26788, -1.35328)}",
				first.toValueString(StringTemplate.editTemplate));
	}
}
