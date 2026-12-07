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

import java.util.List;

import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.awt.GArea;
import org.geogebra.common.awt.GGeneralPath;
import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.plot.implicit.classification.ClassifiedRegion;
import org.geogebra.common.euclidian.plot.interval.EuclidianViewBounds;

final class InequalityArea {
	private final ViewportPanZoomDelta panZoom;
	private GArea area;

	InequalityArea(EuclidianViewBounds bounds) {
		panZoom = new ViewportPanZoomDelta(bounds);
		area = AwtFactory.getPrototype().newArea();
	}

	void update(List<ClassifiedRegion> results) {
		update(results, null);
	}

	void update(List<ClassifiedRegion> results, EuclidianViewBounds bounds) {
		if (panZoom.isActive()) {
			return;
		}
		GArea filled = AwtFactory.getPrototype().newArea();
		for (ClassifiedRegion region : results) {
			if (!region.isFilled()) {
				continue;
			}
			GGeneralPath outerBoundary = region.getOuterBoundary();
			GArea regionArea = AwtFactory.getPrototype().newArea(outerBoundary);
			for (GGeneralPath hole : region.getHoles()) {
				regionArea.subtract(AwtFactory.getPrototype().newArea(hole));
			}
			subtractExplicitFalseRegions(regionArea, results, region, bounds);
			filled.add(regionArea);
		}
		area = filled;
		panZoom.snapshot();
	}

	private void subtractExplicitFalseRegions(
			GArea filledRegionArea,
			List<ClassifiedRegion> regions,
			ClassifiedRegion filledRegion,
			EuclidianViewBounds bounds) {
		if (bounds == null) {
			return;
		}
		for (ClassifiedRegion region : regions) {
			if (region == filledRegion || region.isFilled() || region.getOuterBoundary() == null) {
				continue;
			}
			GPoint2D samplePoint = region.getSamplePoint();
			if (samplePoint == null
					|| !filledRegionArea.contains(
							bounds.toScreenCoordXd(samplePoint.x), bounds.toScreenCoordYd(samplePoint.y))) {
				continue;
			}
			filledRegionArea.subtract(areaOf(region));
		}
	}

	private GArea areaOf(ClassifiedRegion region) {
		GArea regionArea = AwtFactory.getPrototype().newArea(region.getOuterBoundary());
		for (GGeneralPath hole : region.getHoles()) {
			regionArea.subtract(AwtFactory.getPrototype().newArea(hole));
		}
		return regionArea;
	}

	boolean needsUpdate() {
		return false;
	}

	void applyTransformations() {
		area = panZoom.applyTo(area);
	}

	GArea getFilledArea() {
		return area;
	}

	void onMoveStop() {
		panZoom.snapshot();
	}

	void onZoomStop() {
		// not used;
	}
}
