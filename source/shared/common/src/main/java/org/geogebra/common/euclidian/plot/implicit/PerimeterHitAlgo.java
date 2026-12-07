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

package org.geogebra.common.euclidian.plot.implicit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.geogebra.common.kernel.MyPoint;
import org.geogebra.common.kernel.implicit.PointList;

/**
 * Collects and orders intersections ("hits") between contour segments and
 * the rectangular viewport.
 *
 * <p>Tests each contour segment against viewport edges, snaps near corners,
 * and creates {@link EdgeHit} records. Hits can be de-duplicated and sorted
 * by clockwise perimeter.</p>
 *
 * @apiNote Not thread-safe. Reuse one instance per clipping pass.
 */
public final class PerimeterHitAlgo {
	private final ClipRect clipRect;
	private final ClipEpsilon eps;

	/**
	 * Creates a hit collector for the viewport and tolerances.
	 *
	 * @param clipRect rectangle used for edge tests and perimeter mapping
	 * @param eps      numeric tolerances for world/param/corner snapping
	 */
	public PerimeterHitAlgo(ClipRect clipRect, ClipEpsilon eps) {
		this.clipRect = clipRect;
		this.eps = eps;
	}

	/**
	 * Scans all contours and returns edge hits for their segments.
	 *
	 * <p>Each segment is checked against all four edges. The result is sorted
	 * by clockwise perimeter. Open chains stop at their end; only closed chains
	 * include a closing segment.</p>
	 *
	 * @param contours open or closed polylines to scan
	 * @return a new list of hits; empty if no segment intersects
	 */
	public List<EdgeHit> collectHits(List<PointList> contours) {
		List<EdgeHit> hits = new ArrayList<>();
		int contourId = 0;
		for (PointList contour : contours) {
			List<EdgeHit> hitOneContour = new ArrayList<>();
			collectHits(contour, hitOneContour);
			for (EdgeHit hit : hitOneContour) {
				hit.setContourId(contourId);
			}
			hits.addAll(hitOneContour);
			contourId++;
		}
		sortClockWise(hits);
		return hits;
	}

	/** Adds hits from one contour into {@code hits}. */
	private void collectHits(PointList contour, List<EdgeHit> hits) {
		// One array-backed snapshot avoids repeated walks through the mutable linked chain.
		List<MyPoint> points = contour.asPoints();
		int size = points.size();
		int segmentCount = contour.isClosed() ? size : size - 1;
		for (int i = 0; i < segmentCount; i++) {
			MyPoint start = points.get(i);
			MyPoint end = points.get((i + 1) % size);
			if (start == null || end == null) {
				continue;
			}

			for (ClipEdge edge : ClipEdge.values()) {
				EdgeHit h = edge.intersectSegment(clipRect, start, end, i, eps);
				if (h != null) {
					h.setOwner(contour);
					hits.add(h);
				}
			}
		}
	}

	/**
	 * Removes near-duplicate hits at the same perimeter position.
	 *
	 * <p>When two hits snap to the same corner, keeps the hit whose edge
	 * CW-ends at that corner. Modifies the list in place.</p>
	 *
	 * @param hits hits to de-duplicate; modified in place
	 */
	public void dedup(List<EdgeHit> hits) {
		if (hits.isEmpty()) {
			return;
		}
		final double sEps = 1e-12; // param-space tie epsilon
		List<EdgeHit> out = new ArrayList<>(hits.size());
		EdgeHit prev = null;

		for (EdgeHit h : hits.stream()
				.sorted(
						Comparator.comparingDouble(EdgeHit::sPerimeter).thenComparingDouble(EdgeHit::tOnEdge))
				.collect(Collectors.toList())) {

			if (prev != null && Math.abs(h.sPerimeter() - prev.sPerimeter()) <= sEps) {
				// Same perimeter position (likely a snapped corner): choose one
				// Keep the hit whose edge CW-ends at this corner:
				// (i.e., keep the hit from the edge whose cwCorner == point)
				boolean prevEndsHere = prev.edge().cwCorner(clipRect).isEqual(prev.point());
				boolean hEndsHere = h.edge().cwCorner(clipRect).isEqual(h.point());
				EdgeHit keep = hEndsHere ? h : (prevEndsHere ? prev : h);
				out.remove(out.size() - 1);
				out.add(keep);
				prev = keep;
			} else {
				out.add(h);
				prev = h;
			}
		}
		hits.clear();
		hits.addAll(out);
	}

	/**
	 * Sorts hits by their clockwise perimeter coordinate.
	 *
	 * @param hits hits to sort in place
	 */
	public void sortClockWise(List<EdgeHit> hits) {
		hits.sort(Comparator.comparingDouble(EdgeHit::sPerimeter));
	}
}
