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

package org.geogebra.common.euclidian;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.awt.GGraphicsCommon;
import org.geogebra.common.awt.GPoint;
import org.geogebra.common.euclidian.measurement.MeasurementController;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.geos.GeoConic;
import org.geogebra.common.kernel.geos.GeoCurveCartesian;
import org.geogebra.common.main.settings.config.AppConfigNotes;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BoundingBoxTest extends BaseEuclidianControllerTest {

	@BeforeEach
	void setupNotes() {
		setUpController();
		getApp().setConfig(new AppConfigNotes());
		getApp().setMode(EuclidianConstants.MODE_SELECT_MOW);
	}

	@Test
	@Issue("MOW-1518")
	void hittingHandlerShouldHavePriority() {
		GeoConic circle = add("Circle((1,-1),1)");
		circle.setAlphaValue(1);
		click(50, 50);
		getApp().getActiveEuclidianView().repaintView();
		// hit drag handler in the center: should be accepted
		dragStart(100, 100);
		assertEquals(
				EuclidianBoundingBoxHandler.BOTTOM_RIGHT,
				getApp().getActiveEuclidianView().getHitHandler());
		// hit drag handler at the border of the hit zone: still accepted
		dragStart(114, 100);
		assertEquals(
				EuclidianBoundingBoxHandler.BOTTOM_RIGHT,
				getApp().getActiveEuclidianView().getHitHandler());
		assertTrue(circle.isSelected(), "circle should be selected");
		// hit too far
		dragStart(115, 100);
		assertEquals(
				EuclidianBoundingBoxHandler.UNDEFINED, getApp().getActiveEuclidianView().getHitHandler());
		assertFalse(circle.isSelected(), "circle should not be selected");
	}

	@Test
	void rotateCurve() {
		GeoCurveCartesian curve = add("BezierCurve((0,0),(2,0),(1,2),(3,2))");
		EuclidianView view = getApp().getActiveEuclidianView();
		view.getEuclidianController().selectAndShowSelectionUI(curve);
		RotateBoundingBox rotateBoundingBox = new RotateBoundingBox(
				view.getEuclidianController(), new MeasurementController(null, () -> null));
		view.getEuclidianController().lastMouseLoc = new GPoint(0, 100);
		view.getEuclidianController().isMultiResize = true;
		rotateBoundingBox.rotate(view.getBoundingBox().getRectangle(), 100, 100);
		assertEquals(
				"BezierCurve((0.87507, -0.69099), (2.49254, 0.48535),"
						+ " (0.50746, 1.51465), (2.12493, 2.69099))",
				curve.getDefinition(StringTemplate.editTemplate));
	}

	@Test
	@Issue("MOW-1820")
	void fixedSizeGeoHasNoHandler() {
		GeoConic circle = add("Circle((1,-1),1)");
		circle.setAlphaValue(1);
		circle.setFixedSize(true);
		click(50, 50);
		getApp().getActiveEuclidianView().repaintView();
		// fixedSize = true -> no handlers
		dragStart(100, 100);
		assertEquals(
				EuclidianBoundingBoxHandler.UNDEFINED, getApp().getActiveEuclidianView().getHitHandler());
		// fixedSize = false -> handlers visible
		circle.setFixedSize(false);
		getApp().getActiveEuclidianView().repaintView();
		dragStart(100, 100);
		assertEquals(
				EuclidianBoundingBoxHandler.BOTTOM_RIGHT,
				getApp().getActiveEuclidianView().getHitHandler());
	}

	@Test
	@Issue("MOW-1820")
	void fixedSizeGeoStillMovable() {
		GeoConic circle = add("Circle((1,-1),1)");
		circle.setAlphaValue(1);
		circle.setFixedSize(true);
		click(50, 50);
		getApp().getActiveEuclidianView().repaintView();
		assertEquals("Circle((1, -1), 1)", circle.getDefinition(StringTemplate.algebraTemplate));
		// fixed size circle still movable
		dragStart(50, 50);
		dragEnd(100, 100);
		assertEquals("Circle((2, -2), 1)", circle.getDefinition(StringTemplate.algebraTemplate));
	}

	@Test
	@Issue("APPS-1930")
	void boundingBoxAfterSelectAll() {
		add("BezierCurve((0,0),(2,0),(1,2),(3,2))");
		EuclidianView view = getApp().getActiveEuclidianView();
		getApp().getSelectionManager().selectAll(-1);
		view.paint(new GGraphicsCommon());
		assertInstanceOf(CurveBoundingBox.class, view.getBoundingBox());
	}
}
