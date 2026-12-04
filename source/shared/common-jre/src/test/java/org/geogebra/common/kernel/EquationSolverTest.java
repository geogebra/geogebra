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

package org.geogebra.common.kernel;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class EquationSolverTest {

	private static final double DELTA = 1E-8;

	@Test
	void testQuarticDegenerate() {
		// (x+5)^2 (16x^2 - 72x + 501)
		assertQuarticRoots(new double[] {12525.0, 3210.0, 181.0, 88.0, 16.0}, -5);
	}

	@Test
	void testQuarticQuadrupleRoot() {
		// (x-3)^4
		assertQuarticRoots(new double[] {81, -108, 54, -12, 1}, 3, 3, 3, 3);
	}

	@Test
	void testQuarticTwoDoubleRoots() {
		// (x^2-1)^2
		assertQuarticRoots(new double[] {1, 0, -2, 0, 1}, -1, -1, 1, 1);
		// (x-1)^2 (x-3)^2
		assertQuarticRoots(new double[] {9, -24, 22, -8, 1}, 1, 1, 3, 3);
	}

	@Test
	void testQuarticComplexDoubleRoots() {
		// (x^2+1)^2
		assertQuarticRoots(new double[] {1, 0, 2, 0, 1});
	}

	@Test
	void testFlatConicIntersection() {
		assertQuarticRoots(
				new double[] {4900200.0, 79240.0, -88778.0, -720.0, 405.0}, -10.10584546052466, -10);
	}

	@Test
	void testNearlyIdenticalRoots() {
		// (x-1)^2*(x-10)^2 + eps(x), where eps is a cubic with tiny coefficients
		assertQuarticRoots(
				new double[] {100.05, -220.06, 141.0105, -22.0005, 1},
				0.9999999999999255,
				1.000499999999718,
				10,
				10);
	}

	@Test
	void testFlatConicIntersectionPoly() {
		assertPolynomialRoots(
				new double[] {4900200.0, 79240.0, -88778.0, -720.0, 405.0},
				-10.105845460524938,
				-10.105845460524938,
				-10.10584546052468,
				-9.999999999999982);
	}

	private void assertPolynomialRoots(double[] coeff, double... expected) {
		int roots = new EquationSolver().laguerreAll(coeff, coeff.length);
		assertEquals(expected.length, roots);
		double[] actual = new double[roots];
		System.arraycopy(coeff, 0, actual, 0, roots);
		Arrays.sort(actual);
		assertArrayEquals(expected, actual, 0);
	}

	private void assertQuarticRoots(double[] coeff, double... expected) {
		double[] result = new double[4];
		int roots = new EquationSolver().solveQuartic(coeff, result, Kernel.STANDARD_PRECISION, true);
		assertEquals(expected.length, roots);
		double[] actual = Arrays.copyOf(result, roots);
		Arrays.sort(actual);
		assertArrayEquals(expected, actual, DELTA);
	}
}
