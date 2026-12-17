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

package org.geogebra.common.util.mathIT;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.geogebra.test.annotation.Issue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests for {@link Riemann}.
 */
@Issue("APPS-8292")
class RiemannTest {

	private static final double DELTA = 1E-12;
	/** Complex.gamma (Lanczos, 6 terms) limits the accuracy for Re(s) &lt; 1/2. */
	private static final double LANCZOS_DELTA = 1E-8;

	@Test
	void zetaOfPositiveIntegers() {
		assertZeta(Math.PI * Math.PI / 6, 0, 2, 0);
		assertZeta(1.2020569031595942, 0, 3, 0);
		assertZeta(Math.pow(Math.PI, 4) / 90, 0, 4, 0);
		assertZeta(1.0369277551433699, 0, 5, 0);
	}

	@Test
	void zetaForLargeRealPart() {
		assertZeta(1 + Math.pow(2, -40), 0, 40, 0);
		assertZeta(1, 0, 100, 0);
		assertZeta(1, 0, 100, 1E5);
	}

	@Test
	void zetaSpecialValues() {
		assertZeta(-0.5, 0, 0, 0);
		assertZeta(-1.4603545088095868, 0, 0.5, 0);
		assertZeta(-0.2078862249773545, 0, -0.5, 0, LANCZOS_DELTA);
		assertZeta(-1.0 / 12, 0, -1, 0, LANCZOS_DELTA);
		assertZeta(1.0 / 120, 0, -3, 0, LANCZOS_DELTA);
		assertZeta(691.0 / 32760, 0, -11, 0, LANCZOS_DELTA);
	}

	@ParameterizedTest
	@ValueSource(doubles = {-2, -4, -10, -100, -1000})
	void zetaTrivialZeros(double s) {
		double[] zeta = Riemann.zeta(new double[] {s, 0});
		assertEquals(0, zeta[0], 0);
		assertEquals(0, zeta[1], 0);
	}

	@Test
	void zetaPole() {
		double[] zeta = Riemann.zeta(new double[] {1, 0});
		assertEquals(Double.POSITIVE_INFINITY, zeta[0]);
		assertTrue(Double.isNaN(zeta[1]));
	}

	@Test
	void zetaNearPole() {
		// zeta(1 + h) ~ 1/h + Euler-Mascheroni constant
		double h = 1E-6;
		assertZeta(1 / h + 0.5772156649015329, 0, 1 + h, 0, 1E-6);
		assertZeta(-1 / h + 0.5772156649015329, 0, 1 - h, 0, 1E-6);
	}

	@ParameterizedTest
	@ValueSource(doubles = {1E-20, -1E-20, 1E-10, -1E-10, 1E-6, -1E-6, 1E-3, -1E-3})
	void zetaNearZero(double s) {
		// Taylor expansion zeta(s) = -1/2 - ln(2 pi) / 2 * s + zeta''(0) / 2 * s^2
		// + zeta'''(0) / 6 * s^3 + O(s^4)
		double expected =
				-0.5 - 0.5 * Math.log(2 * Math.PI) * s - 1.0031782279542924 * s * s - 1.0007851 * s * s * s;
		assertZeta(expected, 0, s, 0, 1E-14 + Math.abs(1E-6 * s * s * s) + s * s * s * s);
	}

	@Test
	void zetaContinuousAcrossNearZeroSwitch() {
		for (double angle = 0.5; angle < 2 * Math.PI; angle += 0.5) {
			double re = Math.cos(angle);
			double im = Math.sin(angle);
			if (re >= 0.5) {
				continue;
			}
			double[] inside = Riemann.zeta(new double[] {re * (1 - 1E-12), im * (1 - 1E-12)});
			double[] outside = Riemann.zeta(new double[] {re * (1 + 1E-12), im * (1 + 1E-12)});
			assertEquals(inside[0], outside[0], 1E-8, "Re at angle " + angle);
			assertEquals(inside[1], outside[1], 1E-8, "Im at angle " + angle);
		}
	}

	@Test
	void zetaForLargeImaginaryPartOffCriticalLine() {
		assertZeta(5.46637393975, -0.42957621189, 0.7, 1E7, 1E-9);
		// Consistency with the Riemann-Siegel formula on the critical line
		double[] em = Riemann.zeta(new double[] {0.5 + 1E-15, 2E6});
		double[] rs = Riemann.zeta(new double[] {0.5, 2E6});
		assertEquals(rs[0], em[0], 1E-8);
		assertEquals(rs[1], em[1], 1E-8);
		// Beyond the summation limit, NaN rather than a wrong value
		double[] tooBig = Riemann.zeta(new double[] {0.7, 2E7});
		assertTrue(Double.isNaN(tooBig[0]));
		assertTrue(Double.isNaN(tooBig[1]));
	}

	@Test
	void zetaNaN() {
		double[] zeta = Riemann.zeta(new double[] {Double.NaN, 0});
		assertTrue(Double.isNaN(zeta[0]));
		assertTrue(Double.isNaN(zeta[1]));
		zeta = Riemann.zeta(new double[] {0, Double.NaN});
		assertTrue(Double.isNaN(zeta[0]));
		assertTrue(Double.isNaN(zeta[1]));
	}

	@Test
	void zetaOfComplexNumbers() {
		assertZeta(0.5821580597520036, -0.9268485643308071, 1, 1);
		assertZeta(1.1503557032549017, -0.4375308659196079, 2, 1);
	}

	@Test
	void zetaInLeftHalfPlane() {
		assertZeta(0.0033002236853241, -0.4181554491413217, 0, 1, LANCZOS_DELTA);
		assertZeta(0.0948136204081638, -0.6565295204750360, 0.4, 1, LANCZOS_DELTA);
		assertZeta(0.2689944157539997, -1.2884234180483116, 0.3, 20, LANCZOS_DELTA);
		assertZeta(0.0660167906451707, 1.6826178547185275, -3, 7, LANCZOS_DELTA);
		assertZeta(0.1242472655723152, -0.0157077495273107, -1.5, 2, LANCZOS_DELTA);
	}

	@ParameterizedTest
	@ValueSource(
			doubles = {
				14.134725141734693,
				21.022039638771555,
				25.010857580145688,
				7005.062866175,
				-14.134725141734693
			})
	void zetaNontrivialZeros(double t) {
		double[] zeta = Riemann.zeta(new double[] {0.5, t});
		assertEquals(0, Math.hypot(zeta[0], zeta[1]), 1E-8);
		assertEquals(0, Riemann.z(t), 1E-8);
	}

	@Test
	void zetaConjugateSymmetry() {
		double[][] args = {{0.5, 3}, {-3, 7}, {2, 50}, {0.5, 6000}, {-200, 10}, {0.3, 500}};
		for (double[] s : args) {
			double[] zeta = Riemann.zeta(s);
			double[] zetaConj = Riemann.zeta(new double[] {s[0], -s[1]});
			assertEquals(zeta[0], zetaConj[0], relTol(zeta));
			assertEquals(-zeta[1], zetaConj[1], relTol(zeta));
		}
	}

	@Test
	void zetaLargeNegativeOddIntegersHaveAlternatingSign() {
		// zeta(1 - 2n) = -B_2n / 2n has sign (-1)^n
		double zeta155 = Riemann.zeta(new double[] {-155, 0})[0];
		double zeta157 = Riemann.zeta(new double[] {-157, 0})[0];
		assertTrue(Double.isFinite(zeta155) && zeta155 > 0);
		assertTrue(Double.isFinite(zeta157) && zeta157 < 0);
	}

	@Test
	void zetaRiemannSiegelMatchesEulerMaclaurin() {
		// sigma = 0.5 uses Riemann-Siegel for t >= 5000, Euler-Maclaurin otherwise
		for (double t : new double[] {5000, 6000, 10000}) {
			double[] rs = Riemann.zeta(new double[] {0.5, t});
			double[] em = Riemann.zeta(new double[] {0.5 + 1E-13, t});
			assertEquals(em[0], rs[0], 1E-9);
			assertEquals(em[1], rs[1], 1E-9);
		}
	}

	@Test
	void chiTimesChiOfReflectionIsOne() {
		double[][] args = {{0.3, 2}, {-2.5, 1}, {0.1, 100}, {0.2, 400}, {-160, 3}};
		for (double[] s : args) {
			double[] product =
					Complex.multiply(Riemann.chi(s), Riemann.chi(new double[] {1 - s[0], -s[1]}));
			assertEquals(1, product[0], 1E-9);
			assertEquals(0, product[1], 1E-9);
		}
	}

	@Test
	void chiZerosAtNonPositiveEvenIntegers() {
		for (double s : new double[] {0, -2, -4, -200}) {
			double[] chi = Riemann.chi(new double[] {s, 0});
			assertEquals(0, chi[0], 0);
			assertEquals(0, chi[1], 0);
		}
	}

	@ParameterizedTest
	@ValueSource(doubles = {0.5, 5, 11.9, 12.1, 50, 250, 6000})
	void chiOnCriticalLineIsExpOfMinusTwoITheta(double t) {
		double[] chi = Riemann.chi(new double[] {0.5, t});
		double theta = Riemann.theta(t);
		assertEquals(Math.cos(2 * theta), chi[0], 1E-9);
		assertEquals(-Math.sin(2 * theta), chi[1], 1E-9);
	}

	@Test
	void thetaSpecialValues() {
		assertEquals(0, Riemann.theta(0), 0);
		assertTrue(Double.isNaN(Riemann.theta(Double.NaN)));
		// Gram points g_{-1}, g_0, g_1: theta(g_n) = n * pi
		assertEquals(-Math.PI, Riemann.theta(9.666908056130192), 1E-10);
		assertEquals(0, Riemann.theta(17.845599540396720), 1E-10);
		assertEquals(Math.PI, Riemann.theta(23.170282701246308), 1E-10);
	}

	@ParameterizedTest
	@ValueSource(doubles = {0.1, 3, 12, 100, 1E6})
	void thetaIsOdd(double t) {
		assertEquals(-Riemann.theta(t), Riemann.theta(-t), 0);
	}

	@Test
	void thetaContinuousAtSeriesSwitch() {
		assertEquals(Riemann.theta(12 - 1E-9), Riemann.theta(12), 1E-8);
	}

	@Test
	void thetaAgreesWithLnGamma() {
		for (double t : new double[] {1, 7, 13, 40, 200}) {
			double expected = Complex.lnGamma(new double[] {0.25, t / 2})[1] - t / 2 * Math.log(Math.PI);
			// lnGamma's imaginary part may be reduced modulo 2 pi
			double diff = Math.IEEEremainder(Riemann.theta(t) - expected, 2 * Math.PI);
			assertEquals(0, diff, LANCZOS_DELTA);
		}
	}

	@Test
	void zSpecialValues() {
		assertEquals(-1.4603545088095868, Riemann.z(0), DELTA);
		assertTrue(Double.isNaN(Riemann.z(Double.NaN)));
	}

	@ParameterizedTest
	@ValueSource(doubles = {1, 10, 30, 4999, 5001, 20000})
	void zIsEvenAndRealValuedZeta(double t) {
		assertEquals(Riemann.z(t), Riemann.z(-t), 0);
		double[] zeta = Riemann.zeta(new double[] {0.5, t});
		assertEquals(Complex.abs(zeta), Math.abs(Riemann.z(t)), 1E-9);
	}

	@Test
	void zSignChangesBetweenZeros() {
		assertTrue(Riemann.z(10) < 0);
		assertTrue(Riemann.z(17) > 0);
		assertTrue(Riemann.z(23) < 0);
	}

	private static void assertZeta(double expectedRe, double expectedIm, double re, double im) {
		assertZeta(expectedRe, expectedIm, re, im, DELTA);
	}

	private static void assertZeta(
			double expectedRe, double expectedIm, double re, double im, double relDelta) {
		double[] zeta = Riemann.zeta(new double[] {re, im});
		double tol = relDelta * Math.max(1, Math.hypot(expectedRe, expectedIm));
		assertEquals(expectedRe, zeta[0], tol, "Re zeta(" + re + "+" + im + "i)");
		assertEquals(expectedIm, zeta[1], tol, "Im zeta(" + re + "+" + im + "i)");
	}

	private static double relTol(double[] z) {
		return 1E-12 * Math.max(1, Complex.abs(z));
	}
}
