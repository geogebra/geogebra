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

package org.geogebra.common.kernel.arithmetic.bernstein;

import org.jspecify.annotations.NonNull;

/** Midpoint subdivision of normalized Bernstein control points using reusable scratch space. */
final class BernsteinSubdivision {
	private BernsteinSubdivision() {
		// Utility class.
	}

	/**
	 * Splits one strided control sequence. The lower output may alias the input; neither output
	 * retains the shared work buffer. Callers must use this single-threaded workspace sequentially.
	 */
	static void split(
			@NonNull double[] coefficients,
			int offset,
			int stride,
			int degree,
			@NonNull double[] lower,
			@NonNull double[] upper) {
		double[] work = BernsteinCache.subdivisionLine(degree + 1);
		for (int i = 0; i <= degree; i++) {
			work[i] = coefficients[offset + i * stride];
		}
		lower[offset] = work[0];
		upper[offset + degree * stride] = work[degree];
		for (int level = 1; level <= degree; level++) {
			for (int i = 0; i <= degree - level; i++) {
				work[i] = 0.5 * work[i] + 0.5 * work[i + 1];
			}
			lower[offset + level * stride] = work[0];
			upper[offset + (degree - level) * stride] = work[degree - level];
		}
	}
}
