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

package org.geogebra.common.contextmenu;

import org.geogebra.common.main.Localization;
import org.geogebra.common.util.AttributedString;
import org.jspecify.annotations.NonNull;

/**
 * Items of the "Math Templates" submenu in the algebra view input context menu.
 */
public enum MathTemplateContextMenuItem implements ContextMenuItem {
	Vector("Vector"),
	Matrix("Matrix"),
	Integral("Integral"),
	Sum("SumTemplate"),
	Product("ProductTemplate"),
	PiecewiseFunction("PiecewiseFunction");

	private final String translationKey;

	MathTemplateContextMenuItem(String translationKey) {
		this.translationKey = translationKey;
	}

	@Override
	public @NonNull AttributedString getLocalizedTitle(@NonNull Localization localization) {
		return new AttributedString(localization.getMenu(translationKey));
	}
}
