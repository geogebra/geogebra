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

import static org.geogebra.common.euclidian.EuclidianConstants.MODE_PROTRACTOR;
import static org.geogebra.common.euclidian.EuclidianConstants.MODE_RULER;
import static org.geogebra.common.euclidian.EuclidianConstants.MODE_TRIANGLE_PROTRACTOR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.awt.GPoint2D;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.background.BackgroundType;
import org.geogebra.common.kernel.geos.GeoImage;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.main.settings.config.AppConfigNotes;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MeasurementToolSizingTest extends BaseUnitTest {
	private static final double DELTA = 1E-6;
	private static final int RULER_WIDTH = 1051;
	private static final int RULER_HEIGHT = 71;
	private static final int TRIANGLE_WIDTH = 879;
	private static final int TRIANGLE_HEIGHT = 440;

	private MeasurementController controller;
	private EuclidianView view;

	@BeforeEach
	void setUp() {
		getApp().setConfig(new AppConfigNotes());
		view = getApp().getActiveEuclidianView();
		view.setCoordSystem(400, 300, EuclidianView.SCALE_STANDARD, EuclidianView.SCALE_STANDARD);
		controller = new MeasurementController(this::createToolImage, () -> view);
	}

	private GeoImage createToolImage(int mode, String fileName, Consumer<GeoImage> onImageLoaded) {
		GeoImage image = new GeoImage(getConstruction());
		image.setMeasurementTool(true);
		int width = mode == MODE_RULER ? RULER_WIDTH : TRIANGLE_WIDTH;
		int height = mode == MODE_RULER ? RULER_HEIGHT : TRIANGLE_HEIGHT;
		image.setImageFileName(fileName, width, height);
		image.initStartPoint(new GeoPoint(getConstruction(), 0, 0, 1), 0);
		image.initStartPoint(new GeoPoint(getConstruction(), width / view.getXscale(), 0, 1), 1);
		image.setLabel(null);
		onImageLoaded.accept(image);
		return image;
	}

	@Test
	@Issue("MOW-1903")
	void toolIsPinnedAndFlexibleOnFirstShow() {
		controller.toggleActiveTool(MODE_RULER);
		assertTrue(controller.isActiveToolPinned());
		assertEquals(MeasurementToolSizeMode.FLEXIBLE, controller.getActiveToolSizeMode());
		assertEquals(RULER_WIDTH, screenWidth(), DELTA);
	}

	@Test
	@Issue("MOW-1903")
	void stateIsKeptPerTool() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolPinned(false);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		assertTrue(controller.isActiveToolPinned());
		assertEquals(MeasurementToolSizeMode.FLEXIBLE, controller.getActiveToolSizeMode());
		controller.toggleActiveTool(MODE_RULER);
		assertFalse(controller.isActiveToolPinned());
		assertEquals(MeasurementToolSizeMode.MATCH_SCALE, controller.getActiveToolSizeMode());
	}

	@Test
	@Issue("MOW-1903")
	void pinnedToolMovesWithCanvas() {
		controller.toggleActiveTool(MODE_RULER);
		GPoint2D center = centerRW();
		zoomAndPan(2, 100);
		assertPointEquals(center, centerRW());
	}

	@Test
	@Issue("MOW-1903")
	void unpinnedFlexibleToolKeepsScreenPositionAndSize() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolPinned(false);
		GPoint2D center = centerOnScreen();
		zoomAndPan(2, 100);
		assertPointEquals(center, centerOnScreen());
		assertEquals(RULER_WIDTH, screenWidth(), DELTA);
	}

	@Test
	@Issue("MOW-1903")
	void unpinnedMatchScaleToolFollowsCanvasWhenZooming() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.setActiveToolPinned(false);
		GPoint2D center = centerRW();
		double width = screenWidth();
		zoomAndPan(2, 100);
		assertPointEquals(center, centerRW());
		assertEquals(2 * width, screenWidth(), DELTA);
	}

	@Test
	@Issue("MOW-1903")
	void pinStateTakesEffectOnNextCoordSystemChange() {
		controller.toggleActiveTool(MODE_RULER);
		zoomAndPan(2, 100);
		controller.setActiveToolPinned(false);
		GPoint2D center = centerOnScreen();
		zoomAndPan(1.5, -50);
		assertPointEquals(center, centerOnScreen());
	}

	@Test
	@Issue("MOW-1903")
	void matchScaleUsesZoomFactorAndKeepsCenter() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolPinned(false);
		zoomAndPan(2, 0);
		GPoint2D center = centerOnScreen();
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		assertEquals(2 * RULER_WIDTH, screenWidth(), DELTA);
		assertPointEquals(center, centerOnScreen());
	}

	@Test
	@Issue("MOW-1903")
	void flexibleSizeResetsToFitToScreen() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		zoomAndPan(3, 0);
		GPoint2D center = centerOnScreen();
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.FLEXIBLE);
		assertEquals(RULER_WIDTH, screenWidth(), DELTA);
		assertPointEquals(center, centerOnScreen());
	}

	@Test
	@Issue("MOW-1903")
	void sizeModeKeepsRotationAndCenter() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolPinned(false);
		rotateAroundCenter(Math.PI / 6);
		double angle = image().getAngle();
		zoomAndPan(2, 0);
		GPoint2D center = centerOnScreen();
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		assertEquals(angle, image().getAngle(), DELTA);
		assertPointEquals(center, centerOnScreen());
		assertEquals(2 * RULER_WIDTH, screenWidth(), DELTA);
	}

	@Test
	@Issue("MOW-1903")
	void matchScaleAlignsRulerToSquareGrid() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_BIG);
		view.getSettings().setBackgroundRulerGap(60);
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		assertEquals(RULER_WIDTH * 60 / 50.0, screenWidth(), DELTA);
		assertCenterOnGridLine();
	}

	@Test
	@Issue("MOW-1903")
	void unpinnedMatchScaleRulerStaysAlignedToGridWhenZooming() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_BIG);
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.setActiveToolPinned(false);
		zoomAndPan(1.37, 23);
		assertCenterOnGridLine();
	}

	@Test
	@Issue("MOW-1903")
	void matchScaleAlignsTriangleProtractorToSquareGrid() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_SMALL);
		view.getSettings().setBackgroundRulerGap(60);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		assertEquals(TRIANGLE_WIDTH * 60 / 50.0, screenWidth(), DELTA);
		assertCenterOnGridLine();
	}

	@Test
	@Issue("MOW-1903")
	void unpinnedMatchScaleTriangleProtractorStaysAlignedToGridWhenZooming() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_BIG);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.setActiveToolPinned(false);
		zoomAndPan(0.83, -41);
		assertCenterOnGridLine();
	}

	@Test
	@Issue("MOW-1903")
	void unpinnedMatchScaleRulerStaysOnScreenWhenPanning() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_BIG);
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.setActiveToolPinned(false);
		GPoint2D center = centerOnScreen();
		zoomAndPan(1, 23);
		assertPointEquals(center, centerOnScreen());
	}

	@Test
	@Issue("MOW-1903")
	void resizingSwitchesMatchScaleToFlexible() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.onToolResized(image());
		assertEquals(MeasurementToolSizeMode.FLEXIBLE, controller.getActiveToolSizeMode());
	}

	@Test
	@Issue("MOW-1903")
	void resizingOtherElementKeepsMatchScale() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.onToolResized(new GeoImage(getConstruction()));
		assertEquals(MeasurementToolSizeMode.MATCH_SCALE, controller.getActiveToolSizeMode());
	}

	@Test
	@Issue("MOW-1903")
	void matchScaleIsAppliedOnNextShow() {
		controller.toggleActiveTool(MODE_RULER);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.toggleActiveTool(MODE_RULER);
		zoomAndPan(2, 0);
		controller.toggleActiveTool(MODE_RULER);
		assertEquals(MeasurementToolSizeMode.MATCH_SCALE, controller.getActiveToolSizeMode());
		assertEquals(2 * RULER_WIDTH, screenWidth(), DELTA);
		assertEquals(0, image().getAngle(), DELTA);
	}

	@Test
	@Issue("MOW-1903")
	void matchScaleToolIsAlignedToGridOnNextShow() {
		view.getSettings().setBackgroundType(BackgroundType.SQUARE_BIG);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		controller.setActiveToolSizeMode(MeasurementToolSizeMode.MATCH_SCALE);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		zoomAndPan(1.37, 23);
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		assertCenterOnGridLine();
	}

	@Test
	@Issue("MOW-1903")
	void halfCircleProtractorHasNoSizeOptions() {
		controller.toggleActiveTool(MODE_PROTRACTOR);
		assertFalse(controller.isToolImageWithSizeModes(image()));
		controller.setActiveToolPinned(false);
		assertTrue(controller.isActiveToolPinned());
	}

	@Test
	@Issue("MOW-1903")
	void rulerAndTriangleProtractorHaveSizeOptions() {
		controller.toggleActiveTool(MODE_RULER);
		assertTrue(controller.isToolImageWithSizeModes(image()));
		controller.toggleActiveTool(MODE_TRIANGLE_PROTRACTOR);
		assertTrue(controller.isToolImageWithSizeModes(image()));
	}

	private void zoomAndPan(double zoomFactor, double pan) {
		view.setCoordSystem(
				view.getXZero() * zoomFactor + pan,
				view.getYZero() * zoomFactor + pan,
				view.getXscale() * zoomFactor,
				view.getYscale() * zoomFactor);
		controller.onCoordSystemChanged();
	}

	private GeoImage image() {
		return controller.getActiveToolImage();
	}

	private double screenWidth() {
		return MeasurementToolLayout.getScreenWidth(image(), view);
	}

	private GPoint2D centerRW() {
		GeoPoint[] corners = image().getStartPoints();
		return new GPoint2D(
				(corners[1].getInhomX() + corners[2].getInhomX()) / 2,
				(corners[1].getInhomY() + corners[2].getInhomY()) / 2);
	}

	private GPoint2D centerOnScreen() {
		GPoint2D center = centerRW();
		return new GPoint2D(view.toScreenCoordXd(center.x), view.toScreenCoordYd(center.y));
	}

	private void rotateAroundCenter(double angle) {
		GPoint2D center = centerRW();
		for (int i = 0; i < 3; i++) {
			GeoPoint corner = image().getStartPoints()[i];
			double dx = corner.getInhomX() - center.x;
			double dy = corner.getInhomY() - center.y;
			corner.setCoords(
					center.x + dx * Math.cos(angle) - dy * Math.sin(angle),
					center.y + dx * Math.sin(angle) + dy * Math.cos(angle),
					1);
		}
	}

	private void assertCenterOnGridLine() {
		double gridStep = MeasurementToolLayout.getSquareGridStep(view);
		double offset = (centerOnScreen().x - view.getXZero()) / gridStep;
		assertEquals(Math.round(offset), offset, DELTA);
	}

	private static void assertPointEquals(GPoint2D expected, GPoint2D actual) {
		assertEquals(expected.x, actual.x, DELTA);
		assertEquals(expected.y, actual.y, DELTA);
	}
}
