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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Random;

import org.geogebra.common.kernel.arithmetic.BoundsRectangle;
import org.jspecify.annotations.NonNull;

/** Deterministic conversion inputs and pre-cache bit signatures for regression tests. */
final class BernsteinConversionTestData {
	private static final double[] SAMPLES = {0, -0.0, 0.37, 1, -0.25, 1.25};

	private BernsteinConversionTestData() {}

	static double @NonNull [] @NonNull [] coefficients(int degreeX, int degreeY, int variant) {
		Random random = new Random(8066L + degreeX * 101L + degreeY * 13L);
		double[][] result = new double[degreeX + 1][degreeY + 1];
		for (int x = 0; x <= degreeX; x++) {
			for (int y = 0; y <= degreeY; y++) {
				int index = x * (degreeY + 1) + y;
				double value = Math.scalb(random.nextInt(17) - 8, -((x + 3 * y) % 6));
				if (variant == 1 && index % 11 != 0) {
					value = index % 2 == 0 ? 0.0 : -0.0;
				} else if (variant == 3) {
					value = Math.scalb(value, index % 2 == 0 ? 1000 : -1000);
				}
				result[x][y] = value;
			}
		}
		if (variant == 2) {
			result[0][0] = -0.0;
			result[0][degreeY] = Double.NaN;
			result[degreeX][0] = Double.POSITIVE_INFINITY;
			result[degreeX][degreeY] = Double.NEGATIVE_INFINITY;
		}
		return result;
	}

	static double @NonNull [] coefficients1D(int degree, int variant) {
		double[][] matrix = coefficients(degree, 0, variant);
		double[] result = new double[degree + 1];
		for (int i = 0; i <= degree; i++) {
			result[i] = matrix[i][0];
		}
		return result;
	}

	static @NonNull BoundsRectangle bounds(int variant) {
		return switch (variant) {
			case 1 -> new BoundsRectangle(-2, 2, -1.5, 1.25);
			case 2 -> new BoundsRectangle(3.5, 4.25, -3.75, -3);
			case 3 -> new BoundsRectangle(-0.0, 0, 1, 1);
			default -> new BoundsRectangle(0, 1, 0, 1);
		};
	}

	static @NonNull String fingerprint(@NonNull BernsteinPolynomial1D polynomial) {
		MessageDigest digest = digest();
		append(digest, polynomial);
		return HexFormat.of().formatHex(digest.digest());
	}

	static @NonNull String fingerprint(@NonNull BernsteinPolynomial2D polynomial) {
		MessageDigest digest = digest();
		for (BernsteinPolynomial1D row : polynomial.coefficientRows()) {
			append(digest, row);
		}
		append(digest, polynomial.getSign().ordinal());
		for (double x : SAMPLES) {
			for (double y : SAMPLES) {
				append(digest, Double.doubleToLongBits(polynomial.evaluate(x, y)));
			}
		}
		return HexFormat.of().formatHex(digest.digest());
	}

	private static void append(
			@NonNull MessageDigest digest, @NonNull BernsteinPolynomial1D polynomial) {
		append(digest, polynomial.bernsteinCoeffs.length);
		for (double value : polynomial.bernsteinCoeffs) {
			append(digest, Double.doubleToLongBits(value));
		}
		append(digest, polynomial.getSign().ordinal());
		for (double value : SAMPLES) {
			append(digest, Double.doubleToLongBits(polynomial.evaluate(value)));
		}
	}

	private static void append(@NonNull MessageDigest digest, long bits) {
		for (int shift = 56; shift >= 0; shift -= 8) {
			digest.update((byte) (bits >>> shift));
		}
	}

	private static @NonNull MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}
}
