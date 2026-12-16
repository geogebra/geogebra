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

package org.geogebra.common.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

import org.geogebra.common.awt.AwtFactory;
import org.geogebra.common.factories.AwtFactoryCommon;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.editor.MathFieldInternal;
import org.geogebra.editor.share.io.latex.ParseException;
import org.geogebra.editor.share.io.latex.Parser;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.himamis.retex.renderer.share.platform.FactoryProvider;

class MathFieldTapTest {

	private static final int FAR_RIGHT = 10000;

	private MathFieldCommon mathField;
	private MathFieldInternal internal;

	@BeforeAll
	static void setupFactoryProvider() {
		FactoryProvider.setInstance(new FactoryProviderCommon());
		AwtFactory.setPrototypeIfNull(new AwtFactoryCommon());
	}

	@BeforeEach
	void setUp() {
		mathField = new MathFieldCommon(new TemplateCatalog(), null);
		internal = mathField.getInternal();
		mathField.insertString("7+");
	}

	@Test
	void tapOnCaretShowsButtons() {
		internal.onPointerUp(FAR_RIGHT, 0);
		assertTrue(mathField.isCopyPasteButtonsVisible());
	}

	@Test
	void tapAwayFromCaretMovesCaretAndHidesButtons() {
		internal.onPointerUp(FAR_RIGHT, 0);
		internal.onPointerUp(0, 0);
		assertFalse(mathField.isCopyPasteButtonsVisible());
		assertEquals(List.of(0), mathField.getCaretPath());
	}

	@Test
	void tapOnCaretOfReadOnlyInputDoesNotShowButtons() {
		internal.setReadOnly(true);
		internal.onPointerUp(FAR_RIGHT, 0);
		assertFalse(mathField.isCopyPasteButtonsVisible());
	}

	@Test
	@Issue("APPS-8354")
	void tapOnLongFormulaMovesCaretQuickly() throws ParseException {
		String factor = "((x^(2)+y^(2)-12)^(2)-0.35)";
		String input = String.join("*", Collections.nCopies(100, factor)) + "=0";
		internal.setFormula(new Parser(new TemplateCatalog()).parse(input));
		// the first tap loads the fonts and classes, which is slow only once
		internal.onPointerUp(0, 0);
		assertTimeout(Duration.ofSeconds(1), () -> internal.onPointerUp(Integer.MAX_VALUE, 0));
		assertEquals(List.of(internal.getFormula().getRootNode().size()), mathField.getCaretPath());
	}
}
