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

package org.geogebra.common.euclidian.tools.notes;

import static org.geogebra.common.euclidian.EuclidianConstants.MODE_MEDIA_TEXT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.euclidian.EuclidianView;
import org.geogebra.common.euclidian.draw.DrawInlineText;
import org.geogebra.common.euclidian.tools.BaseToolTest;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.geos.GeoInline;
import org.geogebra.common.kernel.geos.GeoInlineText;
import org.geogebra.common.main.settings.config.AppConfigNotes;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for Notes-specific text tool.
 */
class NotesTextToolTest extends BaseToolTest {

	private EuclidianView view;

	@BeforeEach
	void setMode() {
		getApp().setConfig(new AppConfigNotes());
		setMode(MODE_MEDIA_TEXT);
		view = getApp().getActiveEuclidianView();
		view.setCoordSystem(250, 250, 50, 50);
	}

	@Test
	void inlineTextTool() {
		view.setCoordSystem(0, 0, 50, 50);
		click(30, 40);
		setMode(EuclidianConstants.MODE_MEDIA_TEXT);
		dragStart(70, 80);
		dragEnd(80, 220); // try to make the text 10x140px

		checkContent("a", "b");

		Construction cons = getApp().getKernel().getConstruction();
		GeoInlineText a = (GeoInlineText) cons.lookupLabel("a");
		GeoInlineText b = (GeoInlineText) cons.lookupLabel("b");

		assertEquals(0.6, a.getLocation().getX(), Kernel.MAX_PRECISION);
		assertEquals(-0.8, a.getLocation().getY(), Kernel.MAX_PRECISION);

		assertEquals(1.4, b.getLocation().getX(), Kernel.MAX_PRECISION);
		assertEquals(-1.6, b.getLocation().getY(), Kernel.MAX_PRECISION);

		assertEquals(250, a.getWidth(), Kernel.MAX_PRECISION);
		assertEquals(36, a.getHeight(), Kernel.MAX_PRECISION);

		assertEquals(36, b.getWidth(), Kernel.MAX_PRECISION);
		assertEquals(140, b.getHeight(), Kernel.MAX_PRECISION);
	}

	@ParameterizedTest
	@ValueSource(doubles = {25, 50, 100, 200, 400})
	@Issue("MOW-1945")
	void inlineTextToolKeepsDraggedSizeWhenZoomed(double scale) {
		EuclidianView view = getApp().getActiveEuclidianView();
		view.setCoordSystem(0, 0, scale, scale);
		setMode(EuclidianConstants.MODE_MEDIA_TEXT);
		dragStart(0, 0);
		dragEnd(220, 140);

		GeoInline text = (GeoInline) getApp().getKernel().getConstruction().getLastGeoElement();
		assertDraggedSize(text, 220, 140, scale);

		view.setCoordSystem(0, 0, scale * 2, scale * 2);
		getDrawable(text).update();
		assertEquals(440, text.getWidth());
		assertEquals(280, text.getHeight());
	}

	@ParameterizedTest
	@CsvSource({"0, 0, 250, 36", "9, 9, 250, 36", "20, 30, 36, 30", "30, 30, 36, 30"})
	@Issue("MOW-1944")
	void creationShouldRespectDragThreshold(int dx, int dy, int expectedWidth, int expectedHeight) {
		dragStart(300, 200);
		dragEnd(300 + dx, 200 + dy);

		GeoInlineText note = assertInstanceOf(GeoInlineText.class, lookup("a"));
		DrawInlineText drawable = (DrawInlineText) view.getDrawableFor(note);
		drawable.update();
		assertEquals(note.getWidth(), expectedWidth);
		assertEquals(note.getHeight(), expectedHeight);
	}
}
