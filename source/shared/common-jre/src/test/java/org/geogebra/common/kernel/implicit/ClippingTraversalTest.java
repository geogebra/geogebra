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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.LinkedList;
import java.util.List;
import java.util.Random;

import org.geogebra.common.euclidian.plot.implicit.ClipEdge;
import org.geogebra.common.euclidian.plot.implicit.ClipEpsilon;
import org.geogebra.common.euclidian.plot.implicit.ClipRect;
import org.geogebra.common.euclidian.plot.implicit.ClippedFragment;
import org.geogebra.common.euclidian.plot.implicit.ClippedFragmentsBuilder;
import org.geogebra.common.euclidian.plot.implicit.EdgeHit;
import org.geogebra.common.euclidian.plot.implicit.FragmentEndpoint;
import org.geogebra.common.euclidian.plot.implicit.IndexedPerimeterHitAlgo;
import org.geogebra.common.euclidian.plot.implicit.PerimeterHitAlgo;
import org.geogebra.common.kernel.MyPoint;
import org.geogebra.test.annotation.Issue;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Regression coverage for the logical segment indices consumed by clipping. */
@Issue("APPS-8066")
class ClippingTraversalTest {
	private static final ClipRect RECT =
			new ClipRect(new EuclidianViewBoundsRWSCMock(-1, 1, -1, 1, 1000, 1000), 0);
	private static final ClipEpsilon EPS = new ClipEpsilon(1e-9, 1e-9);

	@Test
	void twoPointOpenContourHasNoSyntheticReturnSegment() {
		PointList contour = chain(-2, 0, 2, 0);
		List<EdgeHit> hits = new PerimeterHitAlgo(RECT, EPS).collectHits(List.of(contour));
		assertEquals(2, hits.size());
		assertEquals(ClipEdge.RIGHT, hits.get(0).edge());
		assertEquals(ClipEdge.LEFT, hits.get(1).edge());
		for (EdgeHit hit : hits) {
			assertEquals(0, hit.segIndex());
			assertSame(contour, hit.getOwner());
		}
	}

	@Test
	void finalSegmentUsesItsActualIntermediatePointAndIndex() {
		PointList contour = chain(-2, 0, -2, 0.5, 2, 0.5);
		List<EdgeHit> hits = new PerimeterHitAlgo(RECT, EPS).collectHits(List.of(contour));
		assertEquals(2, hits.size());
		for (EdgeHit hit : hits) {
			assertEquals(1, hit.segIndex());
			assertEquals(0.5, hit.point().y);
		}
	}

	@ParameterizedTest
	@ValueSource(ints = {0, 1, 2})
	void snapshotsPreserveIndexedHitsAndFragmentMetadata(int transform) {
		double scale = transform == 1 ? 0.001 : transform == 2 ? 1000 : 1;
		double shift = transform == 1 ? 11 : transform == 2 ? -1e6 : 0;
		ClipRect rect = new ClipRect(
				new EuclidianViewBoundsRWSCMock(
						shift - scale, shift + scale, shift - scale, shift + scale, 1000, 1000),
				0);
		ClipEpsilon eps = new ClipEpsilon(1e-9 * scale, 1e-9);
		List<PointList> contours = new LinkedList<>();
		double[][] cases = {
			{-2, 0, 2, 0},
			{-2, 0, -2, 0.5, 2, 0.5},
			{-2, 0, 0, 2, 2, 0, 0, -2, -2, 0},
			{-1, -1, 1, -1, 1, 1, -1, 1, -1, -1},
			{-2, 0, -2, 0, 0, 0, 0, 0, 2, 0},
			{0, -0.0, 0.5, 0.5, -0.5, 0.5, 0, -0.0},
			{-2, 1 + 0.5e-9, 2, 1 - 0.5e-9},
			{-3, 3, -2, 3},
			{0, 0, 0, 0},
			{0, 0, 1.5, 0, 0.5e-10, 0},
			{-2, 0, Double.NaN, 0, 2, 0},
			{Double.NEGATIVE_INFINITY, 0, 0, 0, Double.POSITIVE_INFINITY, 0}
		};
		for (double[] coordinates : cases) {
			double[] mapped = new double[coordinates.length];
			for (int i = 0; i < mapped.length; i++) {
				mapped[i] = coordinates[i] * scale + shift;
			}
			contours.add(chain(mapped));
		}
		Random random = new Random(8066);
		for (int c = 0; c < 25; c++) {
			double[] coordinates = new double[2 * (c + 2)];
			for (int i = 0; i < coordinates.length; i++) {
				coordinates[i] = shift + (random.nextDouble() * 4 - 2) * scale;
			}
			contours.add(chain(coordinates));
		}
		contours.get(4).pts.add(1, null);
		List<PointList> reference = new LinkedList<>();
		for (PointList contour : contours) {
			reference.add(new LinkedSnapshotContour(contour));
		}
		List<EdgeHit> expectedHits = new IndexedPerimeterHitAlgo(rect, eps).collectHits(reference);
		List<EdgeHit> actualHits = new PerimeterHitAlgo(rect, eps).collectHits(contours);
		assertEquals(expectedHits, actualHits);
		for (int i = 0; i < actualHits.size(); i++) {
			assertEquals(expectedHits.get(i).getContourId(), actualHits.get(i).getContourId());
			assertSame(
					contours.get(actualHits.get(i).getContourId()), actualHits.get(i).getOwner());
		}
		List<ClippedFragment> expected =
				ClippedFragmentsBuilder.build(reference, expectedHits, rect).fragments();
		List<ClippedFragment> actual =
				ClippedFragmentsBuilder.build(contours, actualHits, rect).fragments();
		assertEquals(expected.size(), actual.size());
		for (int i = 0; i < expected.size(); i++) {
			ClippedFragment a = expected.get(i);
			ClippedFragment b = actual.get(i);
			assertEquals(a.sourceContourId(), b.sourceContourId());
			assertEquals(a.closed(), b.closed());
			assertEquals(a.points().size(), b.points().size());
			for (int j = 0; j < a.points().size(); j++) {
				assertPoint(a.points().get(j), b.points().get(j));
			}
			assertEndpoint(a.start(), b.start());
			assertEndpoint(a.end(), b.end());
		}
	}

	private static void assertEndpoint(@Nullable FragmentEndpoint a, @Nullable FragmentEndpoint b) {
		if (a == null) {
			assertNull(b);
			return;
		}
		assertNotNull(b);
		assertPoint(a.getPoint(), b.getPoint());
		assertEquals(a.getEdge(), b.getEdge());
		assertEquals(a.getSourceContourId(), b.getSourceContourId());
		assertEquals(a.getSourceSegmentIndex(), b.getSourceSegmentIndex());
		assertBits(a.getSPerimeter(), b.getSPerimeter());
		assertBits(a.getTSegment(), b.getTSegment());
	}

	private static void assertPoint(@NonNull MyPoint a, @NonNull MyPoint b) {
		assertBits(a.x, b.x);
		assertBits(a.y, b.y);
		assertEquals(a.getSegmentType(), b.getSegmentType());
	}

	private static void assertBits(double a, double b) {
		assertEquals(Double.doubleToLongBits(a), Double.doubleToLongBits(b));
	}

	private static final class LinkedSnapshotContour extends PointList {
		LinkedSnapshotContour(@NonNull PointList source) {
			super(source.start, source.end);
			pts.addAll(source.pts);
		}

		@Override
		public @NonNull List<MyPoint> asPoints() {
			List<MyPoint> result = new LinkedList<>();
			result.add(start);
			result.addAll(pts);
			result.add(end);
			return result;
		}
	}

	static @NonNull PointList chain(double... coordinates) {
		int count = coordinates.length / 2;
		PointList result = new PointList(
				new MyPoint(coordinates[0], coordinates[1]),
				new MyPoint(coordinates[2 * count - 2], coordinates[2 * count - 1]));
		for (int i = 1; i < count - 1; i++) {
			result.pts.add(new MyPoint(coordinates[2 * i], coordinates[2 * i + 1]));
		}
		return result;
	}
}
