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
import org.geogebra.common.kernel.StringTemplate;
import org.geogebra.common.kernel.arithmetic.ExpressionNode;
import org.geogebra.common.kernel.arithmetic.ExpressionValue;
import org.geogebra.common.kernel.arithmetic.FunctionNVar;
import org.geogebra.common.kernel.geos.GeoFunctionNVar;
import org.geogebra.common.util.debug.Log;

/**
 * This class is needed to handle dependent multivariate functions like e.g.
 * f(x,y) = a x^2 + b y that depends on a and b.
 * @author Markus Hohenwarter
 */
public class AlgoDependentFunctionNVar extends AlgoElement implements DependentAlgo {

	private final FunctionNVar fun;
	private final GeoFunctionNVar f; // output
	private final ExpressionNode expression;
	private FunctionNVar expandedFun;
	private final boolean expContainsFunctions;

	/**
	 * @param cons construction
	 * @param fun input function
	 * @implNote the inequality tree and construction defaults are not set, up to the caller
	 */
	public AlgoDependentFunctionNVar(Construction cons, FunctionNVar fun) {
		super(cons, false);
		fun.initFunction();
		cons.addToConstructionList(this, false);
		this.fun = fun;
		f = new GeoFunctionNVar(cons, false);
		f.setFunction(fun);

		expression = fun.getExpression();
		expContainsFunctions = AlgoDependentFunction.containsFunctions(expression);
		if (expContainsFunctions) {
			expandedFun = new FunctionNVar(fun, kernel);
		}
		setInputOutput(); // for AlgoElement
		compute();
	}

	@Override
	public Algos getClassName() {
		return Algos.Expression;
	}

	// for AlgoElement
	@Override
	protected void setInputOutput() {
		setInputFrom(fun.getExpression());
		setOnlyOutput(f);
		setDependencies(); // done by AlgoElement
	}

	/**
	 * @return resulting function
	 */
	public GeoFunctionNVar getFunction() {
		return f;
	}

	/**
	 * @return The function used as input - {@link #fun}
	 */
	public FunctionNVar getInputFunction() {
		return fun;
	}

	@Override
	public final void compute() {
		// evaluation of function will be done in view (see
		// geogebra.euclidian.DrawFunction)

		// check if function is defined
		boolean isDefined = true;
		for (int i = 0; i < input.length; i++) {
			if (!input[i].isDefined()) {
				isDefined = false;
				break;
			}
		}
		if (isDefined && expContainsFunctions) {
			// expand the functions and derivatives in expression tree
			ExpressionValue ev = null;

			try { // needed for eg f(x)=floor(x) f'(x)
				ev =
						AlgoDependentFunction.expandFunctionDerivativeNodes(expression.deepCopy(kernel), false);
			} catch (Exception e) {
				Log.debug(e);
				Log.debug("derivative failed");
			}

			if (ev == null) {
				f.setUndefined();
				return;
			}

			ExpressionNode node;
			if (ev.isExpressionNode()) {
				node = (ExpressionNode) ev;
			} else {
				node = new ExpressionNode(kernel, ev);
			}

			expandedFun.setExpression(node);
			f.setFunction(expandedFun);
			// we need this to update the borders, see #2880
			if (f.isBooleanFunction() && f.isLabelSet()) {
				f.resetIneqs();
			}
		}

		f.setDefined(isDefined);
	}

	@Override
	public String toExpString(StringTemplate tpl) {
		String rhs = fun.toString(tpl);
		if (f.isLabelSet()) {
			return f.getLabel(tpl) + "(" + f.getVarString(tpl) + ") = " + rhs;
		}
		return rhs;
	}

	@Override
	public String getDefinition(StringTemplate tpl) {
		return fun.toString(tpl);
	}

	@Override
	public ExpressionNode getExpression() {
		return expression;
	}
}
