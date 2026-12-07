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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;
import java.util.Random;

import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.Test;

/** Regression tests for subdivision, mutation and shared workspaces of different degrees. */
@Issue("APPS-8066")
class BernsteinSubdivisionTest {
	private static final double[] SAMPLES = {0, 0.125, 0.37, 0.75, 1};

	@Test
	void splitUpdatesEvaluationAndCanBeRepeated() {
		BernsteinPolynomial1D polynomial = new BernsteinPolynomial1D(new double[] {1, 2, 4}, 'x', 0, 1);
		assertEquals(1.75, polynomial.evaluate(0.5));
		BernsteinPolynomial1D[] halves = polynomial.split();
		assertSame(polynomial, halves[0]);
		for (double t : SAMPLES) {
			assertEquals(1 + 3 * Math.pow(t / 2, 2), halves[0].evaluate(t), 1E-14);
			assertEquals(1 + 3 * Math.pow((t + 1) / 2, 2), halves[1].evaluate(t), 1E-14);
		}
		polynomial.split();
		for (double t : SAMPLES) {
			assertEquals(1 + 3 * Math.pow(t / 4, 2), polynomial.evaluate(t), 1E-14);
		}
	}

	@Test
	void interleavedOneDimensionalDegrees() {
		BernsteinPolynomial1D high = linear(64);
		BernsteinPolynomial1D low = linear(2);
		for (int i = 0; i < 3; i++) {
			assertEquals(0.37, high.evaluate(0.37), 1E-14);
			assertEquals(0.37, low.evaluate(0.37), 1E-14);
		}
		for (int degree : new int[] {2, 64, 1, 8, 64, 0}) {
			BernsteinPolynomial1D[] halves = linear(degree).split();
			for (double t : SAMPLES) {
				assertEquals(degree == 0 ? 0 : t / 2, halves[0].evaluate(t), 1E-14);
				assertEquals(degree == 0 ? 0 : (t + 1) / 2, halves[1].evaluate(t), 1E-14);
			}
		}
	}

	@Test
	void additionInvalidatesCachedValuesAndSigns() {
		BernsteinPolynomial1D polynomial =
				new BernsteinPolynomial1D(new double[] {-1, -2, -1}, 'x', 0, 1);
		assertEquals(-1, polynomial.evaluate(0.75));
		polynomial.plus(new BernsteinPolynomial1D(new double[] {0, 2, 2}, 'x', 0, 1));
		assertFalse(polynomial.hasNoSolution());
		assertEquals(0.5, polynomial.evaluate(0.75), 1E-14);
		assertEquals(0, polynomial.split()[0].evaluate(1), 1E-14);
	}

	@Test
	void linearCombinationInvalidatesCachedValuesAndSigns() {
		BernsteinPolynomial1D polynomial = new BernsteinPolynomial1D(new double[] {1, 2, 1}, 'x', 0, 1);
		assertEquals(1, polynomial.evaluate(0.75));
		polynomial.linearCombinationInPlace(2, linear(2), -4);
		assertFalse(polynomial.hasNoSolution());
		assertEquals(-1, polynomial.evaluate(0.75), 1E-14);
		assertEquals(0, polynomial.split()[0].evaluate(1), 1E-14);
	}

	@Test
	void interleavedTwoDimensionalDegreesAndRectangularPatches() {
		BernsteinPolynomial2D high = quadratic(64, 64);
		BernsteinPolynomial2D low = quadratic(2, 3);
		for (int i = 0; i < 3; i++) {
			assertEquals(quadraticValue(0.37, 0.75), high.evaluate(0.37, 0.75), 1E-13);
			assertEquals(quadraticValue(0.37, 0.75), low.evaluate(0.37, 0.75), 1E-13);
		}
		for (int[] degrees : new int[][] {{2, 5}, {8, 3}, {64, 2}, {2, 64}, {64, 64}}) {
			BernsteinPolynomial2D parent = quadratic(degrees[0], degrees[1]);
			BernsteinPolynomial2D[][] children = parent.split();
			for (int i = 0; i < 2; i++) {
				for (int j = 0; j < 2; j++) {
					assertNotNull(children[i][j]);
					assertQuadraticRestriction(children[i][j], i / 2.0, j / 2.0, 0.5, 0.5);
				}
			}
			assertQuadraticRestriction(parent, 0, 0, 1, 1);
		}
	}

	@Test
	void childrenOwnTheirCoefficientsAcrossFurtherSplits() {
		BernsteinPolynomial2D parent = quadratic(5, 3);
		BernsteinPolynomial2D[][] children = parent.split();
		BernsteinPolynomial2D[][] grandchildren = children[0][0].split();
		for (int i = 0; i < 2; i++) {
			for (int j = 0; j < 2; j++) {
				if (grandchildren[i][j] != null) {
					assertQuadraticRestriction(grandchildren[i][j], i / 4.0, j / 4.0, 0.25, 0.25);
				}
				assertQuadraticRestriction(children[i][j], i / 2.0, j / 2.0, 0.5, 0.5);
			}
		}
		assertQuadraticRestriction(parent, 0, 0, 1, 1);
	}

	@Test
	void splitCoefficientsInvalidatesTwoDimensionalEvaluationCache() {
		BernsteinPolynomial2D polynomial = quadratic(3, 5);
		polynomial.evaluate(0.37, 0.75);
		BernsteinPolynomial2D upper = polynomial.splitCoefficients();
		assertNotNull(upper);
		assertQuadraticRestriction(polynomial, 0, 0, 1, 0.5);
		assertQuadraticRestriction(upper, 0, 0.5, 1, 0.5);
		polynomial.splitCoefficients();
		assertQuadraticRestriction(polynomial, 0, 0, 1, 0.25);
	}

	@Test
	void randomControlPointsAgreeWithIndependentBasisEvaluation() {
		Random random = new Random(8066);
		for (int[] degrees :
				new int[][] {{0, 4}, {5, 0}, {2, 7}, {7, 2}, {8, 8}, {3, 64}, {64, 3}, {64, 64}}) {
			double[][] controls = new double[degrees[0] + 1][degrees[1] + 1];
			for (double[] row : controls) {
				for (int j = 0; j < row.length; j++) {
					row[j] = random.nextDouble() * 2 - 1;
				}
			}
			BernsteinPolynomial2D[][] children = fromControls(controls).split();
			for (int i = 0; i < 2; i++) {
				for (int j = 0; j < 2; j++) {
					if (children[i][j] == null) {
						continue;
					}
					for (double u : SAMPLES) {
						for (double v : SAMPLES) {
							assertEquals(
									basisValue(controls, (u + i) / 2, (v + j) / 2),
									children[i][j].evaluate(u, v),
									1E-13);
						}
					}
				}
			}
		}
	}

	@Test
	void constantEvaluationAndSignPruningArePreserved() {
		for (double value : new double[] {-2, 2}) {
			BernsteinPolynomial2D polynomial = fromControls(new double[][] {{value}});
			assertEquals(value, polynomial.evaluate(0.37, 0.75));
			for (BernsteinPolynomial2D[] row : polynomial.split()) {
				for (BernsteinPolynomial2D child : row) {
					assertNull(child);
				}
			}
		}
	}

	@Test
	void subdivisionPrunesOnlyTheUniformSignChildren() {
		BernsteinPolynomial2D[][] children =
				fromControls(new double[][] {{-0.25, 0.75}, {0.75, 1.75}}).split();
		assertNotNull(children[0][0]);
		assertNull(children[0][1]);
		assertNull(children[1][0]);
		assertNull(children[1][1]);
		for (double u : SAMPLES) {
			for (double v : SAMPLES) {
				assertEquals((u + v) / 2 - 0.25, children[0][0].evaluate(u, v), 1E-14);
			}
		}
	}

	@Test
	void subdivisionPreservesDerivativesAndSubstitution() {
		BernsteinPolynomial2D child = quadratic(5, 3).split()[1][0];
		assertNotNull(child);
		BernsteinPolynomial2D dx = child.derivativeX();
		BernsteinPolynomial2D dy = child.derivativeY();
		for (double u : SAMPLES) {
			for (double v : SAMPLES) {
				assertEquals((u + 1 - 0.9) / 2, dx.evaluate(u, v), 1E-13);
				assertEquals((2 * v - 1.6) / 2, dy.evaluate(u, v), 1E-13);
			}
			assertEquals(child.evaluate(0.37, u), child.substitute("x", 0.37).evaluate(u), 1E-13);
			assertEquals(child.evaluate(u, 0.37), child.substitute("y", 0.37).evaluate(u), 1E-13);
		}
	}

	@Test
	void childConstructionMatchesEagerReferenceIncludingNonfiniteValues() {
		Random random = new Random(8066);
		double[] special = {
			0,
			-0.0,
			Double.MIN_VALUE,
			-Double.MIN_VALUE,
			Double.NaN,
			Double.POSITIVE_INFINITY,
			Double.NEGATIVE_INFINITY,
			Double.MAX_VALUE
		};
		for (int[] degrees : new int[][] {{0, 0}, {0, 4}, {5, 0}, {2, 7}, {8, 8}, {64, 3}}) {
			for (int sample = 0; sample < 12; sample++) {
				double[][] controls = new double[degrees[0] + 1][degrees[1] + 1];
				for (double[] row : controls) {
					for (int j = 0; j < row.length; j++) {
						row[j] = sample % 2 == 0
								? random.nextDouble() - 0.5
								: special[random.nextInt(special.length)];
					}
				}
				assertConstructionMatchesReference(fromControls(controls), 2);
			}
		}
	}

	@Test
	void allNanRowsPreventPruningButPartiallyNanPositiveRowsDoNot() {
		BernsteinPolynomial2D[][] children =
				fromControls(new double[][] {{Double.NaN, 1}, {1, 1}}).split();
		assertNotNull(children[0][0]);
		assertNotNull(children[1][0]);
		assertNull(children[0][1]);
		assertNull(children[1][1]);
		assertEquals(BinomialCoefficientsSign.None, children[0][0].coefficientRows()[0].getSign());
	}

	@Test
	void pruningHandlesUniformAndUndefinedRowsBetweenRetainedPatches() {
		for (double value :
				new double[] {0, -0.0, 1, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
				}) {
			for (int nanRow : new int[] {-1, 0, 4, 8}) {
				double[][] controls = new double[9][4];
				for (int i = 0; i < controls.length; i++) {
					Arrays.fill(controls[i], i == nanRow ? Double.NaN : value);
				}
				assertConstructionMatchesReference(fromControls(controls), 2);
				assertQuadraticRestriction(quadratic(3, 7).split()[0][1], 0, 0.5, 0.5, 0.5);
			}
		}
	}

	@Test
	void binomialRowsAreCompleteAfterPartialCachePopulation() {
		BinomialCache.get(73, 73);
		for (int degree : new int[] {73, 2, 99, 100, 8, 73}) {
			double[] row = BinomialCache.getRow(degree);
			for (int k = 0; k <= degree; k++) {
				assertEquals(BinomialCache.get(degree, k), row[k]);
			}
		}
	}

	private static void assertConstructionMatchesReference(
			BernsteinPolynomial2D polynomial, int depth) {
		BernsteinPolynomial2D[][] expected = eagerReferenceSplit(polynomial);
		BernsteinPolynomial2D[][] actual = polynomial.split();
		for (int x = 0; x < 2; x++) {
			for (int y = 0; y < 2; y++) {
				if (expected[x][y] == null) {
					assertNull(actual[x][y]);
					continue;
				}
				BernsteinPolynomial2D child = actual[x][y];
				assertNotNull(child);
				assertEquals(expected[x][y].getSign(), child.getSign());
				for (int i = 0; i <= child.degreeX; i++) {
					assertEquals(
							expected[x][y].coefficientRows()[i].getSign(), child.coefficientRows()[i].getSign());
					assertArrayEquals(
							expected[x][y].coefficientRows()[i].bernsteinCoeffs,
							child.coefficientRows()[i].bernsteinCoeffs);
				}
				if (depth > 1) {
					assertConstructionMatchesReference(child, depth - 1);
				}
			}
		}
	}

	// Preserve the old eager construction as an oracle for pruning and cached signs.
	static BernsteinPolynomial2D[][] eagerReferenceSplit(BernsteinPolynomial2D parent) {
		int width = parent.degreeX + 1;
		int height = parent.coefficientRows()[0].degree + 1;
		double[][] patches = new double[4][width * height];
		for (int i = 0; i < width; i++) {
			for (int j = 0; j < height; j++) {
				patches[0][i * height + j] = parent.coefficientRows()[i].bernsteinCoeffs[j]
						/ BinomialCache.get(width - 1, i)
						/ BinomialCache.get(height - 1, j);
			}
		}
		for (int j = 0; j < height; j++) {
			BernsteinSubdivision.split(patches[0], j, height, width - 1, patches[0], patches[2]);
		}
		for (int i = 0; i < width; i++) {
			BernsteinSubdivision.split(patches[0], i * height, 1, height - 1, patches[0], patches[1]);
			BernsteinSubdivision.split(patches[2], i * height, 1, height - 1, patches[2], patches[3]);
		}
		BernsteinPolynomial2D[][] children = new BernsteinPolynomial2D[2][2];
		for (int p = 0; p < 4; p++) {
			BernsteinPolynomial1D[] rows = new BernsteinPolynomial1D[width];
			for (int i = 0; i < width; i++) {
				double[] coefficients = new double[height];
				for (int j = 0; j < height; j++) {
					coefficients[j] = patches[p][i * height + j]
							* BinomialCache.get(width - 1, i)
							* BinomialCache.get(height - 1, j);
				}
				rows[i] = parent.coefficientRows()[i].newInstance(coefficients);
			}
			children[p / 2][p % 2] = BernsteinPolynomial2D.create(rows, 0, 1, width - 1);
		}
		return children;
	}

	private static BernsteinPolynomial1D linear(int degree) {
		double[] coefficients = new double[degree + 1];
		for (int i = 0; i <= degree; i++) {
			coefficients[i] = degree == 0 ? 0 : BinomialCache.get(degree, i) * i / degree;
		}
		return new BernsteinPolynomial1D(coefficients, 'x', 0, 1);
	}

	private static BernsteinPolynomial2D quadratic(int degreeX, int degreeY) {
		double[][] controls = new double[degreeX + 1][degreeY + 1];
		for (int i = 0; i <= degreeX; i++) {
			for (int j = 0; j <= degreeY; j++) {
				controls[i][j] = (double) i * (i - 1) / (degreeX * (degreeX - 1))
						+ (double) 2 * j * (j - 1) / (degreeY * (degreeY - 1))
						- 0.9 * i / degreeX
						- 1.6 * j / degreeY
						+ 0.4;
			}
		}
		return fromControls(controls);
	}

	private static BernsteinPolynomial2D fromControls(double[][] controls) {
		int degreeX = controls.length - 1;
		int degreeY = controls[0].length - 1;
		BernsteinPolynomial1D[] rows = new BernsteinPolynomial1D[degreeX + 1];
		for (int i = 0; i <= degreeX; i++) {
			double[] coefficients = new double[degreeY + 1];
			for (int j = 0; j <= degreeY; j++) {
				coefficients[j] =
						controls[i][j] * BinomialCache.get(degreeX, i) * BinomialCache.get(degreeY, j);
			}
			rows[i] = new BernsteinPolynomial1D(coefficients, 'y', 0, 1);
		}
		return new BernsteinPolynomial2D(rows, 0, 1, degreeX);
	}

	private static double basisValue(double[][] controls, double x, double y) {
		int degreeX = controls.length - 1;
		int degreeY = controls[0].length - 1;
		double value = 0;
		for (int i = 0; i <= degreeX; i++) {
			for (int j = 0; j <= degreeY; j++) {
				value += controls[i][j]
						* BinomialCache.get(degreeX, i)
						* Math.pow(x, i)
						* Math.pow(1 - x, degreeX - i)
						* BinomialCache.get(degreeY, j)
						* Math.pow(y, j)
						* Math.pow(1 - y, degreeY - j);
			}
		}
		return value;
	}

	private static void assertQuadraticRestriction(
			BernsteinPolynomial2D polynomial, double x, double y, double width, double height) {
		for (double u : SAMPLES) {
			for (double v : SAMPLES) {
				assertEquals(
						quadraticValue(x + width * u, y + height * v), polynomial.evaluate(u, v), 1E-13);
			}
		}
	}

	private static double quadraticValue(double x, double y) {
		return x * x + 2 * y * y - 0.9 * x - 1.6 * y + 0.4;
	}
}
