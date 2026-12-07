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

import static org.geogebra.common.kernel.implicit.ContourLinkerWorkloads.point;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import org.geogebra.common.kernel.MyPoint;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Checks ordered contour topology and tolerance behavior against the four-search linker. */
@Issue("APPS-8066")
class CompleteContourLinkerTest {
	@ParameterizedTest
	@CsvSource({"true, true", "true, false", "false, true", "false, false"})
	void choosesFirstTolerantMatchRatherThanLaterExactMatch(boolean start, boolean p0) {
		CompleteContourLinker linker = new CompleteContourLinker();
		PointList first = new PointList(point(start ? 0.5e-10 : 10, 0), point(start ? 10 : 0.5e-10, 0));
		PointList second = new PointList(point(start ? 0 : 20, 0), point(start ? 20 : 0, 0));
		linker.add(first);
		linker.add(second);
		linker.link(point(p0 ? 0 : 1, 0), point(p0 ? 1 : 0, 0), false);
		assertEquals(2, linker.size());
		assertSame(first, linker.getFirst());
		assertEquals(1, start ? first.start.x : first.end.x);
		assertEquals(3, first.size());
		assertEquals(2, second.size());
	}

	@ParameterizedTest
	@CsvSource({"0, true", "5e-11, true", "1e-10, false", "-1e-10, false", "1.00001e-10, false"})
	void keepsStrictToleranceBoundary(double delta, boolean matches) {
		for (boolean y : new boolean[] {false, true}) {
			CompleteContourLinker linker = new CompleteContourLinker();
			linker.link(point(0, 0), point(2, 2), false);
			linker.link(point(y ? 0 : delta, y ? delta : 0), point(4, 4), false);
			assertEquals(matches ? 1 : 2, linker.size());
		}
	}

	@ParameterizedTest
	@CsvSource({"0, 1", "0, 2", "1, 2", "1, 3", "0, 4", "1, 4", "4, 2", "4, 3", "4, 5", "1, 0", "0, 0"
	})
	void preservesMergesReversalsExtensionsAndClosure(int from, int to) {
		assertEquivalent(
				new double[][] {{0, 0, 1, 0}, {2, 0, 3, 0}}, List.of(new double[] {from, 0, to, 0, 0}));
	}

	@ParameterizedTest
	@ValueSource(doubles = {0, 0.5e-10, 1e-10, 1.00001e-10, -1e-10, -1.00001e-10})
	void preservesToleranceInBothCoordinates(double delta) {
		for (boolean y : new boolean[] {false, true}) {
			assertEquivalent(
					new double[][] {{0, 0, 2, 2}, {0.5e-10, 0.5e-10, 4, 4}},
					List.of(new double[] {y ? 0 : delta, y ? delta : 0, 6, 6, 0}));
		}
	}

	@Test
	void preservesIndependentStartAndEndMatchesIncludingDegenerateContours() {
		assertEquivalent(
				new double[][] {{0, 0, 0, 0}, {1, 1, 1, 1}, {0.5e-10, 0, 10, 10}, {20, 20, 1, 1}},
				List.of(new double[] {0, 0, 1, 1, 0}, new double[] {1, 1, 0, 0, 0}));
	}

	@Test
	void preservesNonFiniteAndSignedZeroComparisons() {
		for (double coordinate :
				new double[] {-0.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e15}) {
			assertEquivalent(
					new double[][] {{coordinate, 0, 2, coordinate}},
					List.of(
							new double[] {coordinate, 0, 4, 4, 1},
							new double[] {2, coordinate, coordinate, 0, 0}));
		}
	}

	@ParameterizedTest
	@ValueSource(longs = {1, 42, 8066, 123456})
	void preservesAmbiguousRandomStreamsAndReuse(long seed) {
		Random random = new Random(seed);
		List<double[]> segments = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			segments.add(new double[] {
				random.nextInt(8) + (i % 3 - 1) * 0.5e-10,
				random.nextInt(4),
				random.nextInt(8),
				random.nextInt(4),
				i % 2
			});
		}
		assertEquivalent(new double[][] {}, segments);
	}

	@ParameterizedTest
	@CsvSource({"0, 1", "0.5, 1", "0, 0.65", "0, 1.35"})
	void preservesFiveCurveMarchingStreams(double shift, double scale) throws IOException {
		for (List<double[]> segments : ContourLinkerWorkloads.fiveCurves(shift, scale)) {
			assertFalse(segments.isEmpty());
			assertEquivalent(new double[][] {}, segments, false);
		}
	}

	private static void assertEquivalent(double[][] initial, List<double[]> segments) {
		assertEquivalent(initial, segments, true);
	}

	private static void assertEquivalent(
			double[][] initial, List<double[]> segments, boolean checkEach) {
		ContourLinker before = new FourSearchContourLinker();
		ContourLinker after = new CompleteContourLinker();
		for (int reuse = 0; reuse < 2; reuse++) {
			for (double[] s : initial) {
				before.add(new PointList(point(s[0], s[1]), point(s[2], s[3])));
				after.add(new PointList(point(s[0], s[1]), point(s[2], s[3])));
			}
			for (double[] s : segments) {
				before.link(point(s[0], s[1]), point(s[2], s[3]), s[4] != 0);
				after.link(point(s[0], s[1]), point(s[2], s[3]), s[4] != 0);
				if (checkEach) {
					assertContoursEqual(before, after);
				}
			}
			assertContoursEqual(before, after);
			before.clear();
			after.clear();
		}
	}

	static void assertContoursEqual(ContourLinker before, ContourLinker after) {
		assertEquals(before.size(), after.size(), "contour count");
		Iterator<PointList> expected = before.iterator();
		for (PointList actual : after) {
			PointList contour = expected.next();
			assertEquals(contour.isClosed(), actual.isClosed(), "closedness");
			assertEquals(contour.size(), actual.size(), "point count");
			assertPointEquals(contour.start, actual.start);
			assertPointEquals(contour.end, actual.end);
			Iterator<MyPoint> expectedPoints = contour.pts.iterator();
			for (MyPoint point : actual.pts) {
				assertPointEquals(expectedPoints.next(), point);
			}
		}
	}

	private static void assertPointEquals(MyPoint p, MyPoint q) {
		assertEquals(Double.doubleToLongBits(p.x), Double.doubleToLongBits(q.x), "x");
		assertEquals(Double.doubleToLongBits(p.y), Double.doubleToLongBits(q.y), "y");
		assertEquals(p.getSegmentType(), q.getSegmentType(), "segment type");
	}
}
