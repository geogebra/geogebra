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

import java.util.Arrays;

import org.geogebra.common.kernel.arithmetic.BoundsRectangle;
import org.geogebra.common.util.MyMath;
import org.geogebra.test.annotation.Issue;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Pre-cache conversion signatures cover all coefficient bits, signs and sampled evaluations.
 * Signatures were captured from the unchanged builders; NaN payloads are canonicalized.
 */
@Issue("APPS-8066")
class BernsteinConversionCacheTest {
	@ParameterizedTest
	@ValueSource(ints = {0, 1, 2, 9, 16, 37, 38, 64, 99, 100, 101})
	void cachedValuesAndRowsMatchDirectBinomials(int degree) {
		for (int k = 0; k <= degree; k++) {
			assertBits(MyMath.binomial(degree, k), BinomialCache.get(degree, k));
		}
		double[] row = BinomialCache.getRow(degree);
		for (int k = 0; k <= degree; k++) {
			assertBits(MyMath.binomial(degree, k), row[k]);
			assertBits(row[k], BinomialCache.get(degree, k));
		}
		assertBits(0, BinomialCache.get(degree, degree + 1));
	}

	@ParameterizedTest
	@CsvSource({
		"0,0,0,c644672de7e1b9bccaee2600fed6e5fa1104b374b2f7cee5cb9b28c7a050fd2d",
		"1,0,1,49220f3b77434701627c07d9dc246d91e7cbca3be2fd3549d48c7d1b0f9170d1",
		"6,0,2,05487d39590680b475eca540ccd065104b8f154476b514cdbdbd35910778779f",
		"9,1,1,d1e4cda8b0c0c7b29b7b2824d2bb07c63ce25d84a12abce249088e134bc7b1ea",
		"16,0,1,f65a465851cf971ef4c7bfd0950f3ba6b1a0377e64ec8ded3fafdff79d6f6870",
		"37,0,1,47c80d3fa44a3865876e67c75c2005885303b15fd2b49e5758ad207f5bce6d42",
		"38,0,2,40654bfb00793c5f670d943797ab0fffbe20d9e26e92eeb3f37d3db2a50502e4",
		"64,0,1,a4cb00182d27b63ab4913e3b04118f08351f53f434748b43cdc93f0b87d5b6e8",
		"99,1,2,a3e7ff023f6968abf3ad4d31a659f431a1fd179addcebd9e7126140efee64941",
		"100,0,1,098cb0024b826ac2bfc2566d5c4058d86385e6029473cd88c15e52249b0ba1ca",
		"6,2,1,89f241c86634b88729475bacc109cc7655454b7f33b7f570bcc2ff18b36c1ce1",
		"6,3,2,5680f4fb3129acd63f0c9a0f8417f8c872ec1340057173c40fc14045c5ccb260",
		"6,0,3,1d07c3bcb199fff46c50c91f43f58686692831f525b8595e6f7a6cd8b9501d5f"
	})
	void oneVariableMatchesPreCacheSignature(
			int degree, int variant, int domain, @NonNull String expected) {
		double[] coefficients = BernsteinConversionTestData.coefficients1D(degree, variant);
		double[] original = Arrays.copyOf(coefficients, coefficients.length);
		BoundsRectangle bounds = BernsteinConversionTestData.bounds(domain);
		BernsteinBuilder1Var builder = new BernsteinBuilder1Var();
		for (int pass = 0; pass < 2; pass++) {
			BernsteinPolynomial1D polynomial =
					builder.build(coefficients, degree, 'x', bounds.getXmin(), bounds.getXmax());
			assertEquals(expected, BernsteinConversionTestData.fingerprint(polynomial));
			assertArrayEquals(original, coefficients);
			// Interleave conversion and subdivision users of the same binomial cache.
			BinomialCache.getRow(64);
			builder.build(new double[] {-0.0, 1, -1}, 2, 'y', -3, 5).split();
		}
	}

	@ParameterizedTest
	@CsvSource({
		"0,0,0,0,5c95e60b5902d6d57ef8e42712a4af05fb27e9efe949a7f0c84e67a7d2531e27",
		"2,7,0,1,e86b029f65e80ce4f136a0b0757cd9cb8eaa7aeb42b10d3534117ad432c6bb4e",
		"7,2,1,2,0d0d0936e0ff817a5bcd3c74fc8b6cddd215461a4b9727fd340a568299825be6",
		"6,6,0,0,c642635900765d36f5fb03740b5d1e23adfcb6eedd4e548655f45cf4165eb4e2",
		"9,9,0,2,96c3b5c0e913ab877c65a27c9fe0626b469fb8a819ebe15fc8d1114e8d55b36d",
		"16,16,0,1,8604d5aef2643f4924db4cbdbea58a67e5973ca0d117e21a57391b146ad5b45a",
		"3,64,0,2,a7857b98b6bdcbd4ac1d9b3962b52ae6e8e127b351769890f9bebe5d7df4d3ca",
		"64,3,1,1,38f022258fc3dd01d889f55bc4cbc8bc414ed1b26c3fc2858b458349a9780cc6",
		"64,64,0,1,6ca24d644a0d5a43afdecc1f1b9ecac4022c1d850a39644639f72b2803e3ff81",
		"100,1,0,2,3bf6b0e77cefd4405358f07ab5fe3e7b02d41caf2aeeb6baa2d73095b95fd794",
		"1,100,1,0,598646fefb2ae0060ec3ca4e2a5aed06b7797171ab3063781a838ee41cfc2bad",
		"6,6,2,1,ac6429e570520cc7022c60706e9ded1ac52686b13a1927ef08e1381600a05707",
		"3,5,0,3,0dc5bbab1788279f7423e19caf5fa68c6455eb2b728bd67698c4d5738e6936ce",
		"6,6,3,2,8a5c002dbfa909258aaabf816e59083f2fe10c99e07aee6aa2aef5d9fe145c68"
	})
	void twoVariablesMatchPreCacheSignature(
			int degreeX, int degreeY, int variant, int domain, @NonNull String expected) {
		double[][] coefficients = BernsteinConversionTestData.coefficients(degreeX, degreeY, variant);
		double[][] original = Arrays.stream(coefficients)
				.map(row -> Arrays.copyOf(row, row.length))
				.toArray(double[][]::new);
		BoundsRectangle bounds = BernsteinConversionTestData.bounds(domain);
		BernsteinBuilder2Var builder = new BernsteinBuilder2Var(new BernsteinBuilder1Var());
		for (int pass = 0; pass < 2; pass++) {
			BernsteinPolynomial2D polynomial = builder.build(coefficients, degreeX, degreeY, bounds);
			assertEquals(expected, BernsteinConversionTestData.fingerprint(polynomial));
			for (int i = 0; i < coefficients.length; i++) {
				assertArrayEquals(original[i], coefficients[i]);
			}
			BinomialCache.getRow(64);
			builder.build(new double[][] {{-1, 1}, {1, -1}}, 1, 1, bounds).split();
		}
	}

	private static void assertBits(double expected, double actual) {
		assertEquals(Double.doubleToLongBits(expected), Double.doubleToLongBits(actual));
	}
}
