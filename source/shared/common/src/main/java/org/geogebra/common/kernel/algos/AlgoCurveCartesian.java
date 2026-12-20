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

import org.geogebra.common.kernel.Construction;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.ExpressionValue;
import org.geogebra.common.kernel.arithmetic.Function;
import org.geogebra.common.kernel.arithmetic.FunctionVariable;
import org.geogebra.common.kernel.arithmetic.VectorArithmetic;
import org.geogebra.common.kernel.commands.Commands;
import org.geogebra.common.kernel.geos.GeoCurveCartesian;
import org.geogebra.common.kernel.geos.GeoElement;
import org.geogebra.common.kernel.geos.GeoNumberValue;
import org.geogebra.common.kernel.geos.GeoNumeric;
import org.geogebra.common.kernel.kernelND.GeoCurveCartesianND;
import org.geogebra.common.util.debug.Log;

/**
 * Cartesian curve: Curve[ x-expression in var, y-expression in var, var, from,
 * to]
 *
 * @author Markus Hohenwarter
 */
public class AlgoCurveCartesian extends AlgoElement {

	private final GeoNumberValue[] coords; // input
	private final GeoNumberValue from; // input
	private final GeoNumberValue to; // input
	private final GeoNumeric localVar; // input
	private final GeoCurveCartesianND curve; // output
	private final boolean[] containsFunctions;
	private final ExpressionNode[] exp;
	private final boolean vectorFunctions;

	/**
	 * Creates new AlgoJoinPoints
	 *
	 * @param cons
	 *            construction
	 * @param point
	 *            point expression (null when defined per coord)
	 * @param coords
	 *            coordinate expressions
	 * @param localVar
	 *            variable
	 * @param from
	 *            min parameter
	 * @param to
	 *            max parameter
	 */
	public AlgoCurveCartesian(
			Construction cons,
			ExpressionNode point,
			GeoNumberValue[] coords,
			GeoNumeric localVar,
			GeoNumberValue from,
			GeoNumberValue to) {
		super(cons);

		this.coords = coords;
		this.from = from;
		this.to = to;
		this.localVar = localVar;

		// we need to create Function objects for the coord NumberValues,
		// so let's get the expressions of xcoord and ycoord and replace
		// the localVar by a functionVar
		FunctionVariable funVar = new FunctionVariable(kernel, localVar.getLabelSimple());

		exp = new ExpressionNode[coords.length];
		Function[] fun = new Function[coords.length];
		containsFunctions = new boolean[coords.length];
		vectorFunctions = point != null && AlgoDependentFunction.containsVectorFunctions(point);
		for (int i = 0; i < coords.length; i++) {
			exp[i] = kernel.convertNumberValueToExpressionNode(coords[i].toGeoElement());
			exp[i] = exp[i].replace(localVar, funVar).wrap();
			fun[i] = new Function(exp[i], funVar);
			containsFunctions[i] = vectorFunctions || AlgoDependentFunction.containsFunctions(exp[i]);
		}

		// create the curve
		curve = createCurve(cons, fun, point);

		setInputOutput(); // for AlgoElement

		// compute value of dependent number
		compute();
	}

	/**
	 * creates a curve
	 *
	 * @param cons1
	 *            construction
	 * @param fun
	 *            functions
	 * @param point
	 *            point expression
	 * @return a curve
	 */
	protected GeoCurveCartesianND createCurve(
			Construction cons1, Function[] fun, ExpressionNode point) {
		return new GeoCurveCartesian(cons1, fun[0], fun[1], point);
	}

	@Override
	public Commands getClassName() {
		return Commands.CurveCartesian;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {

		int offset = coords.length;
		if (curve.getPointExpression() != null) {
			input = new GeoElement[4];
			offset = 1;
			input[0] = new AlgoDependentFunction(
							cons, new Function(curve.getPointExpression(), new FunctionVariable(kernel)), false)
					.getFunction();
			for (int i = 0; i < offset; i++) {
				coords[i].toGeoElement().addAlgorithm(this);
			}
		} else {
			input = new GeoElement[offset + 3];
			for (int i = 0; i < offset; i++) {
				input[i] = coords[i].toGeoElement();
			}
		}
		input[offset] = localVar;
		input[offset + 1] = from.toGeoElement();
		input[offset + 2] = to.toGeoElement();

		setOnlyOutput(curve);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting curve
	 */
	public GeoCurveCartesianND getCurve() {
		return curve;
	}

	@Override
	public final void compute() {

		// take care to set the curve undefined
		// if its predecessors are undefined
		for (int i = 0; i < coords.length; i++) {
			AlgoElement algo = null;
			if (coords[i].toGeoElement() != null) {
				algo = coords[i].toGeoElement().getParentAlgorithm();
			}
			if (algo != null && algo.isUndefined()) {
				curve.setUndefined();
				return;
			}
			if (containsFunctions[i]) {
				ExpressionValue ev = null;
				try { // needed for eg f(x)=floor(x) f'(x)

					// boolean internationalizeDigits =
					// Kernel.internationalizeDigits;
					// Kernel.internationalizeDigits = false;
					// TODO: seems that we never read internationalize digits
					// flag
					// here ...
					if (vectorFunctions) {
						exp[i] = VectorArithmetic.computeCoord(curve.getPointExpression(), i)
								.replace(localVar, curve.getFun(i).getFunctionVariable())
								.wrap();
					}
					ev = AlgoDependentFunction.expandFunctionDerivativeNodes(exp[i].deepCopy(kernel), false);

					// Kernel.internationalizeDigits = internationalizeDigits;

				} catch (Exception e) {
					Log.debug(e);
					Log.debug("derivative failed");
				}
				if (ev == null) {
					curve.setUndefined();
					return;
				}
				ExpressionNode node = ev.wrap();

				// expandedFun.setExpression(node);

				curve.getFun(i).setExpression(node);
			}
		}
		curve.setDefined(true);

		// the coord-functions don't have to be updated,
		// so we only set the interval
		curve.setInterval(from.getDouble(), to.getDouble());
	}

	@Override
	public boolean mayShowDescriptionInsteadOfDefinition() {
		return false;
	}

	/**
	 * Update function variable used by curve from the local variable used by command
	 */
	public void updateVariableName() {
		// enough to do this for 1 function as they all share the same function variable
		Function fun = curve.getFun(1);
		if (fun != null) {
			fun.getFunctionVariable().setVarString(localVar.getLabelSimple());
		}
	}
}
