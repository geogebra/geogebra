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

package org.geogebra.common.kernel.scripting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.gui.EdgeInsets;
import org.geogebra.common.kernel.ConstructionDefaults;
import org.geogebra.common.kernel.geos.GeoButton;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@Issue("APPS-8247")
class CmdButtonTest extends BaseUnitTest {

	@BeforeEach
	void setSafeArea() {
		getApp().getActiveEuclidianView().setSafeAreaInsets(new EdgeInsets(20, 30, 8, 8));
	}

	@Test
	void buttonShouldUseDefaultToolFontSize() {
		GeoButton button = add("Button(\"Test\")");
		assertEquals(ConstructionDefaults.DEFAULT_BUTTON_SIZE, button.getFontSizeMultiplier());
	}

	@Test
	void buttonShouldBePlacedInsideSafeArea() {
		GeoButton button = add("Button(\"Test\")");
		assertEquals(32, button.getAbsoluteScreenLocX());
		assertEquals(86, button.getAbsoluteScreenLocY());
	}

	@Test
	void newButtonsShouldBeStacked() {
		add("Button()");
		GeoButton button = add("Button(\"Test\")");
		assertEquals(32, button.getAbsoluteScreenLocX());
		assertEquals(134, button.getAbsoluteScreenLocY());
	}
}
