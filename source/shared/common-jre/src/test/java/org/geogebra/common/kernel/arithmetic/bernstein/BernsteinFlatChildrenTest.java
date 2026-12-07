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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Random;

import org.geogebra.test.annotation.Issue;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Bitwise comparisons against row construction, including recursive flat children and cold paths.
 */
@Issue("APPS-8066")
class BernsteinFlatChildrenTest {
	private static final double[] SAMPLES = {0, -0.0, 1, 0.37, -0.25, 1.5};

	@ParameterizedTest
	@CsvSource({"0,0", "0,5", "5,0", "1,1", "2,7", "7,2", "6,6", "9,9", "3,64", "64,3"})
	void recursiveChildrenMatchRowReferenceBeforeMaterialization(int degreeX, int degreeY) {
		for (int variant = 0; variant < 8; variant++) {
			BernsteinPolynomial2D parent = patch(degreeX, degreeY, variant);
			compareTree(parent, parent, 3);
		}
	}

	@Test
	void replacingSourceRowsDoesNotChangeRetainedChildMetadata() {
		BernsteinPolynomial2D parent = patch(5, 3, 0);
		BernsteinPolynomial2D[][] expected = BernsteinSubdivisionTest.eagerReferenceSplit(parent);
		BernsteinPolynomial2D[][] actual = parent.split();
		BernsteinPolynomial1D[] source = parent.coefficientRows();
		for (int i = 0; i < source.length; i++) {
			source[i] = new BernsteinPolynomial1D(new double[] {1, 2, 3, 4}, 'z', -100, 100);
		}
		for (int x = 0; x < 2; x++) {
			for (int y = 0; y < 2; y++) {
				if (expected[x][y] != null) {
					assertNotNull(actual[x][y]);
					assertEquals(expected[x][y].toString(), actual[x][y].toString());
				}
			}
		}
		compareChildren(expected, actual, 0);
	}

	@ParameterizedTest
	@ValueSource(
			strings = {
				"evaluate",
				"substituteX",
				"substituteY",
				"derivativeX",
				"derivativeY",
				"monotonicity",
				"format",
				"copy",
				"mutate"
			})
	void coldOperationsMatchRowChildren(@NonNull String operation) {
		for (int variant = 0; variant < 8; variant++) {
			BernsteinPolynomial2D parent = patch(5, 3, variant);
			BernsteinPolynomial2D[][] expected = BernsteinSubdivisionTest.eagerReferenceSplit(parent);
			BernsteinPolynomial2D[][] actual = parent.split();
			for (int x = 0; x < 2; x++) {
				for (int y = 0; y < 2; y++) {
					BernsteinPolynomial2D a = expected[x][y];
					BernsteinPolynomial2D b = actual[x][y];
					if (a == null) {
						assertNull(b);
						continue;
					}
					assertNotNull(b);
					switch (operation) {
						case "substituteX", "substituteY":
							String variable = "substituteX".equals(operation) ? "x" : "y";
							for (double t : SAMPLES) {
								assert1D(a.substitute(variable, t), b.substitute(variable, t));
							}
							break;
						case "derivativeX":
							assertValues(a.derivativeX(), b.derivativeX());
							break;
						case "derivativeY":
							assertValues(a.derivativeY(), b.derivativeY());
							break;
						case "monotonicity":
							assertEquals(
									a.onlyOnePartialDerivativeHasSolution(), b.onlyOnePartialDerivativeHasSolution());
							break;
						case "format":
							assertEquals(a.toString(), b.toString());
							break;
						case "copy":
							assertValues(new BernsteinPolynomial2D(a), new BernsteinPolynomial2D(b));
							break;
						case "mutate":
							// Mutating one child must not change its siblings or the parent.
							assertNullableValues(a.splitCoefficients(), b.splitCoefficients());
							assertValues(a, b);
							assertNullableValues(a.splitCoefficients(), b.splitCoefficients());
							break;
						default:
							assertValues(a, b);
					}
				}
			}
			// Includes the children not yet visited when an earlier sibling was mutated.
			compareChildren(expected, actual, 0);
		}
	}

	private static void compareTree(
			@NonNull BernsteinPolynomial2D expected, @NonNull BernsteinPolynomial2D actual, int depth) {
		assertEquals(expected.getSign(), actual.getSign());
		assertEquals(expected.isConstant(), actual.isConstant());
		assertEquals(
				expected.onlyOnePartialDerivativeHasSolution(),
				actual.onlyOnePartialDerivativeHasSolution());
		// These reads precede any operation that could materialize the flat coefficients.
		for (double x : new double[] {0, 1, -0.0}) {
			for (double y : new double[] {0, 1, -0.0}) {
				assertBits(expected.evaluate(x, y), actual.evaluate(x, y));
			}
		}
		if (depth > 0) {
			assertNull(actual.dividedCoeffs);
			BernsteinPolynomial2D[][] rowChildren =
					BernsteinSubdivisionTest.eagerReferenceSplit(expected);
			BernsteinPolynomial2D[][] flatChildren = actual.split();
			// Alternate degree and overwrite every shared workspace before visiting the children.
			patch(11, 13, 0).split();
			compareChildren(rowChildren, flatChildren, depth - 1);
		}
		assertValues(expected, actual);
		BernsteinPolynomial1D[] rows = expected.coefficientRows();
		BernsteinPolynomial1D[] actualRows = actual.coefficientRows();
		for (int i = 0; i < rows.length; i++) {
			assertEquals(rows[i].getSign(), actualRows[i].getSign());
			assert1D(rows[i], actualRows[i]);
		}
	}

	private static void compareChildren(
			@NonNull BernsteinPolynomial2D[][] expected,
			@NonNull BernsteinPolynomial2D[][] actual,
			int depth) {
		for (int x = 0; x < 2; x++) {
			for (int y = 0; y < 2; y++) {
				if (expected[x][y] == null) {
					assertNull(actual[x][y]);
				} else {
					assertNotNull(actual[x][y]);
					compareTree(expected[x][y], actual[x][y], depth);
				}
			}
		}
	}

	private static void assertNullableValues(
			@Nullable BernsteinPolynomial2D expected, @Nullable BernsteinPolynomial2D actual) {
		if (expected == null) {
			assertNull(actual);
		} else {
			assertNotNull(actual);
			assertValues(expected, actual);
		}
	}

	private static void assertValues(
			@NonNull BernsteinPolynomial2D expected, @NonNull BernsteinPolynomial2D actual) {
		for (double x : SAMPLES) {
			for (double y : SAMPLES) {
				assertBits(expected.evaluate(x, y), actual.evaluate(x, y));
			}
		}
	}

	private static void assert1D(
			@NonNull BernsteinPolynomial1D expected, @NonNull BernsteinPolynomial1D actual) {
		assertEquals(expected.bernsteinCoeffs.length, actual.bernsteinCoeffs.length);
		for (int i = 0; i < expected.bernsteinCoeffs.length; i++) {
			assertBits(expected.bernsteinCoeffs[i], actual.bernsteinCoeffs[i]);
		}
		for (double t : SAMPLES) {
			assertBits(expected.evaluate(t), actual.evaluate(t));
		}
	}

	private static void assertBits(double expected, double actual) {
		assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual));
	}

	private static @NonNull BernsteinPolynomial2D patch(int degreeX, int degreeY, int variant) {
		Random random = new Random(8066);
		BernsteinPolynomial1D[] rows = new BernsteinPolynomial1D[degreeX + 1];
		double[] special = {
			0,
			-0.0,
			Double.MIN_VALUE,
			-Double.MIN_VALUE,
			Double.MAX_VALUE,
			-Double.MAX_VALUE,
			Double.NaN,
			Double.POSITIVE_INFINITY,
			Double.NEGATIVE_INFINITY
		};
		for (int i = 0; i <= degreeX; i++) {
			double[] coefficients = new double[degreeY + 1];
			for (int j = 0; j <= degreeY; j++) {
				coefficients[j] = switch (variant) {
					case 1 -> special[random.nextInt(special.length)];
					case 2 -> Double.NaN;
					case 3 -> (i + j) % 2 == 0 ? Double.MAX_VALUE : -Double.MAX_VALUE;
					case 4 -> (i + j) % 2 == 0 ? Double.MIN_VALUE : -Double.MIN_VALUE;
					case 5 -> -0.0;
					case 6 -> i == 0 ? Double.NaN : 1;
					case 7 -> 1;
					default -> random.nextDouble() - 0.5;
				};
			}
			// Row metadata deliberately differs; lazy materialization must preserve it.
			rows[i] = new BernsteinPolynomial1D(coefficients, i % 2 == 0 ? 'y' : 't', -i - 2, i + 3);
		}
		return new BernsteinPolynomial2D(rows, -9, 7, degreeX);
	}
}
