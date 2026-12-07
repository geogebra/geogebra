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

package org.geogebra.common.kernel.arithmetic;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.common.BaseUnitTest;
import org.geogebra.common.kernel.arithmetic.bernstein.BernsteinPolynomialConverter;
import org.geogebra.common.kernel.kernelND.GeoElementND;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.Test;

class BernsteinPolynomialConverterTest extends BaseUnitTest {
	@Test
	void testSupported() {
		shouldSupport("x^3+2xy^2 + 1=0");
		shouldSupport("x^3y + 2xy + 1=0");
		shouldSupport("(x^2 + y^2 - 1)^3 = x^2y^3");
		shouldNotSupport("sin(x) + cos(x) = 1");
		shouldNotSupport("sin^3(x) + (2cos(x))/5 = 1");
		shouldNotSupport("abs(x^3y^4)= 1");
	}

	@Test
	@Issue("APPS-8066")
	void degreeLimitIsUnchanged() {
		shouldSupport("x^9 + y^9 = 1");
		shouldNotSupport("x^10 + y = 1");
		shouldNotSupport("x + y^10 = 1");
		shouldNotSupport("x^64 + y^64 = 1");
	}

	private void shouldSupport(String command) {
		assertTrue(isSupported(command));
	}

	private void shouldNotSupport(String command) {
		assertFalse(isSupported(command));
	}

	private boolean isSupported(String command) {
		GeoElementND geo = add(command);
		return BernsteinPolynomialConverter.isSupported(geo);
	}
}
