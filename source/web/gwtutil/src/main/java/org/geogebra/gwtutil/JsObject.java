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

package org.geogebra.gwtutil;

import org.jspecify.annotations.NonNull;

import jsinterop.base.Js;
import jsinterop.base.JsArrayLike;
import jsinterop.base.JsPropertyMap;

public final class JsObject {

	private JsObject() {}

	/**
	 * @param object DOM object
	 * @return DOM object as a property map
	 */
	public static @NonNull JsPropertyMap<Object> of(@NonNull Object object) {
		return Js.uncheckedCast(object);
	}

	/**
	 * Replacement for array.getAt in case the element at given index is guaranteed to be truthy.
	 * @param array array
	 * @param index index (0-based)
	 * @return element at given index
	 * @param <T> element type
	 */
	public static <T> @NonNull T getAt(JsArrayLike<T> array, int index) {
		T at = array.getAt(index);
		assert at != null : "Object should not be null";
		return at;
	}
}
