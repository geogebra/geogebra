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

package org.geogebra.common.geogebra3D.kernel3D.euclidian3D;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.geogebra3D.euclidian3D.EuclidianController3D;
import org.geogebra.common.geogebra3D.euclidian3D.EuclidianView3D;
import org.geogebra.common.jre.headless.EuclidianController3DNoGui;
import org.geogebra.common.jre.headless.EuclidianView3DNoGui;
import org.geogebra.test.BaseAppTestSetup;
import org.geogebra.test.TestEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EuclidianController3DTest extends BaseAppTestSetup {

	private static final double DELTA = 1E-6;

	private EuclidianController3D controller;
	private EuclidianView3D view;

	@BeforeEach
	void setUp() {
		setupClassicApp();
		controller = new EuclidianController3DNoGui(getApp(), getKernel());
		controller.setDraggingDelay(0);
		view = new EuclidianView3DNoGui(controller, getApp().getSettings().getEuclidian(3));
		// make sure we always drag the background
		view.setShowAxis(false);
		view.setShowPlane(false);
		view.setMode(EuclidianConstants.MODE_MOVE);
	}

	@ParameterizedTest
	@ValueSource(booleans = {true, false})
	void rightButtonDragShouldRotateView(boolean rightClickEnabled) {
		getApp().setRightClickEnabled(rightClickEnabled);
		view.setRotXYinDegrees(-60, 20);

		controller.wrapMousePressed(rightButton(100, 100));
		controller.wrapMouseDragged(rightButton(115, 105), true);
		controller.wrapMouseDragged(rightButton(130, 110), true);
		// normally called from the rendering loop; releasing the button drops pending animation
		view.updateAnimation();
		controller.wrapMouseReleased(rightButton(130, 110));

		// 1px corresponds to 1 degree
		assertEquals(-90, view.getAngleA(), DELTA);
		assertEquals(30, view.getAngleB(), DELTA);
		assertEquals(EuclidianConstants.MODE_MOVE, controller.getMode());
	}

	private static TestEvent rightButton(int x, int y) {
		return new TestEvent(x, y, null, true);
	}
}
