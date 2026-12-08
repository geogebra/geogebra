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

package org.geogebra.common.kernel.geos;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.kernel.ConstructionDefaults;
import org.geogebra.common.kernel.kernelND.GeoSegmentND;
import org.junit.jupiter.api.Test;

class GeoPolygonTest extends BaseUnitTest {

	@Test
	void testMaskProperties() {
		add("A=(-1,1)");
		add("B=(-1,-1)");
		add("C=(1,-1)");
		add("D=(1,1)");
		GeoPolygon polygon = add("Polygon(A,B,C,D)");

		assertTrue(polygon.isFillable());
		assertTrue(polygon.isTraceable());
		assertTrue(polygon.showLineProperties());

		polygon.setIsMask(true);
		assertFalse(polygon.isFillable());
		assertFalse(polygon.isTraceable());
		assertFalse(polygon.showLineProperties());
	}

	@Test
	void testPointOnPathWithoutSegments() {
		add("A=(0, 5)");
		add("B=(-5, 0)");
		add("C=(5, 2.5)");
		add("t1=Polygon(A, B, C)");
		add("l1=Sequence(Polygon(Translate(A,Vector(k (1,0))),"
				+ "Translate(B,Vector(k (1,0))),Translate(C,Vector(k (1,0)))),k,1,3)");
		add("D=Point(l1(1))");
		assertThat(lookup("D"), hasValue("(-0.24, 0.94)"));
	}

	@Test
	void sidesShouldNotTakeLineStartAndEndFromDefaultSegment() {
		GeoSegment defaultSegment = (GeoSegment) getConstruction()
				.getConstructionDefaults()
				.getDefaultGeo(ConstructionDefaults.DEFAULT_SEGMENT);
		defaultSegment.setStartStyle(SegmentStyle.CIRCLE);
		defaultSegment.setEndStyle(SegmentStyle.ARROW);
		add("A=(0,0)");
		add("B=(2,0)");
		add("C=(0,2)");

		GeoSegment segment = add("Segment(A,B)");
		GeoPolygon polygon = add("Polygon(A,B,C)");

		assertEquals(SegmentStyle.ARROW, segment.getEndStyle());
		for (GeoSegmentND side : polygon.getSegments()) {
			GeoSegment sideSegment = (GeoSegment) side;
			assertEquals(SegmentStyle.DEFAULT, sideSegment.getStartStyle());
			assertEquals(SegmentStyle.DEFAULT, sideSegment.getEndStyle());
		}
	}
}
