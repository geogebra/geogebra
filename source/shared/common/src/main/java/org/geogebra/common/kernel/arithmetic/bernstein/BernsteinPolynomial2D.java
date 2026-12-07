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

import java.util.Arrays;

import org.geogebra.common.kernel.arithmetic.BoundsRectangle;
import org.geogebra.common.kernel.arithmetic.Splittable;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Bivariate polynomial in Bernstein form on {@code [0,1] x [0,1]} with
 * operations used by plotting/marching and clipping.
 * <p>
 * Input coefficients are rows of {@link BernsteinPolynomial1D} in {@code y}. Retained
 * subdivision children own a flat array of weighted coefficients; rows are materialized
 * only for operations other than subdivision, cell classification and corner evaluation.
 * Supports evaluation,
 * subdivision (into quadrants), partial derivatives, and substitution.
 * </p>
 *
 * <h2>Mutability and performance</h2>
 * This implementation is <strong>mutable</strong> and reuses internal caches
 * to minimize allocations in hot paths.
 *
 * @apiNote Not thread-safe. Evaluation and subdivision reuse process-wide
 *          caches/work buffers; assume single-threaded use while calling those
 *          operations.
 * @implNote Degree in {@code x} is {@code degreeX}; degree in {@code y} is the
 *           degree of each coefficient row. Subdivision
 *           preserves degrees in both variables.
 */
public class BernsteinPolynomial2D extends BernsteinPolynomial<BernsteinPolynomial2D>
		implements Splittable<BernsteinPolynomial2D[]> {
	private final double minX;
	private final double maxX;
	final int degreeX;
	private BernsteinPolynomial1D @Nullable [] bernsteinCoeffs;
	private double @Nullable [] flatCoeffs;
	// An owned snapshot of row references, shared with descendants only for immutable row metadata.
	// Coefficient values in these templates are never read by flat children.
	private BernsteinPolynomial1D @Nullable [] rowTemplates;
	private int flatHeight;
	BernsteinPolynomial1D[] dividedCoeffs;

	/**
	 * Creates a 2D Bernstein polynomial from its 1D-in-{@code y} coefficient array
	 * along {@code x}.
	 *
	 * @param bernsteinCoeffs array of {@code y}-polynomials for each Bernstein index in {@code x}
	 * @param minX            original (pre-normalized) domain minimum in {@code x}
	 * @param maxX            original (pre-normalized) domain maximum in {@code x}
	 * @param degreeX         degree in {@code x} (typically {@code bernsteinCoeffs.length - 1})
	 *
	 * @apiNote The instance is mutable to support in-place operations during marching.
	 */
	public BernsteinPolynomial2D(
			BernsteinPolynomial1D[] bernsteinCoeffs, double minX, double maxX, int degreeX) {
		this(bernsteinCoeffs, minX, maxX, degreeX, BinomialCoefficientsSign.from2Var(bernsteinCoeffs));
	}

	private BernsteinPolynomial2D(
			BernsteinPolynomial1D[] bernsteinCoeffs,
			double minX,
			double maxX,
			int degreeX,
			BinomialCoefficientsSign sign) {
		this.minX = minX;
		this.maxX = maxX;
		this.degreeX = degreeX;
		this.bernsteinCoeffs = bernsteinCoeffs;
		this.dividedCoeffs = null;
		setSign(sign);
	}

	private BernsteinPolynomial2D(
			@NonNull double[] coefficients,
			int height,
			@NonNull BernsteinPolynomial1D[] templates,
			double minX,
			double maxX,
			int degreeX) {
		this.minX = minX;
		this.maxX = maxX;
		this.degreeX = degreeX;
		flatCoeffs = coefficients;
		flatHeight = height;
		rowTemplates = templates;
		setSign(BinomialCoefficientsSign.Mixed);
	}

	/** @return coefficient rows, materializing owned arrays only on the cold path */
	@NonNull BernsteinPolynomial1D[] coefficientRows() {
		if (bernsteinCoeffs == null) {
			BernsteinPolynomial1D[] rows = new BernsteinPolynomial1D[degreeX + 1];
			for (int i = 0; i <= degreeX; i++) {
				double[] coefficients = new double[flatHeight];
				System.arraycopy(flatCoeffs, i * flatHeight, coefficients, 0, flatHeight);
				rows[i] = rowTemplates[i].newInstance(coefficients);
			}
			bernsteinCoeffs = rows;
			flatCoeffs = null;
			rowTemplates = null;
		}
		return bernsteinCoeffs;
	}

	private int coefficientHeight() {
		return flatCoeffs == null ? bernsteinCoeffs[0].degree + 1 : flatHeight;
	}

	private @NonNull BernsteinPolynomial1D[] templates() {
		if (rowTemplates == null) {
			// The input row array is mutable; replacing its entries must not change child metadata.
			rowTemplates = new BernsteinPolynomial1D[bernsteinCoeffs.length];
			System.arraycopy(bernsteinCoeffs, 0, rowTemplates, 0, bernsteinCoeffs.length);
		}
		return rowTemplates;
	}

	private void normalize(
			@NonNull double[] target,
			int height,
			@NonNull double[] binomialsX,
			@NonNull double[] binomialsY) {
		for (int i = 0; i <= degreeX; i++) {
			double binomialX = binomialsX[i];
			int offset = i * height;
			double[] coefficients = flatCoeffs == null ? bernsteinCoeffs[i].bernsteinCoeffs : flatCoeffs;
			int sourceOffset = flatCoeffs == null ? 0 : offset;
			for (int j = 0; j < height; j++) {
				target[offset + j] = coefficients[sourceOffset + j] / binomialX / binomialsY[j];
			}
		}
	}

	/**
	 * Copy constructor.
	 * @param poly source polynomial to copy
	 */
	public BernsteinPolynomial2D(BernsteinPolynomial2D poly) {
		this(poly.coefficientRows(), poly.minX, poly.maxX, poly.degreeX);
	}

	/**
	 * Creates a 2D Bernstein polynomial over the supplied bounds rectangle.
	 *
	 * @param bernsteinCoeffs array of {@code y}-polynomials for each Bernstein index in {@code x}
	 * @param limits bounds used for normalized evaluation
	 * @param degreeX degree in {@code x}
	 */
	public BernsteinPolynomial2D(
			BernsteinPolynomial1D[] bernsteinCoeffs, BoundsRectangle limits, int degreeX) {
		this(bernsteinCoeffs, limits.getXmin(), limits.getXmax(), degreeX);
	}

	/**
	 * Factory that returns a 2D Bernstein polynomial only if it is a plausible
	 * candidate for having roots (useful for implicit-curve plotting).
	 *
	 * @param bernsteinCoeffs array of {@code y}-polynomials for each Bernstein index in {@code x}
	 * @param minX            domain minimum in {@code x}
	 * @param maxX            domain maximum in {@code x}
	 * @param maxDegreeX      degree in {@code x}
	 * @return a new {@link BernsteinPolynomial2D} when sign analysis indicates a
	 *         potential solution; {@code null} otherwise
	 *
	 * @apiNote This is a fast prefilter (sign/monotonic test). It may conservatively
	 *          return {@code null} even when extreme edge cases exist.
	 */
	public static BernsteinPolynomial2D create(
			BernsteinPolynomial1D[] bernsteinCoeffs, double minX, double maxX, int maxDegreeX) {
		BinomialCoefficientsSign sign = BinomialCoefficientsSign.from2Var(bernsteinCoeffs);
		return sign.monotonic()
				? null
				: new BernsteinPolynomial2D(bernsteinCoeffs, minX, maxX, maxDegreeX, sign);
	}

	/**
	 * Divided coefficients are needed only for evaluation and splitting.
	 * If there is no solution, none of those is called by the algo.
	 */
	private void createLazyDivideCoeffs() {
		if (dividedCoeffs != null) {
			return;
		}
		BernsteinPolynomial1D[] rows = coefficientRows();
		dividedCoeffs = new BernsteinPolynomial1D[degreeX + 1];
		Arrays.setAll(dividedCoeffs, i -> {
			dividedCoeffs[i] = rows[i].divide(BinomialCache.get(degreeX, i));
			return dividedCoeffs[i];
		});
	}

	/**
	 * Returns the value {@code p(x,y)}.
	 *
	 * @param x parameter in {@code x} (typically {@code [0,1]})
	 * @param y parameter in {@code y} (typically {@code [0,1]})
	 * @return polynomial value at {@code (x,y)}
	 *
	 * @apiNote Endpoints use the appropriate control rows/columns. Inputs outside
	 *          {@code [0,1]} evaluate algebraically but may be less stable.
	 *          Corners read coefficients directly without initializing normalization caches.
	 */
	public double evaluate(double x, double y) {
		if ((x == 0 || x == 1) && (y == 0 || y == 1)) {
			// Endpoint binomial factors are one; marching needs no normalized rows.
			if (flatCoeffs != null) {
				int offset = x == 0 ? 0 : degreeX * flatHeight;
				return flatCoeffs[offset + (y == 0 ? 0 : flatHeight - 1)];
			}
			BernsteinPolynomial1D row = bernsteinCoeffs[x == 0 ? 0 : degreeX];
			return row.bernsteinCoeffs[y == 0 ? 0 : row.degree];
		}
		createLazyDivideCoeffs();

		if (x == 0) {
			return dividedCoeffs[0].evaluate(y);
		}

		if (x == 1) {
			return dividedCoeffs[degreeX].evaluate(y);
		}

		BernsteinCache.initPartialEvals2Var(degreeX + 1);
		double[] partialEval = BernsteinCache.tmpPartialEval2Var;
		double[] lastPartialEval = BernsteinCache.tmpLastPartialEval2Var;
		double scaledOneMinusX = 1 - x;

		for (int i = 0; i < degreeX + 1; i++) {
			lastPartialEval[i] = dividedCoeffs[i].evaluate(y);
		}

		for (int i = 1; i <= degreeX; i++) {
			for (int j = degreeX - i; j >= 0; j--) {
				partialEval[j] = scaledOneMinusX * lastPartialEval[j] + x * lastPartialEval[j + 1];
			}
			double[] temp = lastPartialEval;
			lastPartialEval = partialEval;
			partialEval = temp;
		}
		return lastPartialEval[0];
	}

	/**
	 * Substitutes {@code x = value} to obtain a 1D Bernstein polynomial in {@code y}.
	 *
	 * @param value x-parameter (typically in {@code [0,1]})
	 * @return {@code p(value, y)} as a 1D Bernstein polynomial
	 */
	private BernsteinPolynomial1D substituteX(double value) {
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		BernsteinPolynomial1D result = bernsteinCoeffs[0].multiply(Math.pow(1 - value, degreeX));

		double powX = value;
		double powOneMinusX = Math.pow(1 - value, degreeX - 1);
		double d = value == 1 ? 1 : 1 - value;
		for (int i = 1; i < degreeX + 1; i++) {
			result.linearCombinationInPlace(1, bernsteinCoeffs[i], powX * powOneMinusX);
			powX *= value;
			powOneMinusX /= d;
		}
		return result;
	}

	/**
	 * Substitutes {@code y = value} to obtain a 1D Bernstein polynomial in {@code x}.
	 *
	 * @param value y-parameter (typically in {@code [0,1]})
	 * @return {@code p(x, value)} as a 1D Bernstein polynomial
	 */
	private BernsteinPolynomial1D substituteY(double value) {
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		double[] coeffs = new double[degreeX + 1];

		for (int i = 0; i < degreeX + 1; i++) {
			coeffs[i] = bernsteinCoeffs[i].evaluate(value);
		}

		return new BernsteinPolynomial1D(coeffs, 'x', minX, maxX);
	}

	/**
	 * Subdivides along {@code x} and then along {@code y}, returning four
	 * sub-polynomials that cover the original domain as quadrants. Each
	 * sub-polynomial is re-parameterized to {@code [0,1] x [0,1]}.
	 *
	 * <p>Result layout:</p>
	 * <pre>
	 *   [[ x-left, y-left ],  [ x-left, y-right ],
	 *    [ x-right, y-left ], [ x-right, y-right ]]
	 * </pre>
	 *
	 * @return a {@code 2x2} array of sub-polynomials covering the original domain
	 *
	 * @apiNote Designed for recursive marching/clipping; uses cached buffers to
	 *          reduce allocations.
	 * @implNote Subdivision preserves degrees in both variables. Normalized control points are
	 * split in reusable flat buffers in O(nx^2 ny + nx ny^2) operations. Returned polynomials own
	 * their coefficient arrays; no shared workspace escapes this call.
	 */
	@Override
	public BernsteinPolynomial2D[][] split() {
		int width = degreeX + 1;
		int height = coefficientHeight();
		int size = width * height;
		double[] binomialsX = BinomialCache.getRow(degreeX);
		double[] binomialsY = BinomialCache.getRow(height - 1);
		double[] lowerLeft = BernsteinCache.subdivisionPatch(0, size);
		double[] lowerRight = BernsteinCache.subdivisionPatch(1, size);
		double[] upperLeft = BernsteinCache.subdivisionPatch(2, size);
		double[] upperRight = BernsteinCache.subdivisionPatch(3, size);
		normalize(lowerLeft, height, binomialsX, binomialsY);
		for (int j = 0; j < height; j++) {
			BernsteinSubdivision.split(lowerLeft, j, height, degreeX, lowerLeft, lowerRight);
		}
		for (int i = 0; i < width; i++) {
			BernsteinSubdivision.split(lowerLeft, i * height, 1, height - 1, lowerLeft, upperLeft);
			BernsteinSubdivision.split(lowerRight, i * height, 1, height - 1, lowerRight, upperRight);
		}
		return new BernsteinPolynomial2D[][] {
			{
				fromControlPoints(lowerLeft, height, binomialsX, binomialsY),
				fromControlPoints(upperLeft, height, binomialsX, binomialsY)
			},
			{
				fromControlPoints(lowerRight, height, binomialsX, binomialsY),
				fromControlPoints(upperRight, height, binomialsX, binomialsY)
			}
		};
	}

	private @Nullable BernsteinPolynomial2D fromControlPoints(
			@NonNull double[] controlPoints,
			int height,
			@NonNull double[] binomialsX,
			@NonNull double[] binomialsY) {
		if (hasUniformSign(controlPoints, height, binomialsX, binomialsY)) {
			return null;
		}
		double[] coefficients = new double[(degreeX + 1) * height];
		scale(controlPoints, coefficients, height, binomialsX, binomialsY);
		return new BernsteinPolynomial2D(coefficients, height, templates(), minX, maxX, degreeX);
	}

	private void scale(
			@NonNull double[] controlPoints,
			@NonNull double[] coefficients,
			int height,
			@NonNull double[] binomialsX,
			@NonNull double[] binomialsY) {
		for (int i = 0; i <= degreeX; i++) {
			double binomialX = binomialsX[i];
			for (int j = 0; j < height; j++) {
				int index = i * height + j;
				coefficients[index] = controlPoints[index] * binomialX * binomialsY[j];
			}
		}
	}

	private boolean hasUniformSign(
			@NonNull double[] controlPoints,
			int height,
			@NonNull double[] binomialsX,
			@NonNull double[] binomialsY) {
		// Usually only a prefix is needed to prove that a child must be retained.
		// Inspect scaled values to preserve overflow and NaN behavior at any degree.
		boolean positive = false;
		boolean negative = false;
		for (int i = 0; i <= degreeX; i++) {
			boolean hasSign = false;
			double binomialX = binomialsX[i];
			for (int j = 0; j < height; j++) {
				double coefficient = controlPoints[i * height + j] * binomialX * binomialsY[j];
				if (coefficient >= 0) {
					positive = true;
					hasSign = true;
				} else if (coefficient < 0) {
					negative = true;
					hasSign = true;
				}
				if (positive && negative) {
					return false;
				}
			}
			// An all-NaN row is None, so the 2D factory would retain the patch.
			if (!hasSign) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Splits each coefficient polynomial (in {@code y}) of this instance and
	 * replaces it with its lower-half; returns a new polynomial built from the
	 * upper-halves.
	 *
	 * @return the polynomial corresponding to the complementary half in {@code y}
	 * @apiNote Mutates this instance (keeps one half); the returned value is the other half.
	 */
	public BernsteinPolynomial2D splitCoefficients() {
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		int length = degreeX + 1;
		BernsteinPolynomial1D[] bMinusCoeffs = new BernsteinPolynomial1D[length];
		for (int i = 0; i < length; i++) {
			BernsteinPolynomial1D[] splitCoeffs = bernsteinCoeffs[i].split();
			bernsteinCoeffs[i] = splitCoeffs[0];
			bMinusCoeffs[i] = splitCoeffs[1];
		}

		dividedCoeffs = null;
		setSign(BinomialCoefficientsSign.from2Var(bernsteinCoeffs));

		return create(bMinusCoeffs, minX, maxX, degreeX);
	}

	/**
	 * Heuristically reports whether exactly one partial derivative indicates
	 * a solution (early-out check).
	 *
	 * @return {@code true} iff only {@code dp/dx} or only {@code dp/dy} suggests a root
	 *
	 * @apiNote Heuristic, based on sign/monotonic tests; may be conservative.
	 */
	public boolean onlyOnePartialDerivativeHasSolution() {
		if (flatCoeffs != null) {
			for (int i = 0; i < degreeX; i++) {
				int offset = i * flatHeight;
				if (combinationHasNoSolution(offset, -degreeX + i, i + 1)
						!= derivativeHasNoSolution(offset)) {
					return true;
				}
			}
			return false;
		}
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		for (int i = 0; i < degreeX; i++) {
			BernsteinPolynomial1D dx =
					bernsteinCoeffs[i].linearCombination(-degreeX + i, bernsteinCoeffs[i + 1], i + 1);

			if (dx.hasNoSolution() != bernsteinCoeffs[i].hasDerivativeNoSolution()) {
				return true;
			}
		}
		return false;
	}

	private boolean combinationHasNoSolution(int offset, double weight, double nextWeight) {
		boolean positive = false;
		boolean negative = false;
		for (int j = 0; j < flatHeight; j++) {
			double value =
					flatCoeffs[offset + j] * weight + flatCoeffs[offset + flatHeight + j] * nextWeight;
			if (value >= 0) {
				positive = true;
			} else if (value < 0) {
				negative = true;
			}
			if (positive && negative) {
				return false;
			}
		}
		return positive || negative;
	}

	private boolean derivativeHasNoSolution(int offset) {
		boolean positive = false;
		boolean negative = false;
		double value = flatCoeffs[offset];
		for (int j = 1; j < flatHeight; j++) {
			// Preserve BernsteinPolynomial1D's recurrence, including the previous computed value.
			value = j * flatCoeffs[offset + j] - (flatHeight - j) * value;
			if (value > 0) {
				positive = true;
			} else if (value < 0) {
				negative = true;
			}
			if (positive && negative) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Returns the partial derivative {@code dp/dx} in Bernstein form.
	 *
	 * @return a new polynomial of degree {@code degreeX - 1} in {@code x}
	 */
	public BernsteinPolynomial2D derivativeX() {
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		BernsteinPolynomial1D[] derivedCoeffs = new BernsteinPolynomial1D[degreeX];
		for (int i = 0; i < degreeX; i++) {
			derivedCoeffs[i] =
					bernsteinCoeffs[i].linearCombination(-degreeX + i, bernsteinCoeffs[i + 1], i + 1);
		}
		return new BernsteinPolynomial2D(derivedCoeffs, minX, maxX, degreeX - 1);
	}

	/**
	 * Returns the partial derivative {@code dp/dy} in Bernstein form.
	 *
	 * @return a new polynomial with {@code y}-degree reduced by one
	 */
	public BernsteinPolynomial2D derivativeY() {
		BernsteinPolynomial1D[] bernsteinCoeffs = coefficientRows();
		BernsteinPolynomial1D[] derivedCoeffs = new BernsteinPolynomial1D[degreeX + 1];
		for (int i = 0; i <= degreeX; i++) {
			BernsteinPolynomial1D b2 = bernsteinCoeffs[i];
			derivedCoeffs[i] = b2.derivative();
		}
		return new BernsteinPolynomial2D(derivedCoeffs, minX, maxX, degreeX);
	}

	@Override
	public String toString() {
		return BernsteinToString.toString2Var(this);
	}

	@Override
	public boolean isConstant() {
		return flatCoeffs == null ? bernsteinCoeffs.length == 1 : degreeX == 0;
	}

	/**
	 * Substitutes one variable with a fixed value and returns the resulting 1D polynomial.
	 *
	 * @param variable either {@code "x"} or {@code "y"}
	 * @param value    parameter value to substitute (typically in {@code [0,1]})
	 * @return {@code p(value, y)} when {@code "x"}, or {@code p(x, value)} when {@code "y"}
	 *
	 * @apiNote For other names, {@code "y"} is assumed.
	 */
	public BernsteinPolynomial1D substitute(String variable, double value) {
		if ("x".equals(variable)) {
			return substituteX(value);
		}
		return substituteY(value);
	}
}
