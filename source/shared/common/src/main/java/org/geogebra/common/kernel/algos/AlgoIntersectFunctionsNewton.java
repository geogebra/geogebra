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

package org.geogebra.common.kernel.algos;

import java.util.TreeSet;

import org.geogebra.common.euclidian.EuclidianConstants;
import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.Function;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoFunction;
import org.geogebra.common.kernel.geos.GeoFunctionable;
import org.geogebra.common.kernel.geos.GeoPoint;

/**
 * Finds intersection points of two polynomials (using the roots of their
 * difference)
 *
 * @author Markus Hohenwarter
 */
public class AlgoIntersectFunctionsNewton extends AlgoRootNewton {

	private final GeoFunctionable f; // input
	private final GeoFunctionable g; // input
	private final GeoPoint startPoint;
	private final GeoPoint rootPoint; // output

	private final Function diffFunction;

	/**
	 * @param cons
	 *            construction
	 * @param f
	 *            first function
	 * @param g
	 *            second function
	 * @param startPoint
	 *            initial point for Newton method
	 */
	public AlgoIntersectFunctionsNewton(
			Construction cons, GeoFunctionable f, GeoFunctionable g, GeoPoint startPoint) {
		super(cons);
		this.f = f;
		this.g = g;
		this.startPoint = startPoint;

		diffFunction = new Function(kernel);

		// output
		rootPoint = new GeoPoint(cons);
		setInputOutput(); // for AlgoElement
		compute();
	}

	/**
	 * @param cons
	 *            construction
	 * @param label
	 *            output label
	 * @param f
	 *            first function
	 * @param g
	 *            second function
	 * @param startPoint
	 *            initial point for Newton method
	 */
	public AlgoIntersectFunctionsNewton(
			Construction cons, String label, GeoFunctionable f, GeoFunctionable g, GeoPoint startPoint) {
		this(cons, f, g, startPoint);
		rootPoint.setLabel(label);
	}

	@Override
	public Commands getClassName() {
		return Commands.Intersect;
	}

	@Override
	public int getRelatedModeID() {
		return EuclidianConstants.MODE_INTERSECT;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		input = new GeoElement[3];
		input[0] = f.toGeoElement();
		input[1] = g.toGeoElement();
		input[2] = startPoint;

		setOnlyOutput(rootPoint);
		setDependencies();
	}

	@Override
	public final void compute() {
		if (isBooleanFunction(g)) {
			if (isBooleanFunction(f)) {
				rootPoint.setUndefined();
			} else {
				computeRootBoolean((GeoFunction) g, f);
			}
			return;
		} else if (isBooleanFunction(f)) {
			computeRootBoolean((GeoFunction) f, g);
			return;
		}

		if (!(f.isDefined() && g.isDefined() && startPoint.isDefined())) {
			rootPoint.setUndefined();
		} else {
			// get difference f - g
			Function.difference(f.getFunction(), g.getFunction(), diffFunction);
			double x = calcRoot(diffFunction, startPoint.inhomX);

			// check if x and g(x) are defined
			if (Double.isNaN(x) || Double.isNaN(g.value(x))) {
				rootPoint.setUndefined();
				return;
			}
			double y = f.value(x);
			rootPoint.setCoords(x, y, 1.0);

			// if we got here we have a new valid rootPoint
			// in order to make dynamic moving of the intersecting objects
			// a little bit more stable, we try to be clever here:
			// let's take the new rootPoints position as the next starting point
			// for Newton's method.
			// Note: we should only do this if the starting point is not
			// labeled,
			// i.e. not visible on screen (and was probably created by clicking
			// on an intersection)
			if (!startPoint.isLabelSet() && startPoint.isIndependent() && rootPoint.isDefined()) {
				startPoint.setCoords(rootPoint);
			}
		}
	}

	private static boolean isBooleanFunction(GeoFunctionable f2) {
		return f2 instanceof GeoFunction && ((GeoFunction) f2).isBooleanFunction();
	}

	private void computeRootBoolean(GeoFunction bool, GeoFunctionable real) {
		if (bool.getFunction().getIneqs() == null) {
			bool.getFunction().initIneqs(bool.getFunctionExpression());
		} else if (!bool.isLabelSet()) {
			bool.getFunction().updateIneqs();
		}
		TreeSet<Double> zeros = new TreeSet<>();
		bool.getFunction().getIneqs().getZeros(zeros);
		this.rootPoint.setUndefined();
		if (zeros.isEmpty()) {
			return;
		}
		double lower = Double.NaN;
		double higher = Double.NaN;
		for (Double d : zeros) {
			if (d < startPoint.getInhomX()) {
				lower = d;
			}
			if (d >= startPoint.getInhomX()) {
				higher = d;
				break;
			}
		}

		double x =
				Double.isNaN(higher) || (startPoint.getInhomX() - lower < higher - startPoint.getInhomX())
						? lower
						: higher;
		rootPoint.setCoords(x, real.value(x), 1);
	}

	/**
	 * @return intersection point
	 */
	public GeoPoint getIntersectionPoint() {
		return rootPoint;
	}

	@Override
	public final String toString(StringTemplate tpl) {
		// Michael Borcherds 2008-03-31
		// simplified to allow better translation
		return getLoc()
				.getPlainDefault(
						"IntersectionPointOfABWithInitialValueC",
						"Intersection of %0 and %1 with initial value %2",
						input[0].getLabel(tpl),
						input[1].getLabel(tpl),
						startPoint.getLabel(tpl));
	}
}
