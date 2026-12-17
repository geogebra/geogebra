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

import static java.lang.Math.PI;
import static java.lang.Math.abs;
import static java.lang.Math.atan2;
import static java.lang.Math.ceil;
import static java.lang.Math.cos;
import static java.lang.Math.exp;
import static java.lang.Math.hypot;
import static java.lang.Math.log;
import static java.lang.Math.max;
import static java.lang.Math.pow;
import static java.lang.Math.sin;
import static java.lang.Math.sqrt;
import static org.geogebra.common.util.mathIT.Complex.ONE_;
import static org.geogebra.common.util.mathIT.Complex.add;
import static org.geogebra.common.util.mathIT.Complex.divide;
import static org.geogebra.common.util.mathIT.Complex.gamma;
import static org.geogebra.common.util.mathIT.Complex.lnGamma;
import static org.geogebra.common.util.mathIT.Complex.lnSin;
import static org.geogebra.common.util.mathIT.Complex.multiply;
import static org.geogebra.common.util.mathIT.Complex.power;
import static org.geogebra.common.util.mathIT.Complex.subtract;

import org.geogebra.common.kernel.arithmetic.MyDouble;

/**
 * Provides the Riemann zeta function zeta(s) for complex s in C, the functional-equation
 * factor chi(s), and the Riemann-Siegel functions Z(t) and theta(t).
 */
public final class Riemann {

	/** Legacy tolerance constant kept for API compatibility. */
	public static final double EPSILON = 1e-6;

	private static final double LOG_2 = log(2.0);
	private static final double LOG_PI = log(PI);
	private static final double TWO_PI = 2.0 * PI;

	/**
	 * Crossover where the 5-term Riemann-Siegel remainder O((2*pi/t)^(11/4))
	 * reaches the 53-bit IEEE-754 phase precision floor ulp(theta(t)).
	 */
	private static final double RIEMANN_SIEGEL_THRESHOLD = 5000.0;

	/**
	 * Largest |s| for Euler-Maclaurin summation, whose cost is linear in |s|
	 * (about 1.15 * |s| terms, a few seconds at the limit).
	 */
	private static final double EULER_MACLAURIN_MAX_ABS_S = 1.5E7;

	/** Precomputed log(n) table to avoid transcendental log calls in hot loops. */
	private static final int LOG_CACHE_SIZE = 256;

	private static final double[] LOG_TABLE = new double[LOG_CACHE_SIZE];

	/** B_{2k} / (2k)! for k = 1..10 (Euler-Maclaurin remainder coefficients). */
	private static final double[] BERNOULLI_OVER_FACT = {
		1.0 / 12.0,
		-1.0 / 720.0,
		1.0 / 30240.0,
		-1.0 / 1209600.0,
		1.0 / 47900160.0,
		-691.0 / 1307674368000.0,
		1.0 / 74724249600.0,
		-3617.0 / 10670622842880000.0,
		43867.0 / (798.0 * 6402373705728000.0),
		-174611.0 / (330.0 * 2432902008176640000.0)
	};

	/** B_{2k} / (2k * (2k - 1)) for k = 1..6 (Stirling series for lnGamma). */
	private static final double[] STIRLING_LNGAMMA = {
		1.0 / 12.0, -1.0 / 360.0, 1.0 / 1260.0, -1.0 / 1680.0, 1.0 / 1188.0, -691.0 / 360360.0
	};

	// Riemann-Siegel remainder polynomial coefficients (Edwards 1974, p. 158)
	// Stored in ascending powers of z^2 for Horner evaluation:
	// C0, C2, C4 are even in z; C1, C3 (with alternating sign baked in) are odd in z.
	private static final double[] C0_EVEN = {
		.38268343236508977173,
		.43724046807752044936,
		.13237657548034352332,
		-.01360502604767418865,
		-.01356762197010358089,
		-.00162372532314446528,
		.00029705353733379691,
		.00007943300879521470,
		.00000046556124614505,
		-.00000143272516309551,
		-.00000010354847112313,
		.00000001235792708386,
		.00000000178810838580,
		-.00000000003391414390,
		-.00000000001632663390,
		-.00000000000037851093,
		.00000000000009327423,
		.00000000000000522184,
		-.00000000000000033507,
		-.00000000000000003412,
		.00000000000000000058,
		.00000000000000000015
	};

	private static final double[] C1_ODD = {
		-.02682510262837534703,
		.01378477342635185305,
		.03849125048223508223,
		.00987106629906207647,
		-.00331075976085840433,
		-.00146478085779541508,
		-.00001320794062487696,
		.00005922748701847141,
		.00000598024258537345,
		-.00000096413224561698,
		-.00000018334733722714,
		.00000000446708756272,
		.00000000270963508218,
		.00000000007785288654,
		-.00000000002343762601,
		-.00000000000158301728,
		.00000000000012119942,
		.00000000000001458378,
		-.00000000000000028786,
		-.00000000000000008663,
		-.00000000000000000084,
		.00000000000000000036,
		.00000000000000000001
	};

	private static final double[] C2_EVEN = {
		.00518854283029316849,
		.00030946583880634746,
		-.01133594107822937338,
		.00223304574195814477,
		.00519663740886233021,
		.00034399144076208337,
		-.00059106484274705828,
		-.00010229972547935857,
		.00002088839221699276,
		.00000592766549309654,
		-.00000016423838362436,
		-.00000015161199700941,
		-.00000000590780369821,
		.00000000209115148595,
		.00000000017815649583,
		-.00000000001616407246,
		-.00000000000238069625,
		.00000000000005398265,
		.00000000000001975014,
		.00000000000000023333,
		-.00000000000000011188,
		-.00000000000000000416,
		.00000000000000000044,
		.00000000000000000003
	};

	private static final double[] C3_ODD = {
		-.00133971609071945690,
		.00374421513637939370,
		-.00133031789193214681,
		-.00226546607654717871,
		.00095484999985067304,
		.00060100384589636039,
		-.00010128858286776622,
		-.00006865733449299826,
		.00000059853667915386,
		.00000333165985123995,
		.00000021919289102435,
		-.00000007890884245681,
		-.00000000941468508130,
		.00000000095701162109,
		.00000000018763137453,
		-.00000000000443783768,
		-.00000000000224267385,
		-.00000000000003627687,
		.00000000000001763981,
		.00000000000000079608,
		-.00000000000000009420,
		-.00000000000000000713,
		.00000000000000000033,
		.00000000000000000004
	};

	private static final double[] C4_EVEN = {
		.00046483389361763382,
		-.00100566073653404708,
		.00024044856573725793,
		.00102830861497023219,
		-.00076578610717556442,
		-.00020365286803084818,
		.00023212290491068728,
		.00003260214424386520,
		-.00002557906251794953,
		-.00000410746443891574,
		.00000117811136403713,
		.00000024456561422485,
		-.00000002391582476734,
		-.00000000750521420704,
		.00000000013312279416,
		.00000000013440626754,
		.00000000000351377004,
		-.00000000000151915445,
		-.00000000000008915418,
		.00000000000001119589,
		.00000000000000105160,
		-.00000000000000005179,
		-.00000000000000000807,
		.00000000000000000011,
		.00000000000000000004
	};

	static {
		for (int i = 1; i < LOG_CACHE_SIZE; i++) {
			LOG_TABLE[i] = log(i);
		}
	}

	private Riemann() {}

	/**
	 * Functional-equation factor chi(s) such that zeta(s) = chi(s) * zeta(1 - s).
	 *
	 * @param s complex argument [Re(s), Im(s)]
	 * @return chi(s) as [Re, Im]
	 */
	public static double[] chi(double[] s) {
		double sigma = s[0];
		double t = s[1];

		if (sigma > 0.5) {
			return divide(1.0, chi(subtract(ONE_, s)));
		}

		// Exact zeros of chi(s) at non-positive even integers s = 0, -2, -4, ...
		if (t == 0.0 && sigma <= 0.0 && sigma % 2.0 == 0.0) {
			return new double[] {0.0, 0.0};
		}

		double[] oneMinusS = subtract(ONE_, s);
		double[] halfPiS = multiply(0.5 * PI, s);

		// Large |Im(s)|: combine all four factors in log-space to avoid sin & Gamma overflow
		if (abs(t) > 200.0) {
			double[] logChi = multiply(LOG_2, s);
			logChi = add(logChi, multiply(LOG_PI, subtract(s, ONE_)));
			logChi = add(logChi, lnGamma(oneMinusS));
			logChi = add(logChi, lnSin(halfPiS));
			return Complex.exp(logChi);
		}

		// Large negative Re(s) with moderate |Im(s)|: Gamma(1 - s) overflows for Re(s) < -170,
		// whereas 2^s * pi^(s - 1) * Gamma(1 - s) stays finite much further; keep sin outside
		// so negative values on the real axis require no branch-cut handling in lnSin.
		if (sigma < -150.0) {
			double[] logScale = multiply(LOG_2, s);
			logScale = add(logScale, multiply(LOG_PI, subtract(s, ONE_)));
			logScale = add(logScale, lnGamma(oneMinusS));
			return multiply(Complex.sin(halfPiS), Complex.exp(logScale));
		}

		double[] result = gamma(oneMinusS);
		result = multiply(result, Complex.sin(halfPiS));
		result = multiply(result, power(PI, subtract(s, ONE_)));
		result = multiply(result, power(2.0, s));
		return result;
	}

	/**
	 * Evaluates the Riemann zeta function zeta(s) for any complex number s = [Re(s), Im(s)].
	 *
	 * @param s complex argument [Re(s), Im(s)]
	 * @return zeta(s) as [Re, Im]
	 */
	public static double[] zeta(double[] s) {
		double sigma = s[0];
		double t = s[1];

		if (Double.isNaN(sigma) || Double.isNaN(t)) {
			return new double[] {Double.NaN, Double.NaN};
		}

		// Exact pole at s = 1
		if (sigma == 1.0 && t == 0.0) {
			return new double[] {Double.POSITIVE_INFINITY, Double.NaN};
		}

		// Exact special values on the real axis
		if (t == 0.0) {
			if (sigma == 0.0) {
				return new double[] {-0.5, 0.0};
			}
			// Trivial zeros at s = -2, -4, -6, ...
			if (sigma < 0.0 && sigma % 2.0 == 0.0) {
				return new double[] {0.0, 0.0};
			}
		}

		// Near s = 0, reflection would evaluate zeta(1 - s) next to its pole, and forming 1 - s
		// cancels the small displacement (reaching the exact pole for |s| < ulp(1) / 2).
		// Euler-Maclaurin summation is valid for every s != 1 and stays accurate here.
		if (sigma < 0.5 && hypot(sigma, t) < 1.0) {
			return eulerMaclaurinZeta(sigma, t);
		}

		// Reflection formula across the rest of the left half-plane Re(s) < 0.5
		if (sigma < 0.5) {
			return multiply(chi(s), zeta(new double[] {1.0 - sigma, -t}));
		}

		// Fast direct Dirichlet sum for large Re(s): 6 terms give full 53-bit precision
		// in BOTH real and imaginary parts (since (7/2)^(-36) < 2.5e-20 << 2^(-53)).
		if (sigma >= 36.0) {
			return directDirichletTail(sigma, t);
		}

		// Critical line for large |t|: O(sqrt(|t|)) Riemann-Siegel formula
		if (MyDouble.exactEqual(sigma, 0.5) && abs(t) >= RIEMANN_SIEGEL_THRESHOLD) {
			double absT = abs(t);
			double th = theta(absT);
			double zVal = riemannSiegelZ(absT, th);
			double re = zVal * cos(th);
			double im = -zVal * sin(th);
			return new double[] {re, t < 0.0 ? -im : im};
		}

		// General right half-plane Re(s) >= 0.5: dynamic Euler-Maclaurin summation
		return eulerMaclaurinZeta(sigma, t);
	}

	/**
	 * Riemann-Siegel (Hardy) Z-function Z(t) = exp(i * theta(t)) * zeta(1/2 + i * t).
	 * Even function on all of R: Z(-t) = Z(t), Z(0) = zeta(1/2).
	 *
	 * @param t real parameter on the critical line s = 1/2 + i*t
	 * @return Z(t)
	 */
	public static double z(double t) {
		if (Double.isNaN(t)) {
			return Double.NaN;
		}
		double absT = abs(t);
		double th = theta(absT);
		if (absT < RIEMANN_SIEGEL_THRESHOLD) {
			double[] zVal = eulerMaclaurinZeta(0.5, absT);
			return cos(th) * zVal[0] - sin(th) * zVal[1];
		}
		return riemannSiegelZ(absT, th);
	}

	/**
	 * Riemann-Siegel theta function theta(t) = Im(lnGamma(1/4 + i*t/2)) - (t/2)*ln(pi).
	 * Odd function on all of R: theta(-t) = -theta(t), theta(0) = 0.
	 *
	 * @param t real parameter on the critical line s = 1/2 + i*t
	 * @return theta(t)
	 */
	public static double theta(double t) {
		if (Double.isNaN(t)) {
			return Double.NaN;
		}
		if (t == 0.0) {
			return 0.0;
		}
		double sign = 1.0;
		double absT;
		if (t < 0.0) {
			sign = -1.0;
			absT = -t;
		} else {
			absT = t;
		}

		// For small |t| < 12, asymptotic Stirling at 1/4 + i*t/2 loses accuracy;
		// shift argument by +8 via Gamma recurrence and apply Stirling at Re(w) = 8.25.
		if (absT < 12.0) {
			double y = 0.5 * absT;
			double argShift = 0.0;
			for (int k = 0; k < 8; k++) {
				argShift += atan2(y, 0.25 + k);
			}
			double u = 8.25;
			double r2 = u * u + y * y;
			double lnR = 0.5 * log(r2);
			double phi = atan2(y, u);
			double im = (u - 0.5) * phi + y * (lnR - 1.0) - argShift - y * LOG_PI;

			// w^(-1) and w^(-2) for w = u + i*y
			double invRe = u / r2;
			double invIm = -y / r2;
			double inv2Re = invRe * invRe - invIm * invIm;
			double inv2Im = 2.0 * invRe * invIm;

			double pRe = invRe;
			double pIm = invIm;
			for (double v : STIRLING_LNGAMMA) {
				im += v * pIm;
				double nextRe = pRe * inv2Re - pIm * inv2Im;
				pIm = pRe * inv2Im + pIm * inv2Re;
				pRe = nextRe;
			}
			return sign * im;
		}

		// Asymptotic expansion up to O(t^(-11)) using Horner's rule in t^(-2)
		double invT = 1.0 / absT;
		double invT2 = invT * invT;
		double series = 1.0 / 48.0
				+ invT2
						* (7.0 / 5760.0
								+ invT2
										* (31.0 / 80640.0
												+ invT2
														* (127.0 / 430080.0
																+ invT2
																		* (511.0 / 1216512.0 + invT2 * (1414477.0 / 1475788800.0)))));
		double val = 0.5 * absT * (log(absT / TWO_PI) - 1.0) - PI / 8.0 + invT * series;
		return sign * val;
	}

	// ---- Private zero-allocation numerical kernels ----

	private static double[] directDirichletTail(double sigma, double t) {
		double sumRe = 1.0;
		double sumIm = 0.0;
		for (int n = 2; n <= 6; n++) {
			double lnN = LOG_TABLE[n];
			double mag = exp(-sigma * lnN);
			if (mag == 0.0) {
				break;
			}
			double phase = -t * lnN;
			sumRe += mag * cos(phase);
			sumIm += mag * sin(phase);
		}
		return new double[] {sumRe, sumIm};
	}

	private static double[] eulerMaclaurinZeta(double sigma, double t) {
		double absS = hypot(sigma, t);
		// The Bernoulli tail converges like (|s| / (2 * pi * N))^(2k), so N must grow with |s|;
		// a capped N silently produces wrong values. Beyond the cost limit, report NaN instead.
		if (absS > EULER_MACLAURIN_MAX_ABS_S) {
			return new double[] {Double.NaN, Double.NaN};
		}
		int nCap = max(14, (int) ceil(1.15 * absS + 14.0));

		double sumRe = 1.0;
		double sumIm = 0.0;
		for (int n = 2; n < nCap; n++) {
			double lnN = (n < LOG_CACHE_SIZE) ? LOG_TABLE[n] : log(n);
			double mag = exp(-sigma * lnN);
			double phase = -t * lnN;
			sumRe += mag * cos(phase);
			sumIm += mag * sin(phase);
		}

		double lnCapN = (nCap < LOG_CACHE_SIZE) ? LOG_TABLE[nCap] : log(nCap);
		double magN = exp(-sigma * lnCapN);
		double phaseN = -t * lnCapN;
		double nPowRe = magN * cos(phaseN);
		double nPowIm = magN * sin(phaseN);

		// + (1/2) * N^(-s)
		sumRe += 0.5 * nPowRe;
		sumIm += 0.5 * nPowIm;

		// + N^(1 - s) / (s - 1) via Smith's overflow/underflow-safe complex division
		double numRe = nCap * nPowRe;
		double numIm = nCap * nPowIm;
		double dsRe = sigma - 1.0;
		if (abs(dsRe) >= abs(t)) {
			double r = t / dsRe;
			double denom = dsRe + t * r;
			sumRe += (numRe + numIm * r) / denom;
			sumIm += (numIm - numRe * r) / denom;
		} else {
			double r = dsRe / t;
			double denom = t + dsRe * r;
			sumRe += (numRe * r + numIm) / denom;
			sumIm += (numIm * r - numRe) / denom;
		}

		// Bernoulli asymptotic tail: sum_{k=1}^M (B_{2k} / (2k)!) * (s)_{2k-1} * N^(-s - 2k + 1)
		double invN = 1.0 / nCap;
		double invN2 = invN * invN;
		double pRe = (sigma * nPowRe - t * nPowIm) * invN;
		double pIm = (sigma * nPowIm + t * nPowRe) * invN;

		sumRe += BERNOULLI_OVER_FACT[0] * pRe;
		sumIm += BERNOULLI_OVER_FACT[0] * pIm;

		for (int idx = 1; idx < BERNOULLI_OVER_FACT.length; idx++) {
			double u1 = sigma + 2 * idx - 1;
			double u2 = sigma + 2 * idx;
			double mulRe = (u1 * u2 - t * t) * invN2;
			double mulIm = t * (u1 + u2) * invN2;
			double nextPRe = pRe * mulRe - pIm * mulIm;
			double nextPIm = pRe * mulIm + pIm * mulRe;
			pRe = nextPRe;
			pIm = nextPIm;

			double c = BERNOULLI_OVER_FACT[idx];
			double termRe = c * pRe;
			double termIm = c * pIm;
			sumRe += termRe;
			sumIm += termIm;

			if (termRe * termRe + termIm * termIm < 1e-34 * (sumRe * sumRe + sumIm * sumIm)) {
				break;
			}
		}

		return new double[] {sumRe, sumIm};
	}

	private static double riemannSiegelZ(double absT, double th) {
		double x = sqrt(absT / TWO_PI);
		long m = (long) x;
		double p = x - m;

		double sum = 0.0;
		for (long n = 1; n <= m; n++) {
			double lnN = (n < LOG_CACHE_SIZE) ? LOG_TABLE[(int) n] : log(n);
			sum += cos(th - absT * lnN) / sqrt(n);
		}
		sum *= 2.0;

		double z = 2.0 * p - 1.0;
		double pi2t = TWO_PI / absT;
		double sqrtPi2t = sqrt(pi2t);

		// Horner evaluation of remainder R in sqrt(2*pi / t)
		double rem = termC(4, z);
		rem = rem * sqrtPi2t + termC(3, z);
		rem = rem * sqrtPi2t + termC(2, z);
		rem = rem * sqrtPi2t + termC(1, z);
		rem = rem * sqrtPi2t + termC(0, z);

		double corr = pow(pi2t, 0.25) * rem;
		return (m % 2 == 0) ? (sum - corr) : (sum + corr);
	}

	private static double termC(int n, double z) {
		double u = z * z;
		return switch (n) {
			case 0 -> horner(C0_EVEN, u);
			case 1 -> z * horner(C1_ODD, u);
			case 2 -> horner(C2_EVEN, u);
			case 3 -> z * horner(C3_ODD, u);
			default -> horner(C4_EVEN, u);
		};
	}

	private static double horner(double[] coeffsAsc, double u) {
		double acc = 0.0;
		for (int i = coeffsAsc.length - 1; i >= 0; i--) {
			acc = acc * u + coeffsAsc[i];
		}
		return acc;
	}
}
