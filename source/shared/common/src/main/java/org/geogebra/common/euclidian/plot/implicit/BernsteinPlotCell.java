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

package org.geogebra.common.euclidian.plot.implicit;

import org.geogebra.common.kernel.arithmetic.Splittable;
import org.geogebra.common.kernel.arithmetic.bernstein.BernsteinPolynomial2D;
import org.geogebra.common.kernel.implicit.MarchingConfig;
import org.jspecify.annotations.NonNull;

/**
 * Represents a cell in the Bernstein-plot implicit-curve algorithm.
 *
 * <p>A cell combines a bounding box with the corresponding Bernstein
 * polynomial restricted to that region. The algorithm recursively
 * subdivides cells until the box size falls below a given threshold.</p>
 *
 * <p>Once the minimum size is reached, the cell is considered to contain
 * a solution of the implicit curve equation.</p>
 */
public class BernsteinPlotCell implements Splittable<BernsteinPlotCell> {
	/** Cell kind. */
	enum BernsteinPlotCellKind {
		CELL0,
		CELL1,
		CELL2
	}

	final BernsteinBoundingBox boundingBox;
	final BernsteinPolynomial2D polynomial;
	private final BernsteinPlotCellKind kind;
	private MarchingConfig marchingConfig;

	/**
	 *
	 * @param box bounding box of the cell
	 * @param polynomial restricted to the cell.
	 */
	public BernsteinPlotCell(BernsteinBoundingBox box, BernsteinPolynomial2D polynomial) {
		boundingBox = box;
		this.polynomial = polynomial;
		kind = classify(polynomial);
	}

	/**
	 *
	 * @return kind: top, left, bottom, right,
	 */
	BernsteinPlotCellKind getKind() {
		return kind;
	}

	private static @NonNull BernsteinPlotCellKind classify(
			@NonNull BernsteinPolynomial2D polynomial) {
		if (polynomial.hasNoSolution()) {
			return BernsteinPlotCellKind.CELL2;
		}

		if (polynomial.onlyOnePartialDerivativeHasSolution()) {
			return BernsteinPlotCellKind.CELL1;
		}

		return BernsteinPlotCellKind.CELL0;
	}

	@Override
	public BernsteinPlotCell[] split() {
		BernsteinPolynomial2D[][] polynomials = polynomial.split();
		BernsteinBoundingBox[] boxes = boundingBox.split();
		BernsteinPlotCell[] cells = new BernsteinPlotCell[4];
		BernsteinPolynomial2D[] poly0 = polynomials[0];
		if (poly0 != null) {
			cells[0] = createCell(boxes[0], poly0[0]);
			cells[2] = createCell(boxes[2], poly0[1]);
		} else {
			cells[0] = null;
			cells[2] = null;
		}
		BernsteinPolynomial2D[] poly1 = polynomials[1];
		if (poly1 != null) {
			cells[1] = createCell(boxes[1], poly1[0]);
			cells[3] = createCell(boxes[3], poly1[1]);
		} else {
			cells[1] = null;
			cells[3] = null;
		}
		return cells;
	}

	private BernsteinPlotCell createCell(BernsteinBoundingBox box, BernsteinPolynomial2D polynomial) {
		if (polynomial == null) {
			return null;
		}

		if (polynomial.hasNoSolution()) {
			return null;
		}
		return new BernsteinPlotCell(box, polynomial);
	}

	@Override
	public String toString() {
		return "CurvePlotContext{"
				+ "boundingBox=" + boundingBox
				+ ", polynomial=" + polynomial
				+ ", contextCass=" + kind
				+ '}';
	}

	/**
	 * @return whether a solution might exist in this cell
	 */
	public boolean mightHaveSolution() {
		return kind != BernsteinPlotCellKind.CELL2;
	}

	public MarchingConfig getMarchingConfig() {
		return marchingConfig;
	}

	public void setMarchingConfig(MarchingConfig marchingConfig) {
		this.marchingConfig = marchingConfig;
	}

	/**
	 * Release the associated objects for reuse.
	 */
	public void release() {
		boundingBox.release();
	}
}
