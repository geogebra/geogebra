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

package org.geogebra.common.euclidian.measurement;

import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.background.BackgroundType;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.geos.GeoImage;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.main.settings.EuclidianSettings;
import org.geogebra.common.util.DoubleUtil;

/**
 * Geometry of measurement tool images - placement, scaling, and keeping them on screen.
 * Works on the corner points 0 (bottom left), 1 (bottom right) and 2 (top left) of the image.
 */
final class MeasurementToolLayout {
	/** Distance of the ruler from the left edge of the view when shown. */
	static final int RULER_LEFT = 112;
	/** Pixels per unit in the ruler and triangle protractor images. */
	static final double UNIT_PX = 50;

	private MeasurementToolLayout() {
		// utility class
	}

	/**
	 * Moves a newly shown tool to its default position, keeping its current size.
	 * @param image Tool image
	 * @param id Tool id
	 * @param view View
	 */
	static void placeAtDefaultPosition(GeoImage image, MeasurementToolId id, EuclidianView view) {
		double width = image.getWidth();
		double height = image.getHeight();
		double top = (view.getHeight() - height) / 2;
		double left = id == MeasurementToolId.RULER ? RULER_LEFT : (view.getWidth() - width) / 2.0;
		image.getConstruction().removeFromConstructionList(image);
		image.setLocation(new GPoint2D(view.toRealWorldCoordX(left), view.toRealWorldCoordY(top)));
	}

	/**
	 * Moves the image so that it keeps its on-screen position and size after the view
	 * has changed.
	 * @param image Tool image
	 * @param before Transform of the view before the change
	 * @param view View with the new transform
	 */
	static void keepOnScreen(GeoImage image, ViewTransform before, EuclidianView view) {
		for (GeoPoint corner : corners(image)) {
			corner.setCoords(
					view.toRealWorldCoordX(before.toScreenX(corner.getInhomX())),
					view.toRealWorldCoordY(before.toScreenY(corner.getInhomY())),
					1);
		}
	}

	/**
	 * Scales the image around the center of its frame, keeping its rotation.
	 * @param image Tool image
	 * @param factor Scale factor
	 */
	static void scaleAroundCenter(GeoImage image, double factor) {
		GPoint2D center = getCenter(image);
		for (GeoPoint corner : corners(image)) {
			corner.setCoords(
					center.x + factor * (corner.getInhomX() - center.x),
					center.y + factor * (corner.getInhomY() - center.y),
					1);
		}
	}

	/**
	 * Moves an unrotated tool horizontally so that the horizontal center of its image lies on
	 * the nearest vertical grid line. Both images have a tick there: 10 on the ruler, 0 on the
	 * triangle protractor. Rotated tools are not moved.
	 * @param image Tool image
	 * @param view EuclidianView
	 * @param gridStep Distance of vertical grid lines in pixels
	 */
	static void alignToGrid(GeoImage image, EuclidianView view, double gridStep) {
		if (!DoubleUtil.isZero(image.getAngle(), Kernel.MIN_PRECISION)) {
			return;
		}
		double centerX = view.toScreenCoordXd(getCenter(image).x);
		double gridLineX =
				view.getXZero() + Math.round((centerX - view.getXZero()) / gridStep) * gridStep;
		translateHorizontally(image, (gridLineX - centerX) / view.getXscale());
	}

	/**
	 * @param image Tool image
	 * @param view EuclidianView
	 * @return width of the image on screen
	 */
	static double getScreenWidth(GeoImage image, EuclidianView view) {
		GeoPoint[] corners = corners(image);
		return corners[0].distance(corners[1]) * view.getXscale();
	}

	/**
	 * @param view EuclidianView
	 * @return Scale of the canvas relative to the image size, based on the square grid
	 * if shown; otherwise on the zoom level
	 */
	static double getCanvasScale(EuclidianView view) {
		EuclidianSettings settings = view.getSettings();
		if (settings != null && isSquareGrid(settings.getBackgroundType())) {
			return settings.getBackgroundRulerGap() / UNIT_PX;
		}
		return view.getXscale() / EuclidianView.SCALE_STANDARD;
	}

	/**
	 * @param view EuclidianView
	 * @return Distance of vertical square grid lines in pixels, or NaN when no square grid is shown
	 */
	static double getSquareGridStep(EuclidianView view) {
		EuclidianSettings settings = view.getSettings();
		if (settings == null) {
			return Double.NaN;
		}
		return switch (settings.getBackgroundType()) {
			case SQUARE_BIG -> settings.getBackgroundRulerGap();
			case SQUARE_SMALL -> settings.getBackgroundRulerGap() / 2;
			default -> Double.NaN;
		};
	}

	private static boolean isSquareGrid(BackgroundType type) {
		return type == BackgroundType.SQUARE_BIG || type == BackgroundType.SQUARE_SMALL;
	}

	private static GPoint2D getCenter(GeoImage image) {
		GeoPoint[] corners = corners(image);
		return new GPoint2D(
				(corners[1].getInhomX() + corners[2].getInhomX()) / 2,
				(corners[1].getInhomY() + corners[2].getInhomY()) / 2);
	}

	private static void translateHorizontally(GeoImage image, double dx) {
		for (GeoPoint corner : corners(image)) {
			corner.setCoords(corner.getInhomX() + dx, corner.getInhomY(), 1);
		}
	}

	private static GeoPoint[] corners(GeoImage image) {
		GeoPoint[] startPoints = image.getStartPoints();
		return new GeoPoint[] {startPoints[0], startPoints[1], startPoints[2]};
	}
}
