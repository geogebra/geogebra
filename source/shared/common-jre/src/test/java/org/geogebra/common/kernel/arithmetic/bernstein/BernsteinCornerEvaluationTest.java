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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.geogebra.common.euclidian.plot.implicit.BernsteinBoundingBox;
import org.geogebra.common.euclidian.plot.implicit.BernsteinMarchingRect;
import org.geogebra.common.euclidian.plot.implicit.BernsteinPlotCell;
import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Checks marching corner values and that corner reads do not populate normalization caches. */
@Issue("APPS-8066")
class BernsteinCornerEvaluationTest {
	@ParameterizedTest
	@CsvSource({"0,0", "0,4", "3,0", "1,1", "6,4", "9,9"})
	void marchingCornersMatchLegacyEvaluationWithoutNormalization(int degreeX, int degreeY) {
		BernsteinPolynomial2D polynomial = patch(degreeX, degreeY);
		double[] expected = legacyCorners(polynomial);
		BernsteinMarchingRect rect = new BernsteinMarchingRect(
				new BernsteinPlotCell(new BernsteinBoundingBox(-3, -2, 4, 5), polynomial));
		for (int i = 0; i < expected.length; i++) {
			assertSameBits(expected[i], rect.cornerAt(i));
		}
		assertSameBits(expected[0], rect.topLeft());
		assertSameBits(expected[1], rect.topRight());
		assertSameBits(expected[2], rect.bottomRight());
		assertSameBits(expected[3], rect.bottomLeft());
		assertNull(polynomial.dividedCoeffs);
		for (BernsteinPolynomial1D row : polynomial.coefficientRows()) {
			assertNull(row.dividedCoeffs);
		}
		// Creating the general evaluation cache later must preserve the same corner values.
		polynomial.evaluate(0.25, 0.75);
		assertCorners(expected, polynomial);
	}

	@ParameterizedTest
	@CsvSource({
		"0.0",
		"-0.0",
		"4.9E-324",
		"-4.9E-324",
		"1.7976931348623157E308",
		"-1.7976931348623157E308",
		"Infinity",
		"-Infinity",
		"NaN"
	})
	void cornersPreserveSpecialCoefficientValues(double value) {
		BernsteinPolynomial2D polynomial = patch(3, 2);
		polynomial.coefficientRows()[0].bernsteinCoeffs[0] = value;
		polynomial.coefficientRows()[0].bernsteinCoeffs[2] = value;
		polynomial.coefficientRows()[3].bernsteinCoeffs[0] = value;
		polynomial.coefficientRows()[3].bernsteinCoeffs[2] = value;
		assertCorners(legacyCorners(polynomial), polynomial);
		assertNull(polynomial.dividedCoeffs);
	}

	private static void assertCorners(double[] expected, BernsteinPolynomial2D polynomial) {
		assertSameBits(expected[0], polynomial.evaluate(0, 0));
		assertSameBits(expected[1], polynomial.evaluate(1, 0));
		assertSameBits(expected[2], polynomial.evaluate(1, 1));
		assertSameBits(expected[3], polynomial.evaluate(0, 1));
		assertSameBits(expected[0], polynomial.evaluate(-0.0, -0.0));
	}

	private static void assertSameBits(double expected, double actual) {
		assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual));
	}

	private static double[] legacyCorners(BernsteinPolynomial2D polynomial) {
		// The previous evaluator normalized every row before evaluating the selected endpoint.
		BernsteinPolynomial1D[] normalized = new BernsteinPolynomial1D[polynomial.degreeX + 1];
		for (int x = 0; x < normalized.length; x++) {
			normalized[x] =
					polynomial.coefficientRows()[x].divide(BinomialCache.get(polynomial.degreeX, x));
		}
		return new double[] {
			normalized[0].evaluate(0),
			normalized[polynomial.degreeX].evaluate(0),
			normalized[polynomial.degreeX].evaluate(1),
			normalized[0].evaluate(1)
		};
	}

	private static BernsteinPolynomial2D patch(int degreeX, int degreeY) {
		BernsteinPolynomial1D[] rows = new BernsteinPolynomial1D[degreeX + 1];
		for (int x = 0; x <= degreeX; x++) {
			double[] coefficients = new double[degreeY + 1];
			for (int y = 0; y <= degreeY; y++) {
				coefficients[y] = (x - 0.375 * degreeX + 2 * y - 0.625 * degreeY)
						* BinomialCache.get(degreeX, x)
						* BinomialCache.get(degreeY, y);
			}
			rows[x] = new BernsteinPolynomial1D(coefficients, 'y', -2, 5);
		}
		return new BernsteinPolynomial2D(rows, -3, 4, degreeX);
	}
}
