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

package org.geogebra.common.gui.dialog.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.kernel.geos.GeoText;
import org.geogebra.common.plugin.EventType;
import org.geogebra.common.properties.impl.objects.FontSizeProperty;
import org.geogebra.test.TestErrorHandler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class TextBuilderTest extends BaseUnitTest {

	private int eventCounter = 0;

	@Test
	void shouldOnlyFireOneEvent() {
		TextBuilder textBuilder = new TextBuilder(getApp(), add("(1,1)"), false, true);
		getApp().getEventDispatcher().addEventListener(evt -> {
			assertEquals(EventType.ADD, evt.type);
			assertEquals("text1", evt.target.getLabelSimple());
			assertTrue(((GeoText) evt.target).isLaTeX(), "text should be LaTeX");
			eventCounter++;
		});
		textBuilder.createText("\"\\sqrt{2}\"", TestErrorHandler.INSTANCE, Assertions::assertTrue);
		assertEquals(1, eventCounter);
	}

	@Test
	void shouldCopyFontSize() {
		TextStyle textStyle = new TextStyle();
		TextBuilder textBuilder = new TextBuilder(getApp(), add("(1,1)"), false, textStyle);
		textStyle.setTextSize(FontSizeProperty.FontSize.EXTRA_LARGE);
		textBuilder.createText("\"foo\"", TestErrorHandler.INSTANCE, Assertions::assertTrue);
		assertEquals(
				FontSizeProperty.FontSize.EXTRA_LARGE.getMultiplier(),
				((GeoText) lookup("text1")).getFontSizeMultiplier());
	}
}
