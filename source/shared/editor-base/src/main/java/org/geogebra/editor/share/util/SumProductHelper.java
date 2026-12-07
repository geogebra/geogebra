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

package org.geogebra.editor.share.util;

import java.util.function.BooleanSupplier;

import org.geogebra.editor.share.catalog.Tag;
import org.geogebra.editor.share.catalog.TemplateCatalog;
import org.geogebra.editor.share.tree.FunctionNode;
import org.geogebra.editor.share.tree.Node;
import org.geogebra.editor.share.tree.SequenceNode;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Structure of sums and products: start value ("variable = start value"), end value, expression. */
public final class SumProductHelper {
	public static final int START_VALUE = 0;
	public static final int END_VALUE = 1;
	public static final int EXPRESSION = 2;

	// MATH_TEMPLATES preview feature, set by PreviewFeature; remove with the flag (APPS-8194)
	private static BooleanSupplier templatesEnabled = () -> false;

	private SumProductHelper() {
		// utility class
	}

	/**
	 * @param enabled tells whether sums and products are shown as templates, checked on each use
	 */
	public static void setTemplatesEnabled(@NonNull BooleanSupplier enabled) {
		templatesEnabled = enabled;
	}

	/**
	 * @param node editor tree node
	 * @return whether the node is a sum or a product
	 */
	public static boolean isSumOrProduct(@Nullable Node node) {
		return node instanceof FunctionNode function
				&& (function.getName() == Tag.SUM || function.getName() == Tag.PRODUCT);
	}

	/**
	 * @param commandName internal command name
	 * @return sum or product tag for the command, null for other commands
	 */
	public static @Nullable Tag getTag(@Nullable String commandName) {
		if (!templatesEnabled.getAsBoolean()) {
			return null;
		}
		return "Sum".equals(commandName) ? Tag.SUM : "Product".equals(commandName) ? Tag.PRODUCT : null;
	}

	/**
	 * @param catalog template catalog
	 * @param tag sum or product tag
	 * @return new sum or product with empty fields
	 */
	public static @NonNull FunctionNode create(@NonNull TemplateCatalog catalog, @NonNull Tag tag) {
		FunctionNode function = new FunctionNode(catalog.getGeneral(tag));
		for (int i = 0; i < function.size(); i++) {
			function.setChild(i, new SequenceNode());
		}
		return function;
	}
}
