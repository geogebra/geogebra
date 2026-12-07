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

package org.geogebra.common.kernel.implicit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.ArrayList;
import java.util.List;

import org.geogebra.common.kernel.MyPoint;
import org.geogebra.test.annotation.Issue;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks logical indexing of endpoints and intermediate points before and after mutations. */
@Issue("APPS-8066")
class PointListTest {
	@ParameterizedTest
	@ValueSource(ints = {0, 1, 2, 7, 128})
	void everyLogicalIndexReturnsTheOriginalPoint(int intermediateCount) {
		List<MyPoint> expected = new ArrayList<>();
		for (int i = 0; i < intermediateCount + 2; i++) {
			expected.add(new MyPoint(i, -i));
		}
		PointList chain = new PointList(expected.get(0), expected.get(1));
		for (int i = 2; i < expected.size(); i++) {
			chain.extendFront(expected.get(i));
		}
		assertEquals(expected.size(), chain.size());
		for (int i = 0; i < expected.size(); i++) {
			assertSame(expected.get(i), chain.get(i), "index " + i);
		}
		assertNull(chain.get(-1));
		assertNull(chain.get(Integer.MIN_VALUE));
		assertNull(chain.get(chain.size()));
		assertNull(chain.get(Integer.MAX_VALUE));
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 2, 7})
	void indexingAgreesWithTraversalAfterMutations(int intermediateCount) {
		PointList chain = new PointList(new MyPoint(0, 0), new MyPoint(1, 1));
		for (int i = 0; i < intermediateCount; i++) {
			chain.extendFront(new MyPoint(i + 2, i + 2));
		}
		assertTraversal(chain);
		chain.reverse();
		assertTraversal(chain);
		chain.extendBack(new MyPoint(-1, -1));
		chain.extendFront(new MyPoint(100, 100));
		assertTraversal(chain);
		chain.mergeTo(chain);
		assertTraversal(chain);
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 8})
	void snapshotsOwnTheirStructureAndRetainPointIdentity(int intermediateCount) {
		PointList chain = new PointList(new MyPoint(0, 0), new MyPoint(1, 1));
		for (int i = 0; i < intermediateCount; i++) {
			chain.extendFront(new MyPoint(i + 2, i + 2));
		}
		List<MyPoint> snapshot = chain.asPoints();
		for (int i = 0; i < snapshot.size(); i++) {
			assertSame(chain.get(i), snapshot.get(i));
		}
		int originalSize = chain.size();
		chain.extendFront(new MyPoint(100, 100));
		assertEquals(originalSize, snapshot.size());
		snapshot.clear();
		assertEquals(originalSize + 1, chain.size());
	}

	private static void assertTraversal(@NonNull PointList chain) {
		List<MyPoint> points = chain.asPoints();
		assertEquals(points.size(), chain.size());
		for (int i = 0; i < points.size(); i++) {
			assertSame(points.get(i), chain.get(i));
		}
	}
}
