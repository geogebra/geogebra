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

package org.geogebra.common.kernel.advanced;

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.Kernel;
import org.geogebra.common.kernel.algos.AlgoElement;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoConic;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoPoint;
import org.geogebra.common.kernel.geos.GeoVector;
import org.geogebra.common.util.MyMath;

/**
 * Osculating Circle of a function f in point A: center = A + (radius)^2 * v
 * radius = 1/abs(k(x)), k(x)=curvature of f v = curvature vector of f in point
 * A
 *
 * @author Victor Franco Espino
 * @version 11-02-2007
 */
public class AlgoOsculatingCircle extends AlgoElement {

	private final GeoPoint A; // input
	private final GeoPoint R;
	private final GeoFunction f; // input
	private final GeoVector v; // curvature vector of f in point A
	private final GeoConic circle; // output

	// private AlgoCurvature algo;
	private final AlgoCurvatureVector cv;

	/**
	 * @param cons
	 *            construction
	 * @param A
	 *            point
	 * @param f
	 *            function
	 */
	public AlgoOsculatingCircle(Construction cons, GeoPoint A, GeoFunction f) {
		super(cons);
		this.A = A;
		this.f = f;

		R = new GeoPoint(cons); // R is the center of the circle
		circle = new GeoConic(cons);

		// Catch curvature and curvature vector
		cv = new AlgoCurvatureVector(cons, A, f);
		v = cv.getVector();

		cons.removeFromConstructionList(cv);
		cons.removeFromAlgorithmList(cv);
		setInputOutput();
		compute();
	}

	@Override
	public Commands getClassName() {
		return Commands.OsculatingCircle;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		input = new GeoElement[2];
		input[0] = A;
		input[1] = f;

		setOnlyOutput(circle);
		setDependencies(); // done by AlgoElement
	}

	/** @return the resultant circle */
	public GeoConic getCircle() {
		return circle;
	}

	@Override
	public final void compute() {
		// bugfix Michael Borcherds
		// undefined unless A is a point on f
		if (!f.isOnPath(A, Kernel.MIN_PRECISION)) {
			circle.setUndefined();
			return;
		}

		double radius = 1 / MyMath.length(v.x, v.y);
		double r2 = radius * radius;
		double x = r2 * v.x;
		double y = r2 * v.y;

		R.setCoords(A.inhomX + x, A.inhomY + y, 1.0);
		circle.setCircle(R, A);
	}

	@Override
	public void remove() {
		if (removed) {
			return;
		}
		super.remove();
		f.removeAlgorithm(cv);
		A.removeAlgorithm(cv);

		// make sure all AlgoCASDerivatives get removed
		cv.remove();
	}
}
