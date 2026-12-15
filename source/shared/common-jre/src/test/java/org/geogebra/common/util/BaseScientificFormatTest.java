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

package org.geogebra.common.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BaseScientificFormatTest {

	DummyFormat sciFormat(int digits) {
		return new DummyFormat(digits);
	}

	@ParameterizedTest
	@CsvSource({
		"5, 1.0000E0, 1.0000",
		"5, 1.0000E1, 10.000",
		"5, 1.0000E-1, 0.10000",
		"5, 1.0000E-2, 0.010000",
		"5, -1.0000E0, -1.0000",
		"5, -1.0000E1, -10.000",
		"5, -1.0000E-1, -0.10000",
		"5, 1.2345E0, 1.2345",
		"5, 1.0000E30, 1.0000E30",
		"5, 1.0000E-30, 1.0000E-30",
		"5, -1.0000E30, -1.0000E30",
		"5, -1.0000E-30, -1.0000E-30",
		"5, 0.0000E0, 0.0000",
		"3, 1.0E5, 100000",
		"3, 2.0E5, 200000"
	})
	void testPrettyPrint(int digits, String input, String expected) {
		assertEquals(expected, sciFormat(digits).prettyPrint(input));
	}

	private static final class DummyFormat extends ScientificFormatAdapter {
		private DummyFormat(int digits) {
			super(false, 10);
			setSigDigits(digits);
		}

		@Override
		public String format(double d) {
			return "";
		}
	}
}
